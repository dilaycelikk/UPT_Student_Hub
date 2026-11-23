package pt.upt.studenthub;

import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import org.json.JSONException;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * State of the list screen. Survives rotation, so status, data, favorites, settings, selection
 * and battery state are NOT lost and no new request is sent (RF17).
 * RT7: no Context / Activity / View here - it publishes enums and immutable models.
 */
public class ExplorerViewModel extends ViewModel {

    /** The six visible states (RF3). */
    public enum Status { IDLE, LOADING, SUCCESS, EMPTY, ERROR, CANCELLED }

    // A cancelled request may stay blocked in the socket for up to the 10 s timeout
    // (HttpURLConnection is not interruptible), so a cached pool lets the next request start at once.
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.IDLE);
    private final MutableLiveData<List<DayForecast>> days =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Failure> failure = new MutableLiveData<>();
    private final MutableLiveData<Settings> settings = new MutableLiveData<>(Settings.defaults());
    private final MutableLiveData<Set<String>> favorites =
            new MutableLiveData<>(Collections.emptySet());
    private final MutableLiveData<Integer> placeIndex = new MutableLiveData<>(0);
    private final MutableLiveData<String> selectedDate = new MutableLiveData<>();
    private final MutableLiveData<Boolean> batteryLow = new MutableLiveData<>(false);
    private final MutableLiveData<Long> lastUpdate = new MutableLiveData<>(0L);

    /** Incremented on every request and on cancel: results of old requests are ignored. */
    private int requestId;
    private boolean animateNext;
    private Future<?> currentTask;

    /** Read-only state of the request (RF3). */
    public LiveData<Status> getStatus() { return status; }
    /** Read-only list of daily forecasts (request A). */
    public LiveData<List<DayForecast>> getDays() { return days; }
    /** Read-only description of the last failure. */
    public LiveData<Failure> getFailure() { return failure; }
    /** Read-only current settings. */
    public LiveData<Settings> getSettings() { return settings; }
    /** Read-only set of favorite keys (place|date). */
    public LiveData<Set<String>> getFavorites() { return favorites; }
    /** Read-only index of the chosen location. */
    public LiveData<Integer> getPlaceIndex() { return placeIndex; }
    /** Read-only date selected in the landscape panel. */
    public LiveData<String> getSelectedDate() { return selectedDate; }
    /** Read-only battery-low flag (RF15). */
    public LiveData<Boolean> getBatteryLow() { return batteryLow; }
    /** Read-only time (ms) of the last successful update. */
    public LiveData<Long> getLastUpdate() { return lastUpdate; }

    // ------------------------------------------------------------------
    // Requests (RF3, RF4)
    // ------------------------------------------------------------------

    /** Loads the daily forecast of the current place with the current settings. */
    public void load() {
        startLoad(false, true);
    }

    /** Periodic refresh (RF14): same request, but the list rows are not animated again. */
    public void loadPeriodic() {
        startLoad(false, false);
    }

    /** Debug (T13): requests a path that does not exist -> HTTP 404. */
    public void loadBroken() {
        startLoad(true, true);
    }

    /** True once after a user-driven load finished: the list rows may animate (RF12). */
    public boolean consumeAnimate() {
        boolean value = animateNext;
        animateNext = false;
        return value;
    }

    private void startLoad(boolean broken, boolean animate) {
        if (status.getValue() == Status.LOADING) {
            return; // one request at a time
        }
        animateNext = animate;
        final int id = ++requestId;
        final Place place = Place.get(placeIndex.getValue());
        final Settings s = settings.getValue();
        final String url = broken
                ? ExplorerApi.brokenUrl()
                : ExplorerApi.dailyUrl(place, s.days, s.unit);

        status.setValue(Status.LOADING);

        currentTask = executor.submit(() -> {
            // ---- WORKER THREAD ----
            try {
                String body = HttpClient.get(url);
                List<DayForecast> list = ExplorerParser.parseDaily(body);
                if (Thread.currentThread().isInterrupted()) {
                    return; // cancelled: the UI already shows CANCELLED
                }
                mainHandler.post(() -> {              // ---- UI THREAD ----
                    if (id != requestId) {
                        return;                        // old / cancelled request
                    }
                    lastUpdate.setValue(System.currentTimeMillis());
                    days.setValue(list);
                    status.setValue(list.isEmpty() ? Status.EMPTY : Status.SUCCESS);
                });
            } catch (IOException | JSONException | RuntimeException e) {
                if (e instanceof InterruptedIOException && !(e instanceof SocketTimeoutException)) {
                    return; // cancelled (a timeout is also an InterruptedIOException: not this case)
                }
                Failure f = Failure.fromException(e);
                mainHandler.post(() -> {
                    if (id != requestId) {
                        return;
                    }
                    failure.setValue(f);
                    status.setValue(Status.ERROR);     // the previous data stay in `days`
                });
            }
        });
    }

    /** RF4: Future.cancel(true) + interruption check; previous data are kept. */
    public void cancel() {
        if (status.getValue() != Status.LOADING) {
            return;
        }
        requestId++;                       // whatever the worker still delivers is ignored
        if (currentTask != null) {
            currentTask.cancel(true);
        }
        status.setValue(Status.CANCELLED);
    }

    // ------------------------------------------------------------------
    // Place, settings, selection, battery
    // ------------------------------------------------------------------

    /** Chooses another place: clears the list and loads it. */
    public void setPlace(int index) {
        if (placeIndex.getValue() != null && placeIndex.getValue() == index) {
            return;
        }
        placeIndex.setValue(index);
        days.setValue(Collections.emptyList());
        selectedDate.setValue(null);
        restart();
    }

    /** New settings from SettingsActivity: the list reloads with them (RF8). */
    public void applySettings(Settings s) {
        if (s.equals(settings.getValue())) {
            return;
        }
        settings.setValue(s);
        selectedDate.setValue(null);
        restart();
    }

    /** A running request (e.g. the periodic one) is replaced, so the change is never ignored. */
    private void restart() {
        if (status.getValue() == Status.LOADING) {
            cancel();
        }
        load();
    }

    /** Stores the day shown in the landscape detail panel. */
    public void setSelectedDate(String date) {
        selectedDate.setValue(date);
    }

    /** Called by the battery receiver: true on BATTERY_LOW, false on BATTERY_OKAY. */
    public void setBatteryLow(boolean low) {
        batteryLow.setValue(low);
    }

    // ------------------------------------------------------------------
    // Favorites (in memory only - RF6, RF7)
    // ------------------------------------------------------------------

    private static String favKey(int place, String date) {
        return place + "|" + date;
    }

    /** True if the day of that place is marked as favorite. */
    public boolean isFavorite(int place, String date) {
        Set<String> f = favorites.getValue();
        return f != null && f.contains(favKey(place, date));
    }

    /** Marks or unmarks a favorite and publishes a new immutable set. */
    public void setFavorite(int place, String date, boolean favorite) {
        Set<String> copy = new HashSet<>(favorites.getValue());
        if (favorite) {
            copy.add(favKey(place, date));
        } else {
            copy.remove(favKey(place, date));
        }
        favorites.setValue(Collections.unmodifiableSet(copy)); // immutable snapshot
    }

    /** Called only when the screen is finished for good (not on rotation). */
    @Override
    protected void onCleared() {
        requestId++;
        if (currentTask != null) {
            currentTask.cancel(true);
        }
        executor.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        super.onCleared();
    }
}

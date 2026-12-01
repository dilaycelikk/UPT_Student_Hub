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
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Request B (hourly forecast of one day). Used by DetailActivity (portrait) and by the
 * detail panel of ExplorerActivity (landscape). No Context / View here.
 */
public class DetailViewModel extends ViewModel {

    /** States of request B. */
    public enum Status { IDLE, LOADING, SUCCESS, EMPTY, ERROR }

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.IDLE);
    private final MutableLiveData<List<HourForecast>> hours =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Failure> failure = new MutableLiveData<>();
    private final MutableLiveData<Boolean> favorite = new MutableLiveData<>();

    private int requestId;
    private String loadedKey;
    private Future<?> currentTask;

    /** Read-only state of request B. */
    public LiveData<Status> getStatus() { return status; }
    /** Read-only hours of the chosen day. */
    public LiveData<List<HourForecast>> getHours() { return hours; }
    /** Read-only description of the last failure. */
    public LiveData<Failure> getFailure() { return failure; }
    /** Read-only favorite state of the shown day. */
    public LiveData<Boolean> getFavorite() { return favorite; }

    /** Sets the initial favorite state once (a rotation must not overwrite later changes). */
    public void initFavorite(boolean value) {
        if (favorite.getValue() == null) {
            favorite.setValue(value);
        }
    }

    /** Changes the favorite state of the shown day. */
    public void setFavorite(boolean value) {
        favorite.setValue(value);
    }

    /** Loads the 24 hours of {@code date}. Same day already loading/loaded: nothing to do. */
    public void load(Place place, String date, String unit) {
        String key = place.latitude + "|" + date + "|" + unit;
        Status current = status.getValue();
        if (key.equals(loadedKey) && (current == Status.LOADING || current == Status.SUCCESS)) {
            return;
        }
        loadedKey = key;
        final int id = ++requestId;
        if (currentTask != null) {
            currentTask.cancel(true); // a request for another day is no longer needed
        }
        hours.setValue(Collections.emptyList());
        status.setValue(Status.LOADING);

        final String url = ExplorerApi.hourlyUrl(place, date, unit);
        currentTask = executor.submit(() -> {
            // ---- WORKER THREAD ----
            try {
                String body = HttpClient.get(url);
                List<HourForecast> list = ExplorerParser.parseHourly(body);
                mainHandler.post(() -> {
                    if (id != requestId) {
                        return;
                    }
                    hours.setValue(list);
                    status.setValue(list.isEmpty() ? Status.EMPTY : Status.SUCCESS);
                });
            } catch (IOException | JSONException | RuntimeException e) {
                if (e instanceof InterruptedIOException && !(e instanceof SocketTimeoutException)) {
                    return;
                }
                Failure f = Failure.fromException(e);
                mainHandler.post(() -> {
                    if (id != requestId) {
                        return;
                    }
                    failure.setValue(f);
                    status.setValue(Status.ERROR);
                });
            }
        });
    }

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

package pt.upt.studenthub;

import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Three requests IN PARALLEL (RF9). A fixed pool of 3 threads runs one request per place;
 * a coordinator thread waits for all of them with invokeAll() and posts ONE combined result.
 * A failed place never cancels the others (partial failure): each Callable catches its own errors.
 */
public class CompareViewModel extends ViewModel {

    /** States of the comparison; ERROR only when ALL three requests failed. */
    public enum Status { IDLE, LOADING, SUCCESS, ERROR }

    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final ExecutorService coordinator = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.IDLE);
    private final MutableLiveData<List<PlaceResult>> results =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Long> lastUpdate = new MutableLiveData<>(0L);

    /** Debug (T11): the request of the last place (Faro) is sent to a URL that fails. */
    private boolean simulateFailure;

    /** Read-only state of the comparison. */
    public LiveData<Status> getStatus() { return status; }
    /** Read-only combined result: one entry per place (data or failure). */
    public LiveData<List<PlaceResult>> getResults() { return results; }
    /** Read-only time (ms) of the last comparison. */
    public LiveData<Long> getLastUpdate() { return lastUpdate; }

    /** True while the debug failure at Faro is active (T11). */
    public boolean isSimulateFailure() { return simulateFailure; }

    /** Turns the debug failure at Faro on or off (T11). */
    public void setSimulateFailure(boolean value) {
        simulateFailure = value;
    }

    /** Called on the UI thread. */
    public void load(String unit) {
        if (status.getValue() == Status.LOADING) {
            return;
        }
        status.setValue(Status.LOADING);
        final boolean breakLast = simulateFailure;

        coordinator.submit(() -> {
            // ---- COORDINATOR THREAD ----
            List<Callable<PlaceResult>> tasks = new ArrayList<>();
            for (int i = 0; i < Place.ALL.length; i++) {
                final Place place = Place.get(i);
                final boolean broken = breakLast && i == Place.ALL.length - 1;
                tasks.add(() -> fetchOne(place, unit, broken));   // runs on pool-thread
            }
            List<PlaceResult> combined = new ArrayList<>();
            try {
                List<Future<PlaceResult>> futures = pool.invokeAll(tasks); // waits for all 3
                for (int i = 0; i < futures.size(); i++) {
                    try {
                        combined.add(futures.get(i).get());
                    } catch (ExecutionException e) {
                        combined.add(new PlaceResult(Place.get(i), null,
                                new Failure(ErrorType.NO_CONNECTION, 0)));
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return; // ViewModel cleared
            }
            final List<PlaceResult> immutable = Collections.unmodifiableList(combined);
            boolean anyOk = false;
            for (PlaceResult r : immutable) {
                anyOk |= r.isOk();
            }
            final boolean ok = anyOk;
            mainHandler.post(() -> {                                  // ---- UI THREAD ----
                results.setValue(immutable);
                lastUpdate.setValue(System.currentTimeMillis());
                status.setValue(ok ? Status.SUCCESS : Status.ERROR);
            });
        });
    }

    /** One request (pool thread). Never throws: the outcome is data or a Failure. */
    private PlaceResult fetchOne(Place place, String unit, boolean broken) {
        String url = broken ? ExplorerApi.brokenUrl() : ExplorerApi.compareUrl(place, unit);
        try {
            String body = HttpClient.get(url);
            List<DayForecast> list = ExplorerParser.parseDaily(body);
            if (list.isEmpty()) {
                return new PlaceResult(place, null, new Failure(ErrorType.PARSE, 0));
            }
            return new PlaceResult(place, list.get(0), null);
        } catch (IOException | JSONException | RuntimeException e) {
            return new PlaceResult(place, null, Failure.fromException(e));
        }
    }

    @Override
    protected void onCleared() {
        pool.shutdownNow();
        coordinator.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        super.onCleared();
    }
}

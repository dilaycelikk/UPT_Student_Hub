package pt.upt.studenthub;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Survives configuration changes (rotation). Owns the background work.
 * RULE (TR7): no references to Activity, View or Context here.
 */
public class TimetableViewModel extends ViewModel {

    /**
     * States of the background task.
     */
    public enum State { IDLE, RUNNING, DONE, CANCELLED }

    /** Which background task last ran (used only to choose the status text). */
    public enum TaskKind { SYNC, CPU, POST_VALUE }

    private static final String TAG = "TimetableVM";
    /** Logcat tag used as evidence for extension E2. */
    public static final String TAG_E2 = "E2_postValue";

    private static final long SIMULATED_DELAY_MS = 800;

    // E1
    private static final int HOURS_PER_SESSION = 2;
    // E3
    private static final int CPU_STEPS = 100;
    private static final int CPU_ITERATIONS_PER_STEP = 1_500_000;

    // Worker thread pool (one thread, tasks in order) - TR2
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // E1: fixed pool of 2 threads used by the Callable<Integer> tasks
    private final ExecutorService workloadPool = Executors.newFixedThreadPool(2);

    // Bridge back to the UI thread - TR3
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Private mutable state ... (TR4)
    private final MutableLiveData<State> state = new MutableLiveData<>(State.IDLE);
    private final MutableLiveData<Integer> progress = new MutableLiveData<>(0);
    private final MutableLiveData<List<String>> sessions =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<TaskKind> taskKind = new MutableLiveData<>(TaskKind.SYNC);
    private final MutableLiveData<Integer> workloadHours = new MutableLiveData<>();

    private Future<?> currentTask;

    // ... exposed read-only (TR4)
    /**
     * Read-only state of the task.
     */
    public LiveData<State> getState() { return state; }
    /**
     * Read-only progress of the task.
     */
    public LiveData<Integer> getProgress() { return progress; }
    /**
     * Read-only list of synchronised sessions.
     */
    public LiveData<List<String>> getSessions() { return sessions; }
    /**
     * Read-only kind of the selected task.
     */
    public LiveData<TaskKind> getTaskKind() { return taskKind; }
    /**
     * Read-only workload in hours.
     */
    public LiveData<Integer> getWorkloadHours() { return workloadHours; }

    // ------------------------------------------------------------------
    // Main requirement: simulated timetable sync (FR5-FR8, FR13)
    // ------------------------------------------------------------------

    /** Called on the UI thread. Starts the simulated download. */
    public void startSync(String[] source) {
        if (state.getValue() == State.RUNNING) {
            return; // already running: never start twice
        }
        taskKind.setValue(TaskKind.SYNC);
        sessions.setValue(Collections.emptyList());
        progress.setValue(0);
        state.setValue(State.RUNNING);

        currentTask = executor.submit(() -> {
            // ---- WORKER THREAD from here ----
            List<String> loaded = new ArrayList<>(); // confined to this thread
            try {
                for (int i = 0; i < source.length; i++) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new InterruptedException();
                    }
                    Thread.sleep(SIMULATED_DELAY_MS); // simulated slow I/O
                    loaded.add(source[i]);

                    // Immutable snapshot: safe to hand to another thread (TR5)
                    final List<String> snapshot =
                            Collections.unmodifiableList(new ArrayList<>(loaded));
                    final int pct = (i + 1) * 100 / source.length;

                    mainHandler.post(() -> {   // ---- UI thread ----
                        sessions.setValue(snapshot);
                        progress.setValue(pct);
                    });
                }
                mainHandler.post(() -> state.setValue(State.DONE));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt(); // restore the flag
                mainHandler.post(() -> state.setValue(State.CANCELLED));
            }
        });
    }

    /** Cooperative cancellation: interrupts the worker thread. */
    public void cancelSync() {
        if (currentTask != null) {
            currentTask.cancel(true);
        }
    }

    /** Resets everything. Ignored while a task is running. */
    public void clear() {
        if (state.getValue() == State.RUNNING) {
            return;
        }
        taskKind.setValue(TaskKind.SYNC);
        sessions.setValue(Collections.emptyList());
        progress.setValue(0);
        state.setValue(State.IDLE);
    }

    // ------------------------------------------------------------------
    // E1 - Weekly workload: Callable<Integer> + Future.get() on the worker
    // ------------------------------------------------------------------

    /**
     * Computes the total hours of the loaded sessions (2 h each).
     * The list is split in two halves; each half is a Callable&lt;Integer&gt; executed by a
     * fixed pool of 2 threads. Future.get() BLOCKS, so it is called on the worker
     * (never on the main thread); the result comes back through the main Handler.
     */
    public void computeWorkload() {
        List<String> loaded = sessions.getValue();
        final List<String> snapshot = Collections.unmodifiableList(
                loaded == null ? new ArrayList<String>() : new ArrayList<>(loaded));

        executor.submit(() -> {
            // ---- WORKER THREAD (coordinator) ----
            int mid = snapshot.size() / 2;
            Callable<Integer> firstHalf = hoursOf(snapshot.subList(0, mid));
            Callable<Integer> secondHalf = hoursOf(snapshot.subList(mid, snapshot.size()));
            try {
                Future<Integer> f1 = workloadPool.submit(firstHalf);
                Future<Integer> f2 = workloadPool.submit(secondHalf);
                final int total = f1.get() + f2.get(); // blocks the worker, not the UI
                mainHandler.post(() -> workloadHours.setValue(total));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                Log.e(TAG, "Workload computation failed", e);
            }
        });
    }

    private Callable<Integer> hoursOf(final List<String> part) {
        return () -> part.size() * HOURS_PER_SESSION;
    }

    /** The Activity calls this after showing the result, so a rotation does not show it twice. */
    public void consumeWorkload() {
        workloadHours.setValue(null);
    }

    // ------------------------------------------------------------------
    // E2 - postValue experiment: why some progress values may be skipped
    // ------------------------------------------------------------------

    /**
     * Posts progress 1..100 as fast as possible with LiveData.postValue(...).
     * postValue() stores the value and schedules ONE runnable on the main thread; while that
     * runnable is still pending, every further postValue() only overwrites the stored value.
     * So the observer receives fewer values than the worker posted (see Logcat, tag E2_postValue).
     * (The real sync keeps mainHandler.post + setValue, as required by TR3.)
     */
    public void startPostValueExperiment() {
        if (state.getValue() == State.RUNNING) {
            return;
        }
        taskKind.setValue(TaskKind.POST_VALUE);
        progress.setValue(0);
        state.setValue(State.RUNNING);

        currentTask = executor.submit(() -> {
            // ---- WORKER THREAD ----
            long start = System.nanoTime();
            try {
                for (int i = 1; i <= 100; i++) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new InterruptedException();
                    }
                    progress.postValue(i);
                }
                Log.d(TAG_E2, "worker posted 100 values (1..100) in "
                        + (System.nanoTime() - start) / 1000 + " us");
                mainHandler.post(() -> state.setValue(State.DONE));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                mainHandler.post(() -> state.setValue(State.CANCELLED));
            }
        });
    }

    // ------------------------------------------------------------------
    // E3 - CPU-bound loop (no sleep): cancellation via isInterrupted()
    // ------------------------------------------------------------------

    /**
     * CPU-bound work without any sleep()/wait(): nothing throws InterruptedException by itself,
     * so the loop must poll Thread.currentThread().isInterrupted() to be cancellable.
     */
    public void startCpuTask() {
        if (state.getValue() == State.RUNNING) {
            return;
        }
        taskKind.setValue(TaskKind.CPU);
        progress.setValue(0);
        state.setValue(State.RUNNING);

        currentTask = executor.submit(() -> {
            // ---- WORKER THREAD ----
            double acc = 0;
            try {
                for (int step = 1; step <= CPU_STEPS; step++) {
                    for (int k = 0; k < CPU_ITERATIONS_PER_STEP; k++) {
                        if (Thread.currentThread().isInterrupted()) { // cooperative check
                            throw new InterruptedException();
                        }
                        acc += Math.sqrt(k + step) * Math.sin(k);
                    }
                    final int pct = step;
                    mainHandler.post(() -> progress.setValue(pct));
                }
                Log.d(TAG, "CPU task finished, checksum=" + acc);
                mainHandler.post(() -> state.setValue(State.DONE));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                Log.d(TAG, "CPU task cancelled by isInterrupted() check, partial checksum=" + acc);
                mainHandler.post(() -> state.setValue(State.CANCELLED));
            }
        });
    }

    // ------------------------------------------------------------------

    /** Called only when the screen is finished for good (not on rotation) - TR6. */
    @Override
    protected void onCleared() {
        cancelSync();
        executor.shutdownNow();
        workloadPool.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        super.onCleared();
    }
}

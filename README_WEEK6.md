# UPT Student Hub — Module 1 (Week 6)

Java only · minSdk 24 · package `pt.upt.studenthub`.
Open the folder in Android Studio (File > Open), let Gradle sync, run.

## Where each requirement lives
| Req | Where |
|---|---|
| FR1-FR3, FR2 | `MainActivity` (validation, explicit Intent + extra) |
| FR4-FR9, FR13 | `TimetableActivity` + `TimetableViewModel` (Executor + Handler + LiveData) |
| FR10 | `menu_timetable.xml` (Clear / Block UI / About), `menu_main.xml` (About) |
| FR11 | `parentActivityName` + `launchMode="singleTop"` in the manifest |
| FR12 | `res/layout-land/activity_timetable.xml` (same IDs as portrait) |
| TR1-TR9 | single-thread `ExecutorService` in the ViewModel, main-Looper `Handler`, private `MutableLiveData`, immutable snapshots, `onCleared()` cleanup, no Context in the ViewModel, taps in `onSaveInstanceState`, StrictMode only if debuggable |
| E1 | menu "Weekly workload (E1)": 2 `Callable<Integer>` on a fixed pool of 2 threads, `Future.get()` called on the worker |
| E2 | menu "postValue test (E2)": Logcat filter `E2_postValue` |
| E3 | menu "CPU task (E3)": CPU loop without sleep, cancel works via `isInterrupted()` |

## Step 8 notebook task (WHY each experiment fails)
- **Experiment A** — `Thread.sleep` inside the click listener runs on the UI thread, which is the only thread that draws and handles input, so the screen freezes (jank / ANR) and only the last `setText` is ever drawn.
- **Experiment B** — Views may only be touched by the thread that created them (the UI thread); a `new Thread` calling `setText` triggers `CalledFromWrongThreadException`.

## Diagnosis (T10 / T11)
- StrictMode: Logcat filter `StrictMode | Choreographer`, then Menu > Block UI and tap the screen.
- Profiler: View > Tool Windows > Profiler > CPU > Record while pressing Sync (long work on `pool-N-thread-1`, `main` idle), then repeat with Block UI (one 6 s slice on `main`).

## E2 — why postValue can skip values
`postValue()` stores the value and schedules ONE runnable on the main thread. While that runnable is still
waiting, each further `postValue()` only overwrites the stored value, so the observer sees only the latest.
Run "postValue test (E2)" with Logcat filter `E2_postValue`: the worker logs "posted 100 values (1..100)"
but the observer logs only a few `observer received progress=...` lines. `mainHandler.post + setValue`
(used by the real sync) delivers every value.

## E3 — why the isInterrupted() check is needed
Without `sleep()`/`wait()` nothing throws `InterruptedException`, so `Future.cancel(true)` only sets the
interrupt flag. The loop polls `Thread.currentThread().isInterrupted()` and exits cooperatively;
Logcat tag `TimetableVM` prints "CPU task cancelled by isInterrupted() check".

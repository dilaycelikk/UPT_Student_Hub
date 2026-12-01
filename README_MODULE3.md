# UPT Student Hub - Module 3 "Explorer" (variant V1 - weekly forecast), student 55924

Java only - minSdk 24 - targetSdk 34 - applicationId `pt.upt.studenthub.a55924`.
Entry point: MainActivity > "Explorer" (same name validation as the other buttons).

| Req | Where |
|---|---|
| RF1 | `MainActivity.openWith()`, `ExplorerActivity.onCreate()` (greeting) |
| RF2 | `ItemAdapter` (ViewHolder), `item_day.xml`, `WeatherIcons` (vector icons by WMO code) |
| RF3 | `ExplorerViewModel.Status` (6 states), `ExplorerActivity.renderStatus()` |
| RF4 | `ExplorerViewModel.cancel()` (Future.cancel(true) + request id), `HttpClient` interruption check |
| RF5 | `DetailActivity` + `DetailViewModel` (request B), `DetailView.animateCard()` |
| RF6 | `DetailActivity.applyFavorite()` setResult > `ExplorerActivity.onDetailResult()` |
| RF7 | AlertDialog on removal (`DetailActivity`, `ExplorerActivity.toggleFavoriteOfSelection()`), Toasts |
| RF8 | `SettingsActivity` (RadioGroup, CheckBox, EditText, validation) > `ExplorerViewModel.applySettings()` |
| RF9 | `CompareActivity` + `CompareViewModel` (fixedThreadPool(3) + invokeAll, partial failure) |
| RF10 | `res/layout-land/activity_explorer.xml` (list + detail panel, no Fragments) |
| RF11 | `menu_explorer.xml`, Up in all new screens |
| RF12 | `layout_list.xml` (LayoutAnimation), `item_enter` (cards), `slide_in_right/out_left` (transition) |
| RF13 | NetworkCallback + offline banner + auto reload (`ExplorerActivity.setOnline()`) |
| RF14 | `Handler.postDelayed`: `scheduleNext()`, stopped in onStop, resumed in onStart |
| RF15 | `batteryReceiver` (ACTION_BATTERY_LOW / OKAY) |
| RF16 | `ErrorType`, `Failure`, `ErrorTexts`, EMPTY state |
| RF17 | ViewModels + list position in `onSaveInstanceState` |
| RF18 | `LifecycleLog` (tag `UPT_LIFECYCLE`) |
| RF19 | Modules 1-2 untouched; About says "Modules 1-3" + student number |
| RT3-RT8 | `HttpClient`, `ExplorerApi`, `ExplorerParser`, ViewModels, receivers (see class Javadoc) |

Debug helpers for the test plan: Explorer menu > "Simulate HTTP error (debug)" (T13);
Compare menu > "Simulate failure at Faro (debug)" (T11).

## Review notes (final pass)

- `Place` now holds a string resource (`nameRes`) instead of hard-coded city names (RT9).
- `DetailActivity` re-publishes its result after a rotation (the favorite is not lost if the screen is rotated and then closed).
- Periodic refresh uses `ExplorerViewModel.loadPeriodic()`: the rows are animated only after user-driven loads (`consumeAnimate()`).
- Changing the place or the settings while a (periodic) request is running now cancels it and starts the new one (`restart()`).
- Unexpected `RuntimeException`s in a worker are mapped to the PARSE error, so the screen can never stay in LOADING.
- `activity-ktx` replaced by the plain `androidx.activity:activity` library (no Kotlin artifacts).
- Javadoc added to every public class and method of Module 3 (RT10).

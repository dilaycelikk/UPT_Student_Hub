package pt.upt.studenthub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityOptionsCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import java.util.Date;
import java.util.List;
import java.util.Set;

/**
 * Module 3 - list screen (RF1-RF18). Portrait: list; tapping a row opens DetailActivity.
 * Landscape (layout-land): list + detail panel side by side, WITHOUT Fragments (RF10).
 * The Activity only does UI work; requests live in ExplorerViewModel / DetailViewModel.
 */
public class ExplorerActivity extends AppCompatActivity {

    private static final String OWNER = "ExplorerActivity";
    private static final String KEY_POS = "key_list_pos";
    private static final String KEY_TOP = "key_list_top";
    private static final int[] LOCATION_ITEM_IDS = {R.id.loc_porto, R.id.loc_lisboa, R.id.loc_faro};

    // ---- ALL fields first (lambdas in initializers may only use fields declared above them) ----
    private ExplorerViewModel viewModel;
    private DetailViewModel detailViewModel;
    private ConnectivityManager connectivityManager;
    private ItemAdapter adapter;
    private DetailView detailView;       // only in landscape
    private boolean twoPane;
    private boolean online = true;
    private int pendingPos = -1;         // list position to restore after rotation
    private int pendingTop;

    private TextView tvOffline;
    private TextView tvBattery;
    private TextView tvLocation;
    private TextView tvStatus;
    private ProgressBar progressLoading;
    private Button btnRefresh;
    private Button btnCancel;
    private ListView listView;

    private final Handler handler = new Handler(Looper.getMainLooper());

    /** RF14: periodic refresh - runs, then schedules itself again. */
    private final Runnable refreshTick = () -> {
        viewModel.loadPeriodic();   // ignored while LOADING
        scheduleNext();
    };

    private final ActivityResultLauncher<Intent> detailLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::onDetailResult);
    private final ActivityResultLauncher<Intent> settingsLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::onSettingsResult);

    /** RF15: battery low suspends the periodic refresh, battery okay resumes it. */
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        /** Receives ACTION_BATTERY_LOW / ACTION_BATTERY_OKAY on the main thread (RF15). */
        @Override
        public void onReceive(Context context, Intent intent) {
            // Runs on the MAIN thread: only state + a Toast
            if (Intent.ACTION_BATTERY_LOW.equals(intent.getAction())) {
                viewModel.setBatteryLow(true);
                Toast.makeText(context, R.string.toast_battery_low, Toast.LENGTH_SHORT).show();
            } else if (Intent.ACTION_BATTERY_OKAY.equals(intent.getAction())) {
                viewModel.setBatteryLow(false);
                Toast.makeText(context, R.string.toast_battery_ok, Toast.LENGTH_SHORT).show();
            }
        }
    };

    /** RF13: NetworkCallback (background thread -> runOnUiThread). */
    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                /** A network became available (background thread, so the UI work uses runOnUiThread). */
                @Override
                public void onAvailable(@NonNull Network network) {
                    runOnUiThread(() -> setOnline(true));
                }

                /** The network was lost (background thread, so the UI work uses runOnUiThread). */
                @Override
                public void onLost(@NonNull Network network) {
                    runOnUiThread(() -> setOnline(false));
                }
            };

    // ------------------------------------------------------------------
    // Lifecycle (RF18 logs every callback)
    // ------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LifecycleLog.log(OWNER, "onCreate (savedState=" + (savedInstanceState != null) + ")");
        setContentView(R.layout.activity_explorer); // layout or layout-land

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true); // Up
        }

        String name = getIntent().getStringExtra(TimetableActivity.EXTRA_STUDENT_NAME);
        ((TextView) findViewById(R.id.tvGreeting))
                .setText(getString(R.string.explorer_title, name == null ? "" : name));

        tvOffline = findViewById(R.id.tvOffline);
        tvBattery = findViewById(R.id.tvBattery);
        tvLocation = findViewById(R.id.tvLocation);
        tvStatus = findViewById(R.id.tvStatus);
        progressLoading = findViewById(R.id.progressLoading);
        btnRefresh = findViewById(R.id.btnRefresh);
        btnCancel = findViewById(R.id.btnCancel);
        listView = findViewById(R.id.lvDays);

        View panel = findViewById(R.id.detailPanel);
        twoPane = panel != null;
        if (twoPane) {
            detailView = new DetailView(panel);
            detailView.btnFavorite.setOnClickListener(v -> toggleFavoriteOfSelection());
        }

        connectivityManager = ContextCompat.getSystemService(this, ConnectivityManager.class);
        viewModel = new ViewModelProvider(this).get(ExplorerViewModel.class);
        detailViewModel = new ViewModelProvider(this).get(DetailViewModel.class);

        adapter = new ItemAdapter(this);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((p, v, pos, id) -> onDayClicked(adapter.getItem(pos)));

        btnRefresh.setOnClickListener(v -> viewModel.load());
        btnCancel.setOnClickListener(v -> viewModel.cancel());

        if (savedInstanceState != null) {
            pendingPos = savedInstanceState.getInt(KEY_POS, -1);
            pendingTop = savedInstanceState.getInt(KEY_TOP, 0);
        }

        // Observers (UI thread, only while visible)
        viewModel.getStatus().observe(this, this::renderStatus);
        viewModel.getDays().observe(this, d -> {
            refreshList(true);
            updatePanel();
        });
        viewModel.getFavorites().observe(this, f -> {
            refreshList(false);
            updatePanel();
        });
        viewModel.getSettings().observe(this, s -> {
            refreshList(false);
            updatePanel();
            scheduleNext();
        });
        viewModel.getPlaceIndex().observe(this, i -> {
            tvLocation.setText(getString(R.string.explorer_location, getString(Place.get(i).nameRes)));
            invalidateOptionsMenu();
        });
        viewModel.getSelectedDate().observe(this, d -> {
            refreshList(false);
            updatePanel();
        });
        viewModel.getBatteryLow().observe(this, low -> {
            tvBattery.setVisibility(low ? View.VISIBLE : View.GONE);
            scheduleNext(); // stops the loop while the battery is low, resumes when OK
        });
        if (twoPane) {
            detailViewModel.getStatus().observe(this, s -> updatePanel());
            detailViewModel.getHours().observe(this, h -> updatePanel());
            detailViewModel.getFailure().observe(this, f -> updatePanel());
        }

        // RF3: first load is automatic; after a rotation the status is not IDLE -> no new request
        if (viewModel.getStatus().getValue() == ExplorerViewModel.Status.IDLE) {
            viewModel.load();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        LifecycleLog.log(OWNER, "onStart");
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_LOW);
        filter.addAction(Intent.ACTION_BATTERY_OKAY);
        ContextCompat.registerReceiver(this, batteryReceiver, filter,
                ContextCompat.RECEIVER_NOT_EXPORTED);

        setOnline(isOnlineNow());
        connectivityManager.registerDefaultNetworkCallback(networkCallback);
        scheduleNext(); // RF14: resumed in onStart
    }

    @Override
    protected void onStop() {
        LifecycleLog.log(OWNER, "onStop");
        handler.removeCallbacks(refreshTick); // RF14: stopped in onStop
        unregisterReceiver(batteryReceiver);
        connectivityManager.unregisterNetworkCallback(networkCallback);
        super.onStop();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        LifecycleLog.log(OWNER, "onRestart");
    }

    @Override
    protected void onResume() {
        super.onResume();
        LifecycleLog.log(OWNER, "onResume");
    }

    @Override
    protected void onPause() {
        LifecycleLog.log(OWNER, "onPause");
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        LifecycleLog.log(OWNER, "onDestroy (finishing=" + isFinishing() + ")");
        handler.removeCallbacks(refreshTick);
        super.onDestroy();
    }

    /** RF17: the list position survives rotation (everything else lives in the ViewModel). */
    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        LifecycleLog.log(OWNER, "onSaveInstanceState");
        View first = listView.getChildAt(0);
        outState.putInt(KEY_POS, listView.getFirstVisiblePosition());
        outState.putInt(KEY_TOP, first == null ? 0 : first.getTop() - listView.getPaddingTop());
    }

    // ------------------------------------------------------------------
    // Periodic refresh (RF14, RF15)
    // ------------------------------------------------------------------

    private void scheduleNext() {
        handler.removeCallbacks(refreshTick);
        Settings s = viewModel.getSettings().getValue();
        boolean low = Boolean.TRUE.equals(viewModel.getBatteryLow().getValue());
        if (s != null && s.autoRefresh && !low) {
            handler.postDelayed(refreshTick, s.intervalSeconds * 1000L);
        }
    }

    // ------------------------------------------------------------------
    // Network state (RF13)
    // ------------------------------------------------------------------

    private boolean isOnlineNow() {
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) {
            return false;
        }
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void setOnline(boolean nowOnline) {
        boolean cameBack = !online && nowOnline;
        online = nowOnline;
        tvOffline.setVisibility(online ? View.GONE : View.VISIBLE);
        // The last request failed and the network is back: reload automatically
        if (cameBack && viewModel.getStatus().getValue() == ExplorerViewModel.Status.ERROR) {
            Toast.makeText(this, R.string.toast_back_online, Toast.LENGTH_SHORT).show();
            viewModel.load();
        }
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    private void renderStatus(ExplorerViewModel.Status s) {
        boolean loading = s == ExplorerViewModel.Status.LOADING;
        progressLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRefresh.setEnabled(!loading);   // RF3: commands that start requests are disabled
        btnCancel.setEnabled(loading);

        Integer pi = viewModel.getPlaceIndex().getValue();
        String placeName = getString(Place.get(pi == null ? 0 : pi).nameRes);
        switch (s) {
            case IDLE:
                tvStatus.setText(R.string.explorer_status_idle);
                break;
            case LOADING:
                tvStatus.setText(getString(R.string.explorer_status_loading, placeName));
                break;
            case SUCCESS:
                List<DayForecast> d = viewModel.getDays().getValue();
                Long ms = viewModel.getLastUpdate().getValue();
                String time = android.text.format.DateFormat.getTimeFormat(this)
                        .format(new Date(ms == null ? 0 : ms));
                tvStatus.setText(getString(R.string.explorer_status_success, time,
                        d == null ? 0 : d.size()));
                break;
            case EMPTY:
                tvStatus.setText(R.string.explorer_status_empty);
                break;
            case ERROR:
                tvStatus.setText(ErrorTexts.of(this, viewModel.getFailure().getValue()));
                break;
            case CANCELLED:
                tvStatus.setText(R.string.explorer_status_cancelled);
                break;
        }
        invalidateOptionsMenu();
    }

    /** Pushes the current data to the adapter; animates the rows when the data are new. */
    private void refreshList(boolean animate) {
        List<DayForecast> d = viewModel.getDays().getValue();
        Set<String> f = viewModel.getFavorites().getValue();
        Settings s = viewModel.getSettings().getValue();
        Integer pi = viewModel.getPlaceIndex().getValue();
        if (d == null || f == null || s == null || pi == null) {
            return;
        }
        adapter.setData(d, f, pi, s, twoPane ? viewModel.getSelectedDate().getValue() : null);

        if (pendingPos >= 0) {              // restore position after rotation (no animation)
            final int pos = pendingPos;
            final int top = pendingTop;
            pendingPos = -1;
            listView.post(() -> listView.setSelectionFromTop(pos, top));
        } else if (animate && !d.isEmpty() && viewModel.consumeAnimate()) {
            listView.scheduleLayoutAnimation(); // RF12: LayoutAnimation of the rows
        }
    }

    /** Landscape only: shows the selected day in the right panel. */
    private void updatePanel() {
        if (!twoPane) {
            return;
        }
        DayForecast day = findDay(viewModel.getSelectedDate().getValue());
        if (day == null) {
            detailView.showPlaceholder();
            return;
        }
        Settings s = viewModel.getSettings().getValue();
        int pi = viewModel.getPlaceIndex().getValue();
        detailView.bindDay(Place.get(pi), day, s.unit, viewModel.isFavorite(pi, day.date));
        detailView.render(detailViewModel.getStatus().getValue(),
                detailViewModel.getHours().getValue(), detailViewModel.getFailure().getValue(),
                s.unit, s.rainThreshold);
    }

    private DayForecast findDay(String date) {
        List<DayForecast> d = viewModel.getDays().getValue();
        if (date == null || d == null) {
            return null;
        }
        for (DayForecast day : d) {
            if (day.date.equals(date)) {
                return day;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Row tap, favorites, results
    // ------------------------------------------------------------------

    private void onDayClicked(DayForecast day) {
        Settings s = viewModel.getSettings().getValue();
        int pi = viewModel.getPlaceIndex().getValue();
        if (twoPane) {
            // RF10: update the panel instead of opening another activity
            viewModel.setSelectedDate(day.date);
            detailViewModel.load(Place.get(pi), day.date, s.unit);
        } else {
            Intent intent = DetailActivity.intentFor(this, pi, day, s,
                    viewModel.isFavorite(pi, day.date));
            intent.putExtra(TimetableActivity.EXTRA_STUDENT_NAME,
                    getIntent().getStringExtra(TimetableActivity.EXTRA_STUDENT_NAME));
            detailLauncher.launch(intent, slideOptions()); // RF12: transition between activities
        }
    }

    /** RF7: removing a favorite asks for confirmation; every action ends with a Toast. */
    private void toggleFavoriteOfSelection() {
        final String date = viewModel.getSelectedDate().getValue();
        if (date == null) {
            return;
        }
        final int pi = viewModel.getPlaceIndex().getValue();
        if (viewModel.isFavorite(pi, date)) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.dialog_remove_title)
                    .setMessage(R.string.dialog_remove_message)
                    .setPositiveButton(R.string.dialog_remove_yes, (d, w) -> {
                        viewModel.setFavorite(pi, date, false);
                        Toast.makeText(this, R.string.toast_fav_removed, Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton(R.string.dialog_keep, null)
                    .show();
        } else {
            viewModel.setFavorite(pi, date, true);
            Toast.makeText(this, R.string.toast_fav_added, Toast.LENGTH_SHORT).show();
        }
    }

    /** RF6: DetailActivity returns which day is (no longer) a favorite. */
    private void onDetailResult(ActivityResult result) {
        Intent data = result.getData();
        if (result.getResultCode() != RESULT_OK || data == null) {
            return;
        }
        String date = data.getStringExtra(DetailActivity.RESULT_DATE);
        int place = data.getIntExtra(DetailActivity.RESULT_PLACE, -1);
        boolean favorite = data.getBooleanExtra(DetailActivity.RESULT_FAVORITE, false);
        if (date != null && place >= 0) {
            viewModel.setFavorite(place, date, favorite);
        }
    }

    /** RF8: new settings -> the list reloads. */
    private void onSettingsResult(ActivityResult result) {
        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
            Settings now = Settings.from(result.getData(), viewModel.getSettings().getValue());
            viewModel.applySettings(now);
        }
    }

    private ActivityOptionsCompat slideOptions() {
        return ActivityOptionsCompat.makeCustomAnimation(this,
                R.anim.slide_in_right, R.anim.slide_out_left);
    }

    // ------------------------------------------------------------------
    // Options Menu (RF11)
    // ------------------------------------------------------------------

    /** Inflates the Options Menu: refresh, location, compare, settings and About (RF11). */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_explorer, menu);
        return true;
    }

    /** Disables the commands that start requests while LOADING (RF3) and checks the chosen location. */
    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        boolean loading = viewModel.getStatus().getValue() == ExplorerViewModel.Status.LOADING;
        menu.findItem(R.id.action_refresh).setEnabled(!loading);
        menu.findItem(R.id.action_location).setEnabled(!loading);
        menu.findItem(R.id.action_compare).setEnabled(!loading);
        menu.findItem(R.id.action_settings).setEnabled(!loading);
        menu.findItem(R.id.action_http_error).setEnabled(!loading);
        Integer pi = viewModel.getPlaceIndex().getValue();
        menu.findItem(LOCATION_ITEM_IDS[pi == null ? 0 : pi]).setChecked(true);
        return super.onPrepareOptionsMenu(menu);
    }

    /** Handles the menu items (location, refresh, compare, settings, About) and the Up arrow. */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        for (int i = 0; i < LOCATION_ITEM_IDS.length; i++) {
            if (id == LOCATION_ITEM_IDS[i]) {
                viewModel.setPlace(i);
                return true;
            }
        }
        if (id == R.id.action_refresh) {
            viewModel.load();
            return true;
        } else if (id == R.id.action_compare) {
            Intent intent = new Intent(this, CompareActivity.class);
            intent.putExtra(CompareActivity.EXTRA_UNIT, viewModel.getSettings().getValue().unit);
            startActivity(intent, slideOptions().toBundle());
            return true;
        } else if (id == R.id.action_settings) {
            Intent intent = viewModel.getSettings().getValue().putInto(
                    new Intent(this, SettingsActivity.class));
            settingsLauncher.launch(intent, slideOptions());
            return true;
        } else if (id == R.id.action_http_error) {
            viewModel.loadBroken(); // T13: forced HTTP error
            return true;
        } else if (id == R.id.action_about) {
            AboutDialog.show(this);
            return true;
        }
        return super.onOptionsItemSelected(item); // Up
    }
}

package pt.upt.studenthub;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import java.util.Date;
import java.util.List;

/**
 * Compares Porto, Lisboa and Faro side by side (RF9): three parallel requests; if one fails the
 * other two are still shown and the failed place shows its own error.
 */
public class CompareActivity extends AppCompatActivity {

    public static final String EXTRA_UNIT = "pt.upt.studenthub.COMPARE_UNIT";

    private CompareViewModel viewModel;
    private String unit;
    private ProgressBar progress;
    private TextView tvStatus;
    private Button btnRefresh;
    private LinearLayout container;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_compare);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        String u = getIntent().getStringExtra(EXTRA_UNIT);
        unit = u == null ? Settings.UNIT_CELSIUS : u;

        progress = findViewById(R.id.progressCompare);
        tvStatus = findViewById(R.id.tvCompareStatus);
        btnRefresh = findViewById(R.id.btnCompareRefresh);
        container = findViewById(R.id.compareContainer);

        viewModel = new ViewModelProvider(this).get(CompareViewModel.class);
        btnRefresh.setOnClickListener(v -> viewModel.load(unit));

        viewModel.getStatus().observe(this, this::renderStatus);
        viewModel.getResults().observe(this, this::renderResults);

        // First visit only: after a rotation the status is not IDLE -> no new request
        if (viewModel.getStatus().getValue() == CompareViewModel.Status.IDLE) {
            viewModel.load(unit);
        }
    }

    private void renderStatus(CompareViewModel.Status s) {
        boolean loading = s == CompareViewModel.Status.LOADING;
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRefresh.setEnabled(!loading);
        switch (s) {
            case IDLE:
                tvStatus.setText(R.string.compare_status_idle);
                break;
            case LOADING:
                tvStatus.setText(R.string.compare_status_loading);
                break;
            case SUCCESS:
                Long ms = viewModel.getLastUpdate().getValue();
                tvStatus.setText(getString(R.string.compare_status_done,
                        android.text.format.DateFormat.getTimeFormat(this)
                                .format(new Date(ms == null ? 0 : ms))));
                break;
            case ERROR:
                tvStatus.setText(R.string.compare_all_failed);
                break;
        }
        invalidateOptionsMenu();
    }

    /** One card per place; a failed place shows its own error, the others show data. */
    private void renderResults(List<PlaceResult> results) {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (PlaceResult r : results) {
            View card = inflater.inflate(R.layout.item_compare, container, false);
            ((TextView) card.findViewById(R.id.tvCmpName)).setText(r.place.nameRes);
            ImageView icon = card.findViewById(R.id.ivCmpIcon);
            TextView max = card.findViewById(R.id.tvCmpMax);
            TextView min = card.findViewById(R.id.tvCmpMin);
            TextView rain = card.findViewById(R.id.tvCmpRain);
            TextView error = card.findViewById(R.id.tvCmpError);

            if (r.isOk()) {
                DayForecast d = r.today;
                icon.setImageResource(WeatherIcons.forCode(d.weatherCode));
                icon.setContentDescription(getString(WeatherCodes.describe(d.weatherCode)));
                max.setText(getString(R.string.row_temps,
                        UnitFormat.temp(this, d.tempMax, unit),
                        UnitFormat.temp(this, d.tempMin, unit)));
                min.setVisibility(View.GONE);
                rain.setText(getString(R.string.row_rain, UnitFormat.rain(this, d.rainProbability)));
            } else {
                icon.setImageResource(R.drawable.ic_wx_unknown);
                max.setVisibility(View.GONE);
                min.setVisibility(View.GONE);
                rain.setVisibility(View.GONE);
                error.setVisibility(View.VISIBLE);
                error.setText(ErrorTexts.of(this, r.failure));
            }
            container.addView(card);
            card.startAnimation(AnimationUtils.loadAnimation(this, R.anim.item_enter)); // RF12
        }
    }

    /** Inflates the comparison menu: refresh, debug failure and About. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_compare, menu);
        return true;
    }

    /** Disables Refresh while LOADING and syncs the debug check item. */
    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        boolean loading = viewModel.getStatus().getValue() == CompareViewModel.Status.LOADING;
        menu.findItem(R.id.action_refresh).setEnabled(!loading);
        menu.findItem(R.id.action_simulate_failure).setChecked(viewModel.isSimulateFailure());
        return super.onPrepareOptionsMenu(menu);
    }

    /** Refresh, debug failure at Faro (T11), About and the Up arrow. */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_refresh) {
            viewModel.load(unit);
            return true;
        } else if (id == R.id.action_simulate_failure) {
            viewModel.setSimulateFailure(!item.isChecked()); // T11: Faro fails, others still show
            viewModel.load(unit);
            return true;
        } else if (id == R.id.action_about) {
            AboutDialog.show(this);
            return true;
        } else if (id == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}

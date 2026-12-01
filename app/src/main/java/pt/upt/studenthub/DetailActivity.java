package pt.upt.studenthub;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

/**
 * Detail of one day (request B: hourly forecast) with a card enter animation (RF5).
 * "Mark / remove favorite" returns the result to ExplorerActivity (RF6) with setResult().
 */
public class DetailActivity extends AppCompatActivity {

    private static final String OWNER = "DetailActivity";
    private static final String KEY_CHANGED = "key_changed";

    private static final String X_PLACE = "pt.upt.studenthub.D_PLACE";
    private static final String X_DATE = "pt.upt.studenthub.D_DATE";
    private static final String X_CODE = "pt.upt.studenthub.D_CODE";
    private static final String X_MAX = "pt.upt.studenthub.D_MAX";
    private static final String X_MIN = "pt.upt.studenthub.D_MIN";
    private static final String X_RAIN = "pt.upt.studenthub.D_RAIN";
    private static final String X_UNIT = "pt.upt.studenthub.D_UNIT";
    private static final String X_THRESHOLD = "pt.upt.studenthub.D_THRESHOLD";
    private static final String X_FAVORITE = "pt.upt.studenthub.D_FAVORITE";

    /** Result extras (read by ExplorerActivity). */
    public static final String RESULT_PLACE = "pt.upt.studenthub.R_PLACE";
    public static final String RESULT_DATE = "pt.upt.studenthub.R_DATE";
    public static final String RESULT_FAVORITE = "pt.upt.studenthub.R_FAVORITE";

    private DetailViewModel viewModel;
    private DetailView detailView;
    private int placeIndex;
    private String date;
    private String unit;
    private int threshold;
    /** True once the favorite was changed: a recreated Activity must answer again (rotation). */
    private boolean changed;

    /** Builds the Intent with all the data the detail needs (RF5: data in extras). */
    public static Intent intentFor(Context context, int placeIndex, DayForecast day,
                                   Settings settings, boolean favorite) {
        return new Intent(context, DetailActivity.class)
                .putExtra(X_PLACE, placeIndex)
                .putExtra(X_DATE, day.date)
                .putExtra(X_CODE, day.weatherCode)
                .putExtra(X_MAX, day.tempMax)
                .putExtra(X_MIN, day.tempMin)
                .putExtra(X_RAIN, day.rainProbability)
                .putExtra(X_UNIT, settings.unit)
                .putExtra(X_THRESHOLD, settings.rainThreshold)
                .putExtra(X_FAVORITE, favorite);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LifecycleLog.log(OWNER, "onCreate (savedState=" + (savedInstanceState != null) + ")");
        setContentView(R.layout.activity_detail);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        Intent in = getIntent();
        placeIndex = in.getIntExtra(X_PLACE, 0);
        date = in.getStringExtra(X_DATE);
        unit = in.getStringExtra(X_UNIT);
        threshold = in.getIntExtra(X_THRESHOLD, 50);
        DayForecast day = new DayForecast(date, in.getIntExtra(X_CODE, -1),
                in.getDoubleExtra(X_MAX, Double.NaN), in.getDoubleExtra(X_MIN, Double.NaN),
                in.getIntExtra(X_RAIN, -1));

        detailView = new DetailView(findViewById(R.id.detailPanel));
        viewModel = new ViewModelProvider(this).get(DetailViewModel.class);
        viewModel.initFavorite(in.getBooleanExtra(X_FAVORITE, false));
        if (savedInstanceState != null && savedInstanceState.getBoolean(KEY_CHANGED, false)) {
            changed = true;
            publishResult(Boolean.TRUE.equals(viewModel.getFavorite().getValue()));
        }

        detailView.bindDay(Place.get(placeIndex), day, unit, Boolean.TRUE.equals(
                viewModel.getFavorite().getValue()));
        detailView.btnFavorite.setOnClickListener(v -> onFavoriteClicked());

        viewModel.getFavorite().observe(this, fav -> detailView.setFavorite(Boolean.TRUE.equals(fav)));
        viewModel.getStatus().observe(this, s -> renderDetail());
        viewModel.getHours().observe(this, h -> renderDetail());
        viewModel.getFailure().observe(this, f -> renderDetail());

        if (savedInstanceState == null) {
            detailView.animateCard();   // RF5: card with enter animation
        }
        // First visit only: after a rotation the status is not IDLE -> no new request
        if (viewModel.getStatus().getValue() == DetailViewModel.Status.IDLE) {
            viewModel.load(Place.get(placeIndex), date, unit);
        }
    }

    private void renderDetail() {
        detailView.render(viewModel.getStatus().getValue(), viewModel.getHours().getValue(),
                viewModel.getFailure().getValue(), unit, threshold);
    }

    private void onFavoriteClicked() {
        if (Boolean.TRUE.equals(viewModel.getFavorite().getValue())) {
            new AlertDialog.Builder(this)                           // RF7: confirm removal
                    .setTitle(R.string.dialog_remove_title)
                    .setMessage(R.string.dialog_remove_message)
                    .setPositiveButton(R.string.dialog_remove_yes, (d, w) -> applyFavorite(false))
                    .setNegativeButton(R.string.dialog_keep, null)
                    .show();
        } else {
            applyFavorite(true);
        }
    }

    private void applyFavorite(boolean favorite) {
        viewModel.setFavorite(favorite);
        changed = true;
        publishResult(favorite);                                     // RF6
        Toast.makeText(this, favorite ? R.string.toast_fav_added : R.string.toast_fav_removed,
                Toast.LENGTH_SHORT).show();                          // RF7
    }

    /** Returns the place, the day and the favorite state to ExplorerActivity (setResult). */
    private void publishResult(boolean favorite) {
        setResult(RESULT_OK, new Intent()
                .putExtra(RESULT_PLACE, placeIndex)
                .putExtra(RESULT_DATE, date)
                .putExtra(RESULT_FAVORITE, favorite));
    }

    // ---------------- Lifecycle log (RF18) ----------------

    @Override protected void onStart() { super.onStart(); LifecycleLog.log(OWNER, "onStart"); }
    @Override protected void onRestart() { super.onRestart(); LifecycleLog.log(OWNER, "onRestart"); }
    @Override protected void onResume() { super.onResume(); LifecycleLog.log(OWNER, "onResume"); }
    @Override protected void onPause() { LifecycleLog.log(OWNER, "onPause"); super.onPause(); }
    @Override protected void onStop() { LifecycleLog.log(OWNER, "onStop"); super.onStop(); }
    @Override protected void onDestroy() {
        LifecycleLog.log(OWNER, "onDestroy (finishing=" + isFinishing() + ")");
        super.onDestroy();
    }
    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        LifecycleLog.log(OWNER, "onSaveInstanceState");
        outState.putBoolean(KEY_CHANGED, changed);
    }

    // ---------------- Menu ----------------

    /** Inflates the menu with the About item. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu); // About
        return true;
    }

    /** About item and Up arrow (finish, like Back, so the result is delivered). */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_about) {
            AboutDialog.show(this);
            return true;
        } else if (item.getItemId() == android.R.id.home) {
            finish(); // like Back: keeps the Explorer instance and delivers the result
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}

package pt.upt.studenthub;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Settings of the variant (RF8): RadioGroup (unit, number of days), EditText (rain threshold,
 * interval) and CheckBox (periodic refresh). Validates the fields, shows the error on the field
 * and returns the choices with setResult() only when everything is valid.
 */
public class SettingsActivity extends AppCompatActivity {

    private RadioGroup rgUnit;
    private RadioGroup rgDays;
    private EditText etThreshold;
    private EditText etInterval;
    private CheckBox cbAutoRefresh;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        rgUnit = findViewById(R.id.rgUnit);
        rgDays = findViewById(R.id.rgDays);
        etThreshold = findViewById(R.id.etThreshold);
        etInterval = findViewById(R.id.etInterval);
        cbAutoRefresh = findViewById(R.id.cbAutoRefresh);

        // Only on the first creation; after a rotation Android restores the typed values
        if (savedInstanceState == null) {
            Settings s = Settings.from(getIntent(), Settings.defaults());
            rgUnit.check(s.isFahrenheit() ? R.id.rbFahrenheit : R.id.rbCelsius);
            rgDays.check(s.days == 3 ? R.id.rbDays3 : s.days == 5 ? R.id.rbDays5 : R.id.rbDays7);
            etThreshold.setText(String.valueOf(s.rainThreshold));
            etInterval.setText(String.valueOf(s.intervalSeconds));
            cbAutoRefresh.setChecked(s.autoRefresh);
        }

        findViewById(R.id.btnSave).setOnClickListener(v -> save());
        findViewById(R.id.btnSettingsCancel).setOnClickListener(v -> finish());
    }

    private void save() {
        Integer threshold = parseInRange(etThreshold, 0, 100, R.string.err_threshold);
        Integer interval = parseInRange(etInterval, Settings.MIN_INTERVAL_S,
                Settings.MAX_INTERVAL_S, R.string.err_interval);
        if (threshold == null || interval == null) {
            return; // error already shown on the field; nothing is returned
        }
        String unit = rgUnit.getCheckedRadioButtonId() == R.id.rbFahrenheit
                ? Settings.UNIT_FAHRENHEIT : Settings.UNIT_CELSIUS;
        int checked = rgDays.getCheckedRadioButtonId();
        int days = checked == R.id.rbDays3 ? 3 : checked == R.id.rbDays5 ? 5 : 7;

        Settings result = new Settings(unit, days, threshold, cbAutoRefresh.isChecked(), interval);
        setResult(RESULT_OK, result.putInto(new Intent()));
        finish();
    }

    /** Returns the integer in the field, or null (and shows the error on the field). */
    private Integer parseInRange(EditText field, int min, int max, int errorRes) {
        try {
            int value = Integer.parseInt(field.getText().toString().trim());
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // falls through to the error
        }
        field.setError(getString(errorRes));
        field.requestFocus();
        return null;
    }

    /** Inflates the menu with the About item. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    /** About item and Up arrow. */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_about) {
            AboutDialog.show(this);
            return true;
        } else if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}

package pt.upt.studenthub;

import android.content.Intent;

/**
 * User settings of the weekly forecast (variant V1). Immutable; kept in memory only
 * (persistence is Week 8), travels between activities as Intent extras.
 */
public final class Settings {

    public static final String UNIT_CELSIUS = "celsius";
    public static final String UNIT_FAHRENHEIT = "fahrenheit";

    public static final int MIN_INTERVAL_S = 10;
    public static final int MAX_INTERVAL_S = 3600;

    private static final String X_UNIT = "pt.upt.studenthub.SET_UNIT";
    private static final String X_DAYS = "pt.upt.studenthub.SET_DAYS";
    private static final String X_THRESHOLD = "pt.upt.studenthub.SET_THRESHOLD";
    private static final String X_AUTO = "pt.upt.studenthub.SET_AUTO";
    private static final String X_INTERVAL = "pt.upt.studenthub.SET_INTERVAL";

    /** UNIT_CELSIUS or UNIT_FAHRENHEIT (value of temperature_unit). */
    public final String unit;
    /** Number of forecast days: 3, 5 or 7. */
    public final int days;
    /** Rain probability (0-100 %) from which an hour/day is highlighted. */
    public final int rainThreshold;
    public final boolean autoRefresh;
    public final int intervalSeconds;

    public Settings(String unit, int days, int rainThreshold, boolean autoRefresh,
                    int intervalSeconds) {
        this.unit = unit;
        this.days = days;
        this.rainThreshold = rainThreshold;
        this.autoRefresh = autoRefresh;
        this.intervalSeconds = intervalSeconds;
    }

    /** Default settings: Celsius, 7 days, 50 %, periodic refresh every 60 s. */
    public static Settings defaults() {
        return new Settings(UNIT_CELSIUS, 7, 50, true, 60);
    }

    /** True when the unit is Fahrenheit. */
    public boolean isFahrenheit() {
        return UNIT_FAHRENHEIT.equals(unit);
    }

    /** Puts the settings into an Intent (extras). */
    public Intent putInto(Intent intent) {
        return intent.putExtra(X_UNIT, unit)
                .putExtra(X_DAYS, days)
                .putExtra(X_THRESHOLD, rainThreshold)
                .putExtra(X_AUTO, autoRefresh)
                .putExtra(X_INTERVAL, intervalSeconds);
    }

    /** Reads settings from an Intent; missing values come from the fallback. */
    public static Settings from(Intent intent, Settings fallback) {
        if (intent == null) {
            return fallback;
        }
        String unit = intent.getStringExtra(X_UNIT);
        return new Settings(
                unit == null ? fallback.unit : unit,
                intent.getIntExtra(X_DAYS, fallback.days),
                intent.getIntExtra(X_THRESHOLD, fallback.rainThreshold),
                intent.getBooleanExtra(X_AUTO, fallback.autoRefresh),
                intent.getIntExtra(X_INTERVAL, fallback.intervalSeconds));
    }

    /** Two settings are equal when all the values are equal. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Settings)) {
            return false;
        }
        Settings s = (Settings) o;
        return unit.equals(s.unit) && days == s.days && rainThreshold == s.rainThreshold
                && autoRefresh == s.autoRefresh && intervalSeconds == s.intervalSeconds;
    }

    /** Hash consistent with {@link #equals(Object)}. */
    @Override
    public int hashCode() {
        int h = unit.hashCode();
        h = 31 * h + days;
        h = 31 * h + rainThreshold;
        h = 31 * h + (autoRefresh ? 1 : 0);
        h = 31 * h + intervalSeconds;
        return h;
    }
}

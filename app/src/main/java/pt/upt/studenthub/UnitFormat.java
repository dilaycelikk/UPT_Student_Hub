package pt.upt.studenthub;

import android.content.Context;

/** Formats temperatures and rain probabilities with the unit of the settings. */
public final class UnitFormat {

    private UnitFormat() { }

    /** "18 °C" / "64 °F" / "--" when the server sent null. */
    public static String temp(Context context, double value, String unit) {
        if (Double.isNaN(value)) {
            return context.getString(R.string.value_unknown);
        }
        return context.getString(Settings.UNIT_FAHRENHEIT.equals(unit)
                ? R.string.temp_fahrenheit : R.string.temp_celsius, value);
    }

    /** "40%" / "--" when unknown (-1). */
    public static String rain(Context context, int percent) {
        return percent < 0
                ? context.getString(R.string.value_unknown)
                : context.getString(R.string.rain_pct, percent);
    }
}

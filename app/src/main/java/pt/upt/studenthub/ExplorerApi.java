package pt.upt.studenthub;

import android.net.Uri;

/**
 * Builds EVERY URL of Module 3 with Uri.Builder (RT4): no URL is written anywhere else.
 * Service: Open-Meteo (free, HTTPS, no API key).
 */
public final class ExplorerApi {

    private static final String TIMEZONE = "Europe/Lisbon";
    private static final String DAILY_FIELDS =
            "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max";
    private static final String HOURLY_FIELDS =
            "temperature_2m,precipitation_probability,weather_code";

    private ExplorerApi() { }

    /** Request A: daily forecast for {@code days} days (3, 5 or 7). */
    public static String dailyUrl(Place place, int days, String unit) {
        return base("forecast", place, unit)
                .appendQueryParameter("daily", DAILY_FIELDS)
                .appendQueryParameter("forecast_days", String.valueOf(days))
                .appendQueryParameter("timezone", TIMEZONE)
                .build().toString();
    }

    /** Request B: the 24 hours of one day ({@code date} = "yyyy-MM-dd"). */
    public static String hourlyUrl(Place place, String date, String unit) {
        return base("forecast", place, unit)
                .appendQueryParameter("hourly", HOURLY_FIELDS)
                .appendQueryParameter("start_date", date)
                .appendQueryParameter("end_date", date)
                .appendQueryParameter("timezone", TIMEZONE)
                .build().toString();
    }

    /** Comparison: today's max, min and rain probability of one place (one day only). */
    public static String compareUrl(Place place, String unit) {
        return base("forecast", place, unit)
                .appendQueryParameter("daily", DAILY_FIELDS)
                .appendQueryParameter("forecast_days", "1")
                .appendQueryParameter("timezone", TIMEZONE)
                .build().toString();
    }

    /** Same request to a path that does not exist: the server answers with an HTTP 404 (debug). */
    public static String brokenUrl() {
        return base("forecast-does-not-exist", Place.get(0), Settings.UNIT_CELSIUS)
                .appendQueryParameter("daily", DAILY_FIELDS)
                .appendQueryParameter("timezone", TIMEZONE)
                .build().toString();
    }

    private static Uri.Builder base(String path, Place place, String unit) {
        Uri.Builder b = new Uri.Builder()
                .scheme("https")
                .authority("api.open-meteo.com")
                .appendPath("v1")
                .appendPath(path)
                .appendQueryParameter("latitude", String.valueOf(place.latitude))
                .appendQueryParameter("longitude", String.valueOf(place.longitude));
        if (Settings.UNIT_FAHRENHEIT.equals(unit)) {
            b.appendQueryParameter("temperature_unit", "fahrenheit");
        }
        return b;
    }
}

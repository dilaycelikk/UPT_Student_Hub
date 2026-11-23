package pt.upt.studenthub;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * org.json -> immutable models (RT5). Open-Meteo sends parallel arrays aligned with "time";
 * values may be JSON null, so every element is read with opt* (never a crash on null).
 */
public final class ExplorerParser {

    private ExplorerParser() { }

    /** Parses the response of request A (or of the comparison request). */
    public static List<DayForecast> parseDaily(String json) throws JSONException {
        JSONObject daily = new JSONObject(json).getJSONObject("daily");
        JSONArray time = daily.getJSONArray("time");
        JSONArray code = daily.optJSONArray("weather_code");
        JSONArray max = daily.optJSONArray("temperature_2m_max");
        JSONArray min = daily.optJSONArray("temperature_2m_min");
        JSONArray rain = daily.optJSONArray("precipitation_probability_max");

        List<DayForecast> out = new ArrayList<>();
        for (int i = 0; i < time.length(); i++) {
            if (time.isNull(i)) {
                continue;
            }
            out.add(new DayForecast(time.getString(i), intAt(code, i), doubleAt(max, i),
                    doubleAt(min, i), intAt(rain, i)));
        }
        return Collections.unmodifiableList(out);
    }

    /** Parses the response of request B. */
    public static List<HourForecast> parseHourly(String json) throws JSONException {
        JSONObject hourly = new JSONObject(json).getJSONObject("hourly");
        JSONArray time = hourly.getJSONArray("time");
        JSONArray temp = hourly.optJSONArray("temperature_2m");
        JSONArray rain = hourly.optJSONArray("precipitation_probability");
        JSONArray code = hourly.optJSONArray("weather_code");

        List<HourForecast> out = new ArrayList<>();
        for (int i = 0; i < time.length(); i++) {
            if (time.isNull(i)) {
                continue;
            }
            out.add(new HourForecast(time.getString(i), doubleAt(temp, i), intAt(rain, i),
                    intAt(code, i)));
        }
        return Collections.unmodifiableList(out);
    }

    /** Element i as int, or -1 when the array is missing or the value is null. */
    private static int intAt(JSONArray array, int i) {
        return array == null ? -1 : array.optInt(i, -1);
    }

    /** Element i as double, or NaN when the array is missing or the value is null. */
    private static double doubleAt(JSONArray array, int i) {
        return array == null ? Double.NaN : array.optDouble(i, Double.NaN);
    }
}

package pt.upt.studenthub;

/** One hour of the hourly forecast (request B). Immutable. Unknown values: NaN / -1. */
public final class HourForecast {

    /** ISO time, e.g. "2026-11-03T14:00". */
    public final String time;
    public final double temperature;   // NaN when unknown
    public final int rainProbability;  // -1 when unknown
    public final int weatherCode;      // -1 when unknown

    /** Creates the forecast of one hour. */
    public HourForecast(String time, double temperature, int rainProbability, int weatherCode) {
        this.time = time;
        this.temperature = temperature;
        this.rainProbability = rainProbability;
        this.weatherCode = weatherCode;
    }

    /** "2026-11-03T14:00" -> "14:00". */
    public String hour() {
        int t = time.indexOf('T');
        return t >= 0 ? time.substring(t + 1) : time;
    }
}

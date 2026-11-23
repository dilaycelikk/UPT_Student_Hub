package pt.upt.studenthub;

/** One day of the daily forecast (request A). Immutable. Unknown (null) values: NaN / -1. */
public final class DayForecast {

    /** ISO date, e.g. "2026-11-03". */
    public final String date;
    /** WMO weather code, or -1 when the server sent null. */
    public final int weatherCode;
    public final double tempMax;   // NaN when unknown
    public final double tempMin;   // NaN when unknown
    /** Maximum precipitation probability in percent, or -1 when unknown. */
    public final int rainProbability;

    public DayForecast(String date, int weatherCode, double tempMax, double tempMin,
                       int rainProbability) {
        this.date = date;
        this.weatherCode = weatherCode;
        this.tempMax = tempMax;
        this.tempMin = tempMin;
        this.rainProbability = rainProbability;
    }
}

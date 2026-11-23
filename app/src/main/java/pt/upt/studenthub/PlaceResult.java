package pt.upt.studenthub;

/** Result of ONE of the three parallel comparison requests: either data or a failure. Immutable. */
public final class PlaceResult {

    public final Place place;
    /** Today's forecast, or null when the request failed. */
    public final DayForecast today;
    /** The failure, or null when the request succeeded. */
    public final Failure failure;

    /** Creates the result of one place: data or failure. */
    public PlaceResult(Place place, DayForecast today, Failure failure) {
        this.place = place;
        this.today = today;
        this.failure = failure;
    }

    /** True when the request succeeded and has data. */
    public boolean isOk() {
        return failure == null && today != null;
    }
}

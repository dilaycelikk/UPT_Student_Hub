package pt.upt.studenthub;

/** A location with coordinates. Immutable. The name is a string resource (RT9). */
public final class Place {

    /** String resource of the place name (Porto, Lisboa, Faro). */
    public final int nameRes;
    public final double latitude;
    public final double longitude;

    /** Creates a place. */
    public Place(int nameRes, double latitude, double longitude) {
        this.nameRes = nameRes;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    /** The three places of the assignment (variant V1). Index 0 is the default location. */
    public static final Place[] ALL = {
            new Place(R.string.menu_porto, 41.15, -8.61),
            new Place(R.string.menu_lisboa, 38.72, -9.14),
            new Place(R.string.menu_faro, 37.02, -7.93)
    };

    /** Returns the place at the given index (0 = Porto). */
    public static Place get(int index) {
        return ALL[index];
    }
}

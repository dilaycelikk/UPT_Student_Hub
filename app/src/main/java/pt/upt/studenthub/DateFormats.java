package pt.upt.studenthub;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Date helpers (java.time needs API 26; minSdk is 24). */
public final class DateFormats {

    private DateFormats() { }

    /** "2026-11-03" -> "Tue 03/11" (day names follow the device language). */
    public static String dayLabel(String isoDate) {
        if (isoDate == null) {
            return "";
        }
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate);
            return new SimpleDateFormat("EEE dd/MM", Locale.getDefault()).format(d);
        } catch (ParseException e) {
            return isoDate;
        }
    }
}

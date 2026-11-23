package pt.upt.studenthub;

import android.content.Context;

/** UI helper: converts a Failure (no Context in the ViewModel) into text from strings.xml. */
public final class ErrorTexts {

    private ErrorTexts() { }

    /** Returns the message of strings.xml for the failure (null counts as no connection). */
    public static String of(Context context, Failure failure) {
        if (failure == null) {
            return context.getString(R.string.err_no_connection);
        }
        switch (failure.type) {
            case TIMEOUT:
                return context.getString(R.string.err_timeout);
            case HTTP:
                return context.getString(R.string.err_http, failure.httpCode);
            case PARSE:
                return context.getString(R.string.err_parse);
            default:
                return context.getString(R.string.err_no_connection);
        }
    }
}

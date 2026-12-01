package pt.upt.studenthub;

import android.util.Log;

/** RF18: lifecycle log with an own tag. Logcat filter: UPT_LIFECYCLE. */
public final class LifecycleLog {

    public static final String TAG = "UPT_LIFECYCLE";

    private LifecycleLog() { }

    /** Writes one lifecycle line to Logcat with the tag UPT_LIFECYCLE. */
    public static void log(String owner, String callback) {
        Log.d(TAG, owner + "." + callback);
    }
}

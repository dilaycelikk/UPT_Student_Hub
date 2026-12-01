package pt.upt.studenthub;

import androidx.annotation.DrawableRes;

/** Chooses the vector icon from the WMO weather code (RF2: the icon changes with the value). */
public final class WeatherIcons {

    private WeatherIcons() { }

    /** Returns the vector icon for a WMO weather code. */
    @DrawableRes
    public static int forCode(int code) {
        if (code == 0 || code == 1) return R.drawable.ic_wx_sun;
        if (code == 2 || code == 3) return R.drawable.ic_wx_cloud;
        if (code == 45 || code == 48) return R.drawable.ic_wx_fog;
        if ((code >= 51 && code <= 57) || (code >= 61 && code <= 67)
                || (code >= 80 && code <= 82)) return R.drawable.ic_wx_rain;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return R.drawable.ic_wx_snow;
        if (code >= 95 && code <= 99) return R.drawable.ic_wx_storm;
        return R.drawable.ic_wx_unknown;
    }
}

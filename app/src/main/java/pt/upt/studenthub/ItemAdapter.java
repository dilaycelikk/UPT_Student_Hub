package pt.upt.studenthub;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Custom adapter of the ListView with the ViewHolder pattern (RF2): each row shows the day,
 * max/min, rain probability and a weather icon that changes with the WMO code; a star marks favorites.
 */
public class ItemAdapter extends BaseAdapter {

    private final Context context;
    private final LayoutInflater inflater;

    private List<DayForecast> items = Collections.emptyList();
    private Set<String> favorites = Collections.emptySet();
    private int placeIndex;
    private String unit = Settings.UNIT_CELSIUS;
    private int rainThreshold = 100;
    private String selectedDate;

    /** Creates the adapter.
     *
     * @param context used to inflate the rows and to read strings */
    public ItemAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    /** Replaces the data shown by the list (called on the UI thread). */
    public void setData(List<DayForecast> items, Set<String> favorites, int placeIndex,
                        Settings settings, String selectedDate) {
        this.items = items;
        this.favorites = favorites;
        this.placeIndex = placeIndex;
        this.unit = settings.unit;
        this.rainThreshold = settings.rainThreshold;
        this.selectedDate = selectedDate;
        notifyDataSetChanged();
    }

    /** Number of rows. */
    @Override
    public int getCount() {
        return items.size();
    }

    /** The forecast of the row. */
    @Override
    public DayForecast getItem(int position) {
        return items.get(position);
    }

    /** Row id (the position). */
    @Override
    public long getItemId(int position) {
        return position;
    }

    /** Builds or reuses a row using the ViewHolder pattern. */
    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_day, parent, false);
            h = new ViewHolder(convertView);
            convertView.setTag(h);
        } else {
            h = (ViewHolder) convertView.getTag();
        }

        DayForecast d = getItem(position);
        h.icon.setImageResource(WeatherIcons.forCode(d.weatherCode));
        h.icon.setContentDescription(context.getString(WeatherCodes.describe(d.weatherCode)));
        h.day.setText(DateFormats.dayLabel(d.date));
        h.temps.setText(context.getString(R.string.row_temps,
                UnitFormat.temp(context, d.tempMax, unit),
                UnitFormat.temp(context, d.tempMin, unit)));
        h.rain.setText(context.getString(R.string.row_rain,
                UnitFormat.rain(context, d.rainProbability)));

        boolean alert = d.rainProbability >= 0 && d.rainProbability >= rainThreshold;
        h.rain.setTextColor(alert ? ContextCompat.getColor(context, R.color.rain_alert)
                : h.defaultRainColor);
        h.rain.setTypeface(null, alert ? Typeface.BOLD : Typeface.NORMAL);

        h.favorite.setVisibility(favorites.contains(placeIndex + "|" + d.date)
                ? View.VISIBLE : View.GONE);
        convertView.setBackgroundColor(d.date.equals(selectedDate)
                ? ContextCompat.getColor(context, R.color.selected_row) : Color.TRANSPARENT);
        return convertView;
    }

    /** Keeps the findViewById results: avoids searching the views again on every scroll. */
    private static final class ViewHolder {
        final ImageView icon;
        final TextView day;
        final TextView temps;
        final TextView rain;
        final ImageView favorite;
        final int defaultRainColor;

        ViewHolder(View root) {
            icon = root.findViewById(R.id.ivWeatherIcon);
            day = root.findViewById(R.id.tvDay);
            temps = root.findViewById(R.id.tvTemps);
            rain = root.findViewById(R.id.tvRain);
            favorite = root.findViewById(R.id.ivFavorite);
            defaultRainColor = rain.getCurrentTextColor();
        }
    }
}

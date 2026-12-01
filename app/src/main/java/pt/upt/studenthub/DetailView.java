package pt.upt.studenthub;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.List;

/**
 * Fills the detail card (view_detail_card.xml). Shared by DetailActivity (portrait) and by the
 * detail panel of ExplorerActivity (landscape), so both screens look and behave the same.
 */
public final class DetailView {

    private final Context context;
    private final View root;
    private final TextView tvTitle;
    private final TextView tvSummary;
    private final TextView tvStatus;
    private final ProgressBar progress;
    private final LinearLayout hoursContainer;
    public final Button btnFavorite;

    /** Creates the helper.
     *
     * @param root root view of view_detail_card.xml */
    public DetailView(View root) {
        this.root = root;
        this.context = root.getContext();
        tvTitle = root.findViewById(R.id.tvDetailTitle);
        tvSummary = root.findViewById(R.id.tvDetailSummary);
        tvStatus = root.findViewById(R.id.tvDetailStatus);
        progress = root.findViewById(R.id.detailProgress);
        hoursContainer = root.findViewById(R.id.hoursContainer);
        btnFavorite = root.findViewById(R.id.btnFavorite);
    }

    /** Title, summary of the day and favorite button. */
    public void bindDay(Place place, DayForecast day, String unit, boolean favorite) {
        tvTitle.setText(context.getString(R.string.detail_title, context.getString(place.nameRes),
                DateFormats.dayLabel(day.date)));
        tvSummary.setText(context.getString(R.string.detail_summary,
                UnitFormat.temp(context, day.tempMax, unit),
                UnitFormat.temp(context, day.tempMin, unit),
                UnitFormat.rain(context, day.rainProbability)));
        setFavorite(favorite);
        btnFavorite.setEnabled(true);
    }

    /** Updates the label of the favorite button. */
    public void setFavorite(boolean favorite) {
        btnFavorite.setText(favorite ? R.string.btn_unmark_favorite : R.string.btn_mark_favorite);
    }

    /** Landscape panel without a selected day. */
    public void showPlaceholder() {
        tvTitle.setText("");
        tvSummary.setText("");
        btnFavorite.setEnabled(false);
        progress.setVisibility(View.GONE);
        hoursContainer.removeAllViews();
        tvStatus.setText(R.string.detail_select_hint);
    }

    /** Draws the state of request B (loading / hours / empty / error). */
    public void render(DetailViewModel.Status status, List<HourForecast> hours, Failure failure,
                       String unit, int rainThreshold) {
        progress.setVisibility(status == DetailViewModel.Status.LOADING
                ? View.VISIBLE : View.GONE);
        switch (status) {
            case IDLE:
                hoursContainer.removeAllViews();
                tvStatus.setText(R.string.detail_select_hint);
                break;
            case LOADING:
                hoursContainer.removeAllViews();
                tvStatus.setText(R.string.detail_loading);
                break;
            case SUCCESS:
                tvStatus.setText(context.getString(R.string.detail_ready, rainThreshold));
                fillHours(hours, unit, rainThreshold);
                break;
            case EMPTY:
                hoursContainer.removeAllViews();
                tvStatus.setText(R.string.detail_empty);
                break;
            case ERROR:
                hoursContainer.removeAllViews();
                tvStatus.setText(ErrorTexts.of(context, failure));
                break;
        }
    }

    /** One row per hour; hours with rain >= threshold are highlighted (V1 detail rule). */
    private void fillHours(List<HourForecast> hours, String unit, int rainThreshold) {
        hoursContainer.removeAllViews();
        int navy = ContextCompat.getColor(context, R.color.upt_navy);
        int highlight = ContextCompat.getColor(context, R.color.rain_highlight);
        int pad = context.getResources().getDimensionPixelSize(R.dimen.spacing_xs);

        for (HourForecast h : hours) {
            TextView tv = new TextView(context);
            tv.setText(context.getString(R.string.hour_row, h.hour(),
                    UnitFormat.temp(context, h.temperature, unit),
                    UnitFormat.rain(context, h.rainProbability)));
            tv.setTextColor(navy); // the card background is always light
            tv.setPadding(pad, pad, pad, pad);
            tv.setGravity(android.view.Gravity.CENTER_VERTICAL);

            Drawable icon = ContextCompat.getDrawable(context, WeatherIcons.forCode(h.weatherCode));
            tv.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
            tv.setCompoundDrawablePadding(pad * 2);

            if (h.rainProbability >= 0 && h.rainProbability >= rainThreshold) {
                tv.setBackgroundColor(highlight);
                tv.setTypeface(null, Typeface.BOLD);
            }
            hoursContainer.addView(tv);
        }
        // Week 5: the hours enter with the same XML animation as the list rows
        hoursContainer.startAnimation(AnimationUtils.loadAnimation(context, R.anim.item_enter));
    }

    /** Animates the whole card (RF5/RF12). */
    public void animateCard() {
        root.startAnimation(AnimationUtils.loadAnimation(context, R.anim.item_enter));
    }
}

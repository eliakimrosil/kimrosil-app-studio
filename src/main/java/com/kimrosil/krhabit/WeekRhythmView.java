package com.kimrosil.krhabit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Editorial 7-Day Week Rhythm Strip showing daily completion ratios for the past 7 days.
 * Each day renders a miniature momentum ring (empty, partial arc, or solid filled with checkmark)
 * above its crisp day-of-week label, with Today subtly anchored.
 */
public class WeekRhythmView extends View {

    private final float[] ratios = new float[7]; // index 0 = 6 days ago, index 6 = today
    private final String[] dayLabels = new String[7];
    private final String[] dayNumbers = new String[7];

    private Paint trackPaint;
    private Paint arcPaint;
    private Paint fillPaint;
    private Paint checkPaint;
    private Paint todayPillPaint;
    private Paint labelPaint;
    private Paint labelTodayPaint;
    private final RectF oval = new RectF();
    private final Path checkPath = new Path();
    private float density;

    public WeekRhythmView(Context context) {
        super(context);
        init(context);
    }

    public WeekRhythmView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public WeekRhythmView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;

        Typeface mediumTf = null;
        Typeface boldTf = null;
        try {
            mediumTf = context.getResources().getFont(R.font.jakarta_medium);
            boldTf = context.getResources().getFont(R.font.jakarta_bold);
        } catch (Throwable ignored) {
        }

        trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(2.4f * density);
        trackPaint.setColor(context.getColor(R.color.progress_track));

        int accentFill = AccentPalette.resolveAttrColor(context, R.attr.colorAccentFill, R.color.primary_accent);
        int onAccent = AccentPalette.resolveAttrColor(context, R.attr.colorAccentOnFill, R.color.text_on_accent);

        arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(2.6f * density);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setColor(accentFill);

        fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(accentFill);

        checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        checkPaint.setStyle(Paint.Style.STROKE);
        checkPaint.setStrokeWidth(2.0f * density);
        checkPaint.setStrokeCap(Paint.Cap.ROUND);
        checkPaint.setStrokeJoin(Paint.Join.ROUND);
        checkPaint.setColor(onAccent);

        todayPillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        todayPillPaint.setStyle(Paint.Style.FILL);
        todayPillPaint.setColor(context.getColor(R.color.bg_surface_elevated));

        labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(11f * density);
        labelPaint.setColor(context.getColor(R.color.text_tertiary));
        if (mediumTf != null) labelPaint.setTypeface(mediumTf);

        labelTodayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelTodayPaint.setTextAlign(Paint.Align.CENTER);
        labelTodayPaint.setTextSize(11f * density);
        labelTodayPaint.setColor(context.getColor(R.color.text_primary));
        if (boldTf != null) {
            labelTodayPaint.setTypeface(boldTf);
        } else {
            labelTodayPaint.setFakeBoldText(true);
        }

        refreshCalendarLabels();
    }

    private void refreshCalendarLabels() {
        SimpleDateFormat dayFmt = new SimpleDateFormat("EEEEE", Locale.US);
        SimpleDateFormat numFmt = new SimpleDateFormat("d", Locale.US);
        Calendar cal = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            Calendar c = (Calendar) cal.clone();
            c.add(Calendar.DAY_OF_YEAR, i - 6);
            dayLabels[i] = dayFmt.format(c.getTime());
            dayNumbers[i] = numFmt.format(c.getTime());
        }
    }

    /**
     * @param sevenDayRatios length-7 array where index 0 is 6 days ago and index 6 is today, values in [0f, 1f].
     */
    public void setDailyRatios(float[] sevenDayRatios) {
        refreshCalendarLabels();
        if (sevenDayRatios != null) {
            for (int i = 0; i < 7 && i < sevenDayRatios.length; i++) {
                ratios[i] = Math.max(0f, Math.min(1f, sevenDayRatios[i]));
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float colWidth = w / 7f;
        float ringRadius = 11.5f * density;
        float ringCenterY = 18f * density;
        float labelY = ringCenterY + ringRadius + 16f * density;

        for (int i = 0; i < 7; i++) {
            float cx = colWidth * i + (colWidth / 2f);
            boolean isToday = (i == 6);
            float ratio = ratios[i];

            // Soft capsule highlight behind Today column
            if (isToday) {
                float pillW = Math.min(colWidth - 4f * density, 40f * density);
                RectF pill = new RectF(cx - pillW / 2f, 2f * density, cx + pillW / 2f, h - 2f * density);
                canvas.drawRoundRect(pill, 10f * density, 10f * density, todayPillPaint);
            }

            if (ratio >= 0.999f) {
                // Fully completed day: solid pigment circle with crisp check
                canvas.drawCircle(cx, ringCenterY, ringRadius, fillPaint);
                checkPath.reset();
                checkPath.moveTo(cx - 4.2f * density, ringCenterY + 0.3f * density);
                checkPath.lineTo(cx - 1.2f * density, ringCenterY + 3.4f * density);
                checkPath.lineTo(cx + 4.5f * density, ringCenterY - 3.2f * density);
                canvas.drawPath(checkPath, checkPaint);
            } else {
                oval.set(cx - ringRadius, ringCenterY - ringRadius, cx + ringRadius, ringCenterY + ringRadius);
                canvas.drawOval(oval, trackPaint);

                if (ratio > 0.01f) {
                    float sweep = Math.max(18f, ratio * 360f);
                    canvas.drawArc(oval, -90f, sweep, false, arcPaint);
                }
            }

            canvas.drawText(dayLabels[i], cx, labelY, isToday ? labelTodayPaint : labelPaint);
        }
    }
}

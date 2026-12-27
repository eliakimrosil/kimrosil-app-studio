package com.kimrosil.krhabit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Calendar-aligned 10-Week Consistency Heatmap with real weekday rows (Mon–Sun),
 * accurate month headers, Today outline anchor, and interactive tap-to-toggle backfill.
 */
public class HeatmapGridView extends View {

    public interface OnDayToggleListener {
        void onDayToggled(String dateStr);
    }

    private static final int ROWS = 7;  // Mon (0) .. Sun (6)
    private static final int COLS = 10; // 10 calendar weeks (~70 days)
    private static final String[] ROW_LABELS = {"M", "", "W", "", "F", "", "S"};

    private Paint paintCell;
    private Paint paintTodayStroke;
    private Paint paintLabel;
    private final RectF rectCell = new RectF();

    private final Set<String> completedDates = new HashSet<>();
    private final String[][] cellDates = new String[COLS][ROWS];
    private final boolean[][] cellFuture = new boolean[COLS][ROWS];
    private final String[] colMonthLabels = new String[COLS];

    private int colorEmpty;
    private int colorDone;
    private int colorTodayRing;
    private float density;

    // Layout metrics cached for hit-testing
    private float gridStartX, gridStartY, cellSize, cellSpacing;
    private OnDayToggleListener dayToggleListener;

    public HeatmapGridView(Context context) {
        super(context);
        init(context);
    }

    public HeatmapGridView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public HeatmapGridView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;

        colorEmpty = context.getColor(R.color.heatmap_0);
        colorDone = context.getColor(R.color.primary_accent);
        colorTodayRing = context.getColor(R.color.text_primary);

        paintCell = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintCell.setStyle(Paint.Style.FILL);

        paintTodayStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintTodayStroke.setStyle(Paint.Style.STROKE);
        paintTodayStroke.setStrokeWidth(1.6f * density);
        paintTodayStroke.setColor(colorTodayRing);

        paintLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintLabel.setTextSize(10.5f * density);
        paintLabel.setColor(context.getColor(R.color.text_tertiary));
        try {
            Typeface tf = context.getResources().getFont(R.font.jakarta_medium);
            if (tf != null) paintLabel.setTypeface(tf);
        } catch (Throwable ignored) {
        }

        buildCalendarMatrix();
    }

    private void buildCalendarMatrix() {
        SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat monthFmt = new SimpleDateFormat("MMM", Locale.US);

        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        long todayMs = today.getTimeInMillis();

        // Map Calendar.DAY_OF_WEEK (Sun=1, Mon=2..Sat=7) -> Mon=0..Sun=6
        int dow = today.get(Calendar.DAY_OF_WEEK);
        int todayRow = (dow == Calendar.SUNDAY) ? 6 : (dow - Calendar.MONDAY);

        // Start of current week (Monday)
        Calendar startMonday = (Calendar) today.clone();
        startMonday.add(Calendar.DAY_OF_YEAR, -todayRow);
        // Go back (COLS - 1) weeks
        startMonday.add(Calendar.WEEK_OF_YEAR, -(COLS - 1));

        int prevMonth = -1;
        for (int c = 0; c < COLS; c++) {
            colMonthLabels[c] = null;
            for (int r = 0; r < ROWS; r++) {
                Calendar cellCal = (Calendar) startMonday.clone();
                cellCal.add(Calendar.DAY_OF_YEAR, c * 7 + r);
                cellDates[c][r] = isoFmt.format(cellCal.getTime());
                cellFuture[c][r] = cellCal.getTimeInMillis() > todayMs;

                int m = cellCal.get(Calendar.MONTH);
                if (r == 0 && m != prevMonth) {
                    colMonthLabels[c] = monthFmt.format(cellCal.getTime());
                    prevMonth = m;
                }
            }
        }
    }

    public void setOnDayToggleListener(OnDayToggleListener listener) {
        this.dayToggleListener = listener;
    }

    public void setCompletedDates(Set<String> dates) {
        completedDates.clear();
        if (dates != null) {
            completedDates.addAll(dates);
        }
        buildCalendarMatrix();
        invalidate();
    }

    /**
     * Backward-compatible setter from chronological boolean history ending today.
     */
    public void setHistory(List<Boolean> history) {
        completedDates.clear();
        if (history != null && !history.isEmpty()) {
            SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Calendar cal = Calendar.getInstance();
            int n = history.size();
            for (int i = 0; i < n; i++) {
                Boolean done = history.get(i);
                if (done != null && done) {
                    Calendar c = (Calendar) cal.clone();
                    c.add(Calendar.DAY_OF_YEAR, -(n - 1 - i));
                    completedDates.add(isoFmt.format(c.getTime()));
                }
            }
        }
        buildCalendarMatrix();
        invalidate();
    }

    public void setAccentColor(int color) {
        this.colorDone = color;
        invalidate();
    }

    public int countVisibleCompletions() {
        int count = 0;
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                if (!cellFuture[c][r] && completedDates.contains(cellDates[c][r])) {
                    count++;
                }
            }
        }
        return count;
    }

    public int countVisibleActiveDays() {
        int count = 0;
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                if (!cellFuture[c][r]) count++;
            }
        }
        return count;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        String todayStr = DatabaseHelper.getTodayDateString();

        float leftLabelSpace = 20f * density;
        float topLabelSpace = 18f * density;
        float rightPad = 2f * density;
        float bottomPad = 4f * density;

        float availW = w - leftLabelSpace - rightPad;
        float availH = h - topLabelSpace - bottomPad;

        cellSpacing = 5f * density;
        float maxCellW = (availW - (COLS - 1) * cellSpacing) / COLS;
        float maxCellH = (availH - (ROWS - 1) * cellSpacing) / ROWS;
        cellSize = Math.max(4f * density, Math.min(maxCellW, maxCellH));

        float totalGridW = COLS * cellSize + (COLS - 1) * cellSpacing;
        float totalGridH = ROWS * cellSize + (ROWS - 1) * cellSpacing;

        gridStartX = leftLabelSpace + Math.max(0f, (availW - totalGridW) / 2f);
        gridStartY = topLabelSpace + Math.max(0f, (availH - totalGridH) / 2f);

        float cornerR = Math.min(4.5f * density, cellSize * 0.28f);

        // Draw Month Headers (prevent cramped adjacent labels on 1-week stub columns)
        paintLabel.setTextAlign(Paint.Align.LEFT);
        int lastDrawnCol = -3;
        for (int c = 0; c < COLS; c++) {
            if (colMonthLabels[c] != null) {
                // Skip column 0 stub label if column 1 immediately starts a new month
                if (c == 0 && COLS > 1 && colMonthLabels[1] != null) {
                    continue;
                }
                if (c - lastDrawnCol >= 2) {
                    float x = gridStartX + c * (cellSize + cellSpacing);
                    canvas.drawText(colMonthLabels[c], x, gridStartY - 6f * density, paintLabel);
                    lastDrawnCol = c;
                }
            }
        }

        // Draw Weekday Row Labels
        paintLabel.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = paintLabel.getFontMetrics();
        float textCenterOffset = -(fm.ascent + fm.descent) / 2f;
        for (int r = 0; r < ROWS; r++) {
            if (!ROW_LABELS[r].isEmpty()) {
                float cy = gridStartY + r * (cellSize + cellSpacing) + (cellSize / 2f);
                canvas.drawText(ROW_LABELS[r], gridStartX - 12f * density, cy + textCenterOffset, paintLabel);
            }
        }

        // Draw Calendar Cells
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                float left = gridStartX + c * (cellSize + cellSpacing);
                float top = gridStartY + r * (cellSize + cellSpacing);
                rectCell.set(left, top, left + cellSize, top + cellSize);

                if (cellFuture[c][r]) {
                    paintCell.setColor(colorEmpty);
                    paintCell.setAlpha(70);
                    canvas.drawRoundRect(rectCell, cornerR, cornerR, paintCell);
                    paintCell.setAlpha(255);
                    continue;
                }

                String dateStr = cellDates[c][r];
                boolean done = completedDates.contains(dateStr);
                boolean isToday = todayStr.equals(dateStr);

                paintCell.setColor(done ? colorDone : colorEmpty);
                paintCell.setAlpha(255);
                canvas.drawRoundRect(rectCell, cornerR, cornerR, paintCell);

                if (isToday) {
                    float inset = 1.0f * density;
                    rectCell.inset(inset, inset);
                    paintTodayStroke.setColor(done ? HabitColors.getContrastIconColor(colorDone) : colorTodayRing);
                    paintTodayStroke.setAlpha(done ? 180 : 140);
                    canvas.drawRoundRect(rectCell, Math.max(2f, cornerR - inset), Math.max(2f, cornerR - inset), paintTodayStroke);
                }
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (dayToggleListener == null) return super.onTouchEvent(event);

        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = event.getX();
            float y = event.getY();
            float step = cellSize + cellSpacing;
            if (step > 0 && x >= gridStartX && y >= gridStartY) {
                int c = (int) ((x - gridStartX) / step);
                int r = (int) ((y - gridStartY) / step);
                if (c >= 0 && c < COLS && r >= 0 && r < ROWS && !cellFuture[c][r]) {
                    float cellLocalX = (x - gridStartX) - c * step;
                    float cellLocalY = (y - gridStartY) - r * step;
                    if (cellLocalX <= cellSize + cellSpacing * 0.5f && cellLocalY <= cellSize + cellSpacing * 0.5f) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        dayToggleListener.onDayToggled(cellDates[c][r]);
                        return true;
                    }
                }
            }
        } else if (event.getAction() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        return super.onTouchEvent(event);
    }
}

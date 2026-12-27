package com.kimrosil.cadencehabitledger;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class HeatmapGridView extends View {

    private boolean[] history = new boolean[30];
    private Paint activePaint;
    private Paint inactivePaint;
    private Paint borderPaint;
    private RectF cellRect;

    public HeatmapGridView(Context context) {
        super(context);
        init();
    }

    public HeatmapGridView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HeatmapGridView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        activePaint.setColor(0xFF2E7D32); // Deep Forest Emerald

        inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        inactivePaint.setColor(0x22888888); // Translucent slate

        borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2f);
        borderPaint.setColor(0x33000000);

        cellRect = new RectF();
    }

    public void setColors(int activeColor, int inactiveColor) {
        activePaint.setColor(activeColor);
        inactivePaint.setColor(inactiveColor);
        invalidate();
    }

    public void setHistory(boolean[] dayHistory) {
        if (dayHistory != null && dayHistory.length == 30) {
            System.arraycopy(dayHistory, 0, this.history, 0, 30);
        } else {
            this.history = new boolean[30];
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int totalDays = 30;
        int columns = 10;
        int rows = 3;

        int width = getWidth();
        int height = getHeight();

        if (width <= 0 || height <= 0) return;

        float gap = 12f;
        float cellWidth = (width - (gap * (columns - 1))) / columns;
        float cellHeight = (height - (gap * (rows - 1))) / rows;
        float cornerRadius = 8f;

        for (int i = 0; i < totalDays; i++) {
            int col = i % columns;
            int row = i / columns;

            float left = col * (cellWidth + gap);
            float top = row * (cellHeight + gap);
            float right = left + cellWidth;
            float bottom = top + cellHeight;

            cellRect.set(left, top, right, bottom);
            Paint paint = history[i] ? activePaint : inactivePaint;
            canvas.drawRoundRect(cellRect, cornerRadius, cornerRadius, paint);
            canvas.drawRoundRect(cellRect, cornerRadius, cornerRadius, borderPaint);
        }
    }
}
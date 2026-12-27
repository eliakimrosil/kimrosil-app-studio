package com.kimrosil.beltdeflect;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

public class BeltDeflectionDiagramView extends View {

    private double spanMm = 450.0;
    private double smallDiaMm = 90.0;
    private double largeDiaMm = 180.0;
    private double deflectionMm = 7.03;

    private Paint sheavePaint;
    private Paint sheaveFillPaint;
    private Paint beltPaint;
    private Paint deflectionArrowPaint;
    private Paint textPaint;
    private Path deflectionPath = new Path();

    public BeltDeflectionDiagramView(Context context) {
        super(context);
        init();
    }

    public BeltDeflectionDiagramView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BeltDeflectionDiagramView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        sheavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheavePaint.setStyle(Paint.Style.STROKE);
        sheavePaint.setStrokeWidth(dpToPx(2));
        sheavePaint.setColor(Color.parseColor("#0284C7"));

        sheaveFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheaveFillPaint.setStyle(Paint.Style.FILL);
        sheaveFillPaint.setColor(Color.parseColor("#1E293B"));

        beltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        beltPaint.setStyle(Paint.Style.STROKE);
        beltPaint.setStrokeWidth(dpToPx(3));
        beltPaint.setColor(Color.parseColor("#94A3B8"));

        deflectionArrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        deflectionArrowPaint.setStyle(Paint.Style.STROKE);
        deflectionArrowPaint.setStrokeWidth(dpToPx(2.5f));
        deflectionArrowPaint.setColor(Color.parseColor("#F59E0B"));
        deflectionArrowPaint.setPathEffect(new DashPathEffect(new float[]{dpToPx(4), dpToPx(3)}, 0));

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.parseColor("#F8FAFC"));
        textPaint.setTextSize(spToPx(11));
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void updateDriveGeometry(double span, double smallDia, double largeDia, double deflection) {
        this.spanMm = span;
        this.smallDiaMm = smallDia;
        this.largeDiaMm = largeDia;
        this.deflectionMm = deflection;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padding = dpToPx(24);
        float availableW = w - padding * 2;
        float cy = h * 0.52f;

        // Pulley radii proportional to view bounds
        float maxPulleyVisualR = dpToPx(38);
        float r1 = (float) (smallDiaMm / largeDiaMm) * maxPulleyVisualR;
        if (r1 < dpToPx(14)) r1 = dpToPx(14);
        float r2 = maxPulleyVisualR;

        float c1x = padding + r1 + dpToPx(10);
        float c2x = w - padding - r2 - dpToPx(10);

        // Draw Small Sheave (left)
        canvas.drawCircle(c1x, cy, r1, sheaveFillPaint);
        canvas.drawCircle(c1x, cy, r1, sheavePaint);
        canvas.drawCircle(c1x, cy, dpToPx(4), sheavePaint);

        // Draw Large Sheave (right)
        canvas.drawCircle(c2x, cy, r2, sheaveFillPaint);
        canvas.drawCircle(c2x, cy, r2, sheavePaint);
        canvas.drawCircle(c2x, cy, dpToPx(5), sheavePaint);

        // Tangent Belt Lines (Top & Bottom)
        float topY1 = cy - r1;
        float topY2 = cy - r2;
        float botY1 = cy + r1;
        float botY2 = cy + r2;

        // Bottom straight belt
        canvas.drawLine(c1x, botY1, c2x, botY2, beltPaint);

        // Top belt with Mid-Span Deflection
        float midX = (c1x + c2x) / 2.0f;
        float baseTopY = (topY1 + topY2) / 2.0f;
        float visualDeflectionPx = dpToPx(16); // scaled indicator

        deflectionPath.reset();
        deflectionPath.moveTo(c1x, topY1);
        deflectionPath.lineTo(midX, baseTopY + visualDeflectionPx);
        deflectionPath.lineTo(c2x, topY2);
        canvas.drawPath(deflectionPath, beltPaint);

        // Deflection Force Vector Arrow at mid-span
        Paint solidArrow = new Paint(Paint.ANTI_ALIAS_FLAG);
        solidArrow.setColor(Color.parseColor("#F59E0B"));
        solidArrow.setStrokeWidth(dpToPx(2));
        solidArrow.setStyle(Paint.Style.STROKE);

        canvas.drawLine(midX, baseTopY - dpToPx(18), midX, baseTopY + visualDeflectionPx, solidArrow);
        // Arrow head
        Path arrowHead = new Path();
        arrowHead.moveTo(midX - dpToPx(4), baseTopY + visualDeflectionPx - dpToPx(6));
        arrowHead.lineTo(midX, baseTopY + visualDeflectionPx);
        arrowHead.lineTo(midX + dpToPx(4), baseTopY + visualDeflectionPx - dpToPx(6));
        canvas.drawPath(arrowHead, solidArrow);

        // Labels
        canvas.drawText(String.format("Span: %.0f mm", spanMm), midX, cy + dpToPx(24), textPaint);
        canvas.drawText(String.format("Force (Span/64): %.2f mm", deflectionMm), midX, baseTopY - dpToPx(22), textPaint);
        canvas.drawText(String.format("Ø%.0f", smallDiaMm), c1x, cy - r1 - dpToPx(6), textPaint);
        canvas.drawText(String.format("Ø%.0f", largeDiaMm), c2x, cy - r2 - dpToPx(6), textPaint);
    }

    private float dpToPx(float dp) {
        return dp * getResources().getDisplayMetrics().density;
    }

    private float spToPx(float sp) {
        return sp * getResources().getDisplayMetrics().scaledDensity;
    }
}
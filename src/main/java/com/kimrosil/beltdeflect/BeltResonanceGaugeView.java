package com.kimrosil.beltdeflect;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class BeltResonanceGaugeView extends View {

    public interface OnTargetFrequencyChangedListener {
        void onTargetChanged(float newHz);
    }

    private static final float MIN_HZ = 10.0f;
    private static final float MAX_HZ = 400.0f;

    private float currentHz = 0.0f;
    private float targetHz = 52.0f;
    private float[] spectrumBars = new float[12];

    private Paint trackPaint;
    private Paint targetZonePaint;
    private Paint targetNeedlePaint;
    private Paint liveNeedlePaint;
    private Paint textPaint;
    private Paint subTextPaint;
    private Paint spectrumPaint;
    private Paint lockGlowPaint;

    private RectF arcBounds = new RectF();
    private OnTargetFrequencyChangedListener listener;

    public BeltResonanceGaugeView(Context context) {
        super(context);
        init();
    }

    public BeltResonanceGaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BeltResonanceGaugeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(dpToPx(12));
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(Color.parseColor("#1E293B"));

        targetZonePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        targetZonePaint.setStyle(Paint.Style.STROKE);
        targetZonePaint.setStrokeWidth(dpToPx(14));
        targetZonePaint.setStrokeCap(Paint.Cap.ROUND);
        targetZonePaint.setColor(Color.parseColor("#0284C7"));

        targetNeedlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        targetNeedlePaint.setStyle(Paint.Style.STROKE);
        targetNeedlePaint.setStrokeWidth(dpToPx(3));
        targetNeedlePaint.setColor(Color.parseColor("#38BDF8"));

        liveNeedlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        liveNeedlePaint.setStyle(Paint.Style.STROKE);
        liveNeedlePaint.setStrokeWidth(dpToPx(4));
        liveNeedlePaint.setStrokeCap(Paint.Cap.ROUND);
        liveNeedlePaint.setColor(Color.parseColor("#F59E0B"));

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.parseColor("#F8FAFC"));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(spToPx(18));
        textPaint.setFakeBoldText(true);

        subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subTextPaint.setColor(Color.parseColor("#94A3B8"));
        subTextPaint.setTextAlign(Paint.Align.CENTER);
        subTextPaint.setTextSize(spToPx(11));

        spectrumPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        spectrumPaint.setColor(Color.parseColor("#0284C7"));
        spectrumPaint.setStyle(Paint.Style.FILL);

        lockGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lockGlowPaint.setStyle(Paint.Style.STROKE);
        lockGlowPaint.setStrokeWidth(dpToPx(6));
        lockGlowPaint.setColor(Color.parseColor("#10B981"));
    }

    public void setOnTargetFrequencyChangedListener(OnTargetFrequencyChangedListener listener) {
        this.listener = listener;
    }

    public void setCurrentFrequency(float hz) {
        this.currentHz = hz;
        invalidate();
    }

    public void setTargetFrequency(float hz) {
        this.targetHz = hz;
        invalidate();
    }

    public void setSpectrumLevels(float[] levels) {
        if (levels != null) {
            this.spectrumBars = levels;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padding = dpToPx(20);
        float radius = Math.min(w, h * 1.5f) / 2.0f - padding;
        float cx = w / 2.0f;
        float cy = h * 0.72f;

        arcBounds.set(cx - radius, cy - radius, cx + radius, cy + radius);

        // Dial starts at 150° and sweeps 240°
        float startAngle = 150.0f;
        float sweepAngle = 240.0f;

        // Draw track
        canvas.drawArc(arcBounds, startAngle, sweepAngle, false, trackPaint);

        // Draw Target Zone (±5 Hz arc segment)
        float targetFrac = (targetHz - MIN_HZ) / (MAX_HZ - MIN_HZ);
        targetFrac = Math.max(0.0f, Math.min(1.0f, targetFrac));
        float targetAngle = startAngle + targetFrac * sweepAngle;

        float zoneSweep = (10.0f / (MAX_HZ - MIN_HZ)) * sweepAngle;
        canvas.drawArc(arcBounds, targetAngle - zoneSweep / 2.0f, zoneSweep, false, targetZonePaint);

        // Check Target Lock (±1.5 Hz)
        boolean isLocked = (currentHz >= MIN_HZ && Math.abs(currentHz - targetHz) <= 1.5f);
        if (isLocked) {
            canvas.drawArc(arcBounds, targetAngle - zoneSweep, zoneSweep * 2.0f, false, lockGlowPaint);
        }

        // Draw Target Marker Line
        float trRad = (float) Math.toRadians(targetAngle);
        float tx1 = cx + (radius - dpToPx(14)) * (float) Math.cos(trRad);
        float ty1 = cy + (radius - dpToPx(14)) * (float) Math.sin(trRad);
        float tx2 = cx + (radius + dpToPx(14)) * (float) Math.cos(trRad);
        float ty2 = cy + (radius + dpToPx(14)) * (float) Math.sin(trRad);
        canvas.drawLine(tx1, ty1, tx2, ty2, targetNeedlePaint);

        // Draw Live Needle if currentHz > 5 Hz
        if (currentHz >= 5.0f) {
            float liveFrac = (currentHz - MIN_HZ) / (MAX_HZ - MIN_HZ);
            liveFrac = Math.max(0.0f, Math.min(1.0f, liveFrac));
            float liveAngle = startAngle + liveFrac * sweepAngle;
            float lRad = (float) Math.toRadians(liveAngle);

            float nx = cx + (radius - dpToPx(8)) * (float) Math.cos(lRad);
            float ny = cy + (radius - dpToPx(8)) * (float) Math.sin(lRad);
            canvas.drawLine(cx, cy, nx, ny, liveNeedlePaint);
        }

        // Draw Center Pivot
        Paint pivotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pivotPaint.setColor(Color.parseColor("#38BDF8"));
        canvas.drawCircle(cx, cy, dpToPx(6), pivotPaint);

        // Draw Mini Spectrum Bars at Bottom
        if (spectrumBars != null && spectrumBars.length > 0) {
            int numBars = spectrumBars.length;
            float barWidth = dpToPx(4);
            float gap = dpToPx(3);
            float totalSpectrumWidth = numBars * barWidth + (numBars - 1) * gap;
            float sx = cx - totalSpectrumWidth / 2.0f;
            float maxBarH = dpToPx(24);

            for (int i = 0; i < numBars; i++) {
                float bh = Math.min(maxBarH, spectrumBars[i] * maxBarH);
                float bx = sx + i * (barWidth + gap);
                float by = cy + dpToPx(16);
                canvas.drawRect(bx, by + (maxBarH - bh), bx + barWidth, by + maxBarH, spectrumPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_MOVE || event.getAction() == MotionEvent.ACTION_DOWN) {
            float x = event.getX();
            float y = event.getY();
            float cx = getWidth() / 2.0f;
            float cy = getHeight() * 0.72f;

            double angleRad = Math.atan2(y - cy, x - cx);
            double angleDeg = Math.toDegrees(angleRad);
            if (angleDeg < 0) angleDeg += 360;

            // Map angle back to [150, 390]
            float dialAngle = (float) angleDeg;
            if (dialAngle < 120) dialAngle += 360; // wrap right side

            if (dialAngle >= 150 && dialAngle <= 390) {
                float frac = (dialAngle - 150.0f) / 240.0f;
                targetHz = MIN_HZ + frac * (MAX_HZ - MIN_HZ);
                if (targetHz < MIN_HZ) targetHz = MIN_HZ;
                if (targetHz > MAX_HZ) targetHz = MAX_HZ;
                if (listener != null) {
                    listener.onTargetChanged(targetHz);
                }
                invalidate();
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    private float dpToPx(float dp) {
        return dp * getResources().getDisplayMetrics().density;
    }

    private float spToPx(float sp) {
        return sp * getResources().getDisplayMetrics().scaledDensity;
    }
}
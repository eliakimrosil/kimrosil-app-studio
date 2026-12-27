package com.kimrosil.cadencehabitledger;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class CircularProgressRingView extends View {

    private Paint backgroundPaint;
    private Paint progressPaint;
    private RectF arcBounds;
    private float progressFraction = 0f; // 0.0 to 1.0
    private float animatedFraction = 0f;
    private ValueAnimator animator;

    public CircularProgressRingView(Context context) {
        super(context);
        init();
    }

    public CircularProgressRingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public CircularProgressRingView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setStyle(Paint.Style.STROKE);
        backgroundPaint.setStrokeWidth(22f);
        backgroundPaint.setColor(0x228B5E3C); // Warm editorial translucent track

        progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(22f);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(0xFF8B5E3C); // Editorial Amber / Sienna

        arcBounds = new RectF();
    }

    public void setRingColors(int trackColor, int progressColor) {
        backgroundPaint.setColor(trackColor);
        progressPaint.setColor(progressColor);
        invalidate();
    }

    public void setProgress(float fraction, boolean animate) {
        float target = Math.max(0f, Math.min(1f, fraction));
        this.progressFraction = target;
        if (animator != null && animator.isRunning()) {
            animator.cancel();
        }
        if (animate) {
            animator = ValueAnimator.ofFloat(animatedFraction, target);
            animator.setDuration(700);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(animation -> {
                animatedFraction = (float) animation.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            animatedFraction = target;
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float strokePadding = 24f;
        arcBounds.set(strokePadding, strokePadding, w - strokePadding, h - strokePadding);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Draw Track
        canvas.drawOval(arcBounds, backgroundPaint);
        // Draw Arc (-90 degrees is top center)
        float sweepAngle = animatedFraction * 360f;
        if (sweepAngle > 0f) {
            canvas.drawArc(arcBounds, -90f, sweepAngle, false, progressPaint);
        }
    }
}
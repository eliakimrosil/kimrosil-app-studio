package com.kimrosil.krhabit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Refined circular momentum progress gauge echoing the KR Habits icon geometry.
 */
public class RingProgressView extends View {

    private Paint trackPaint;
    private Paint progressPaint;
    private final RectF arcBounds = new RectF();
    private float currentProgress = 0f;
    private float strokeWidthPx;
    private ValueAnimator animator;

    public RingProgressView(Context context) {
        super(context);
        init();
    }

    public RingProgressView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public RingProgressView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        strokeWidthPx = 5.0f * density;

        trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidthPx);
        trackPaint.setColor(getContext().getColor(R.color.progress_track));

        progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(strokeWidthPx);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(AccentPalette.resolveAttrColor(getContext(), R.attr.colorAccentFill, R.color.primary_accent));
    }

    public void setAccentColor(int color) {
        progressPaint.setColor(color);
        invalidate();
    }

    public void setProgress(float targetProgress, boolean animate) {
        final float clamped = Math.max(0f, Math.min(100f, targetProgress));
        if (!animate) {
            if (animator != null && animator.isRunning()) animator.cancel();
            this.currentProgress = clamped;
            invalidate();
            return;
        }

        if (animator != null && animator.isRunning()) animator.cancel();
        animator = ValueAnimator.ofFloat(this.currentProgress, clamped);
        animator.setDuration(420);
        animator.setInterpolator(new DecelerateInterpolator(2.0f));
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                currentProgress = (float) animation.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    public void setProgress(float targetProgress) {
        setProgress(targetProgress, true);
    }

    public float getProgress() {
        return this.currentProgress;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float inset = (strokeWidthPx / 2f) + (1.5f * getResources().getDisplayMetrics().density);
        arcBounds.set(inset, inset, w - inset, h - inset);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawOval(arcBounds, trackPaint);

        if (currentProgress > 0f) {
            float sweepAngle = (currentProgress / 100f) * 360f;
            canvas.drawArc(arcBounds, -90f, sweepAngle, false, progressPaint);
        }
    }
}

package com.kimrosil.sproutknightrpg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * High-Performance 60FPS Virtual Analog MOBA Movement Joystick.
 * Procedurally draws a translucent obsidian forest base ring with glowing
 * directional indicators and an interactive spring-back thumb knob.
 */
public class MobaJoystickView extends View {

    public interface JoystickListener {
        void onJoystickMoved(float xPercent, float yPercent);
        void onJoystickReleased();
    }

    private JoystickListener listener;

    private Paint basePaint;
    private Paint strokePaint;
    private Paint knobPaint;
    private Paint textPaint;

    private float centerX = 0f;
    private float centerY = 0f;
    private float baseRadius = 0f;
    private float knobRadius = 0f;
    private float maxDistance = 0f;

    // Current knob offset from center
    private float knobX = 0f;
    private float knobY = 0f;
    private boolean joystickActive = false;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;

    public MobaJoystickView(Context context) {
        super(context);
        init();
    }

    public MobaJoystickView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public MobaJoystickView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        basePaint.setStyle(Paint.Style.FILL);

        strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);

        knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        knobPaint.setStyle(Paint.Style.FILL);

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(24f);
        textPaint.setFakeBoldText(true);
    }

    public void setJoystickListener(JoystickListener l) {
        this.listener = l;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        centerX = w * 0.5f;
        centerY = h * 0.5f;
        float minDim = Math.min(w, h);
        baseRadius = minDim * 0.44f;
        knobRadius = baseRadius * 0.42f;
        maxDistance = baseRadius * 0.72f;
        knobX = centerX;
        knobY = centerY;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                activePointerId = event.getPointerId(0);
                joystickActive = true;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                updateKnobPosition(event.getX(), event.getY());
                return true;
            }

            case MotionEvent.ACTION_POINTER_DOWN: {
                if (!joystickActive) {
                    int actionIndex = event.getActionIndex();
                    activePointerId = event.getPointerId(actionIndex);
                    joystickActive = true;
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    updateKnobPosition(event.getX(actionIndex), event.getY(actionIndex));
                    return true;
                }
                break;
            }

            case MotionEvent.ACTION_MOVE: {
                if (joystickActive && activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    int pointerIndex = event.findPointerIndex(activePointerId);
                    if (pointerIndex >= 0 && pointerIndex < event.getPointerCount()) {
                        updateKnobPosition(event.getX(pointerIndex), event.getY(pointerIndex));
                        return true;
                    }
                }
                break;
            }

            case MotionEvent.ACTION_POINTER_UP: {
                int actionIndex = event.getActionIndex();
                if (event.getPointerId(actionIndex) == activePointerId) {
                    resetJoystick();
                    return true;
                }
                break;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                resetJoystick();
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    private void resetJoystick() {
        joystickActive = false;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        knobX = centerX;
        knobY = centerY;
        if (listener != null) {
            listener.onJoystickReleased();
        }
        invalidate();
    }

    private void updateKnobPosition(float touchX, float touchY) {
        float dx = touchX - centerX;
        float dy = touchY - centerY;
        float dist = (float) Math.hypot(dx, dy);

        if (dist > maxDistance) {
            float ratio = maxDistance / dist;
            dx *= ratio;
            dy *= ratio;
        }

        knobX = centerX + dx;
        knobY = centerY + dy;

        float xPercent = Math.max(-1f, Math.min(1f, dx / maxDistance));
        float yPercent = Math.max(-1f, Math.min(1f, dy / maxDistance));

        if (listener != null) {
            listener.onJoystickMoved(xPercent, yPercent);
        }

        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (baseRadius <= 0f) return;

        // 1. Outer Joystick Base Ring
        basePaint.setColor(Color.parseColor("#12231A"));
        basePaint.setAlpha(joystickActive ? 230 : 180);
        canvas.drawCircle(centerX, centerY, baseRadius, basePaint);

        // Neon emerald hairline border
        strokePaint.setColor(joystickActive ? Color.parseColor("#4ADE80") : Color.parseColor("#1B6D36"));
        strokePaint.setStrokeWidth(3f);
        canvas.drawCircle(centerX, centerY, baseRadius, strokePaint);

        // Inner target guidance ring
        strokePaint.setColor(Color.parseColor("#34D399"));
        strokePaint.setAlpha(60);
        strokePaint.setStrokeWidth(1.5f);
        canvas.drawCircle(centerX, centerY, baseRadius * 0.55f, strokePaint);
        strokePaint.setAlpha(255);

        // Directional Pips (Left & Right indicator arrows)
        float dx = knobX - centerX;
        boolean pullingLeft = dx < -12f;
        boolean pullingRight = dx > 12f;

        textPaint.setColor(pullingLeft ? Color.parseColor("#86EFAC") : Color.parseColor("#4B7C59"));
        textPaint.setTextSize(baseRadius * 0.32f);
        canvas.drawText("◀", centerX - (baseRadius * 0.68f), centerY + (baseRadius * 0.10f), textPaint);

        textPaint.setColor(pullingRight ? Color.parseColor("#86EFAC") : Color.parseColor("#4B7C59"));
        canvas.drawText("▶", centerX + (baseRadius * 0.68f), centerY + (baseRadius * 0.10f), textPaint);

        // 2. Connecting drag tether (laser line from center to knob)
        if (joystickActive && Math.hypot(knobX - centerX, knobY - centerY) > 8f) {
            strokePaint.setColor(Color.parseColor("#34D399"));
            strokePaint.setStrokeWidth(4f);
            strokePaint.setAlpha(120);
            canvas.drawLine(centerX, centerY, knobX, knobY, strokePaint);
            strokePaint.setAlpha(255);
        }

        // 3. Floating Interactive Thumb Knob
        knobPaint.setColor(Color.parseColor("#15803D"));
        canvas.drawCircle(knobX, knobY, knobRadius, knobPaint);

        // Knob metallic rim
        strokePaint.setColor(joystickActive ? Color.parseColor("#86EFAC") : Color.parseColor("#22C55E"));
        strokePaint.setStrokeWidth(joystickActive ? 4.5f : 3f);
        canvas.drawCircle(knobX, knobY, knobRadius, strokePaint);

        // Knob tactile center gem
        knobPaint.setColor(joystickActive ? Color.parseColor("#DCFCE7") : Color.parseColor("#4ADE80"));
        canvas.drawCircle(knobX, knobY, knobRadius * 0.40f, knobPaint);
    }
}

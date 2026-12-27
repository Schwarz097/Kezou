package com.example.kezou.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.example.kezou.model.AcquiredTrigram;
import com.example.kezou.model.CongenitalTrigram;
import com.example.kezou.model.YinYang;

public class CompassView extends View {

    private static final String[] UPPER_NAMES = {
            "乾", "兑", "离", "震", "巽", "坎", "艮", "坤"
    };

    private static final String[] LOWER_NAMES = {
            "离", "坤", "兑", "乾", "坎", "艮", "震", "巽"
    };

    private static final String[] DIRECTIONS = {
            "南", "西南", "西", "西北", "北", "东北", "东", "东南"
    };

    private static final String[] ENGLISH_DIRECTIONS = {
            "S", "SW", "W", "NW", "N", "NE", "E", "SE"
    };

    private static final AcquiredTrigram[] LOWER_TRIGRAMS = {
            AcquiredTrigram.LI,
            AcquiredTrigram.KUN,
            AcquiredTrigram.DUI,
            AcquiredTrigram.QIAN,
            AcquiredTrigram.KAN,
            AcquiredTrigram.GEN,
            AcquiredTrigram.ZHEN,
            AcquiredTrigram.XUN
    };

    private static final float DRAG_DAMPING = 36f;
    private static final float RING_DAMPING = 92f;
    private static final float NEEDLE_DAMPING = 135f;
    private static final float EPSILON = 0.12f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float upperRotation = 0;
    private float lowerRotation = 0;
    private float heading = 0;

    private float displayedUpper = 0;
    private float displayedLower = 0;
    private float displayedHeading = 0;

    private long lastFrameTime = 0;

    private boolean lowerLocked = false;
    private boolean english;

    private int activeRing = 0;
    private float lastAngle;
    private int pointerId = -1;

    public CompassView(Context context) {
        super(context);
    }

    public CompassView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    private float normalize(float angle) {
        return ((angle % 360) + 360) % 360;
    }

    private float shortestDelta(float from, float to) {
        return normalize(to - from + 180) - 180;
    }

    private float getScale() {
        return Math.min(getWidth(), getHeight()) / 360f;
    }

    private float approach(float current, float target, float dt, float damping) {
        float difference = target - current;

        if (Math.abs(difference) <= EPSILON) {
            return target;
        }

        float factor = (float) (1 - Math.exp(-dt / damping));

        float next = current + difference * factor;

        if (Math.abs(target - next) <= EPSILON) {
            return target;
        }

        return next;
    }

    private boolean advanceAnimation() {

        long now = SystemClock.uptimeMillis();

        float dt = lastFrameTime == 0
                ? 16f
                : Math.max(1f, Math.min(50f, now - lastFrameTime));

        lastFrameTime = now;

        displayedUpper = approach(
                displayedUpper, upperRotation, dt,
                activeRing == 1 ? DRAG_DAMPING : RING_DAMPING);

        displayedLower = approach(
                displayedLower, lowerRotation, dt,
                activeRing == 2 ? DRAG_DAMPING : RING_DAMPING);

        displayedHeading = approach(
                displayedHeading, heading, dt, NEEDLE_DAMPING);

        boolean moving = displayedUpper != upperRotation
                || displayedLower != lowerRotation
                || displayedHeading != heading;

        if (!moving) {
            lastFrameTime = 0;
        }

        return moving;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        boolean moving = advanceAnimation();

        canvas.save();

        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(getScale(), getScale());

        drawRing(canvas, 160, 116, displayedUpper,
                UPPER_NAMES, null, "#512A23", "#E3D0B1", "#B59A58");

        drawRing(canvas, 116, 70, displayedLower,
                LOWER_NAMES, english ? ENGLISH_DIRECTIONS : DIRECTIONS,
                "#BDA282", "#38251E", "#856649");

        drawCenter(canvas);
        drawMarker(canvas);

        canvas.restore();

        if (moving) {
            postInvalidateOnAnimation();
        }
    }

    private void drawRing(
            Canvas canvas,
            float outerRadius,
            float innerRadius,
            float rotation,
            String[] names,
            String[] directions,
            String background,
            String foreground,
            String border) {

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor(background));

        canvas.drawCircle(0, 0, outerRadius, paint);

        float textRadius = (outerRadius + innerRadius) / 2;

        for (int i = 0; i < 8; i++) {

            canvas.save();
            canvas.rotate(i * 45 + normalize(rotation));

            canvas.save();
            canvas.rotate(22.5f);

            paint.setColor(Color.parseColor(border));
            paint.setStrokeWidth(0.8f);

            canvas.drawLine(
                    0, -innerRadius,
                    0, -outerRadius,
                    paint
            );

            canvas.restore();

            paint.setColor(Color.parseColor(foreground));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(18);

            if (directions == null) {

                canvas.drawText(names[i], 0, -textRadius + 1, paint);

                drawTrigram(
                        canvas,
                        CongenitalTrigram.fromOrder(i + 1),
                        -textRadius + 6
                );

            } else {

                canvas.drawText(names[i], 0, -textRadius - 4, paint);

                drawTrigram(
                        canvas,
                        LOWER_TRIGRAMS[i].toCongenital(),
                        -textRadius + 1
                );

                paint.setTextSize(9);

                canvas.drawText(
                        directions[i],
                        0,
                        -textRadius + 19,
                        paint
                );
            }

            canvas.restore();
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.parseColor(border));
        paint.setStrokeWidth(1.2f);

        canvas.drawCircle(0, 0, outerRadius - 0.6f, paint);

        if (directions == null) {
            paint.setStrokeWidth(0.5f);
            canvas.drawCircle(0, 0, outerRadius - 3, paint);
        }

        paint.setStyle(Paint.Style.FILL);
    }

    private void drawTrigram(
            Canvas canvas,
            CongenitalTrigram trigram,
            float y) {

        paint.setStrokeWidth(2);

        for (int i = 0; i < 3; i++) {

            float lineY = y + (2 - i) * 4;

            if (trigram.getLine(i) == YinYang.YANG) {
                canvas.drawLine(-10, lineY, 10, lineY, paint);
            } else {
                canvas.drawLine(-10, lineY, -2, lineY, paint);
                canvas.drawLine(2, lineY, 10, lineY, paint);
            }
        }
    }

    private void drawCenter(Canvas canvas) {

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#211E1A"));
        canvas.drawCircle(0, 0, 70, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.parseColor("#B59A58"));
        paint.setStrokeWidth(1.5f);
        canvas.drawCircle(0, 0, 69, paint);

        paint.setColor(Color.parseColor("#806A3D"));
        paint.setStrokeWidth(0.6f);
        canvas.drawCircle(0, 0, 56.5f, paint);
        paint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < 48; i++) {
            canvas.save();
            canvas.rotate(i * 7.5f);

            boolean major = i % 6 == 0;
            paint.setColor(Color.parseColor(major ? "#C9AB65" : "#8C774C"));
            paint.setStrokeWidth(major ? 1.4f : 0.8f);
            canvas.drawLine(0, -66, 0, major ? -58.5f : -62, paint);

            canvas.restore();
        }

        canvas.save();
        canvas.rotate(-normalize(displayedHeading));

        Path north = new Path();
        north.moveTo(0, -52);
        north.lineTo(-9, 0);
        north.lineTo(9, 0);
        north.close();

        paint.setColor(Color.parseColor("#D9BB70"));
        canvas.drawPath(north, paint);

        Path south = new Path();
        south.moveTo(0, 52);
        south.lineTo(-9, 0);
        south.lineTo(9, 0);
        south.close();

        paint.setColor(Color.parseColor("#78603B"));
        canvas.drawPath(south, paint);

        canvas.restore();

        paint.setColor(Color.parseColor("#C9AB65"));
        canvas.drawCircle(0, 0, 5.5f, paint);
        paint.setColor(Color.parseColor("#211E1A"));
        canvas.drawCircle(0, 0, 2.7f, paint);
    }

    private void drawMarker(Canvas canvas) {

        Path marker = new Path();

        marker.moveTo(-7, -173);
        marker.lineTo(7, -173);
        marker.lineTo(0, -159);
        marker.close();

        paint.setColor(Color.parseColor("#512A23"));
        canvas.drawPath(marker, paint);
    }

    private float touchAngle(float x, float y) {
        return (float) Math.toDegrees(Math.atan2(x, -y));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {

        float scale = getScale();

        if (scale <= 0) {
            return false;
        }

        switch (event.getActionMasked()) {

            case MotionEvent.ACTION_DOWN: {
                float x = (event.getX() - getWidth() / 2f) / scale;
                float y = (event.getY() - getHeight() / 2f) / scale;

                float radius = (float) Math.hypot(x, y);

                if (radius >= 116 && radius <= 160) {
                    activeRing = 1;
                    upperRotation = displayedUpper;
                } else if (radius >= 70 && radius < 116 && !lowerLocked) {
                    activeRing = 2;
                    lowerRotation = displayedLower;
                } else {
                    return false;
                }

                pointerId = event.getPointerId(0);
                lastAngle = touchAngle(x, y);

                getParent().requestDisallowInterceptTouchEvent(true);

                postInvalidateOnAnimation();

                return true;
            }

            case MotionEvent.ACTION_MOVE: {
                int index = event.findPointerIndex(pointerId);

                if (index < 0 || activeRing == 0) {
                    return true;
                }

                float x = (event.getX(index) - getWidth() / 2f) / scale;
                float y = (event.getY(index) - getHeight() / 2f) / scale;

                float angle = touchAngle(x, y);

                if (Math.hypot(x, y) < 20) {
                    lastAngle = angle;
                    return true;
                }

                float delta = shortestDelta(lastAngle, angle);

                if (activeRing == 1) {
                    upperRotation += delta;
                } else if (activeRing == 2 && !lowerLocked) {
                    lowerRotation += delta;
                }

                lastAngle = angle;

                postInvalidateOnAnimation();

                return true;
            }

            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == pointerId) {
                    finishDrag();
                }

                return true;

            case MotionEvent.ACTION_POINTER_DOWN:
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:

                finishDrag();

                if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    performClick();
                }

                return true;

            default:
                return super.onTouchEvent(event);
        }
    }

    private void finishDrag() {

        if (activeRing == 1) {
            upperRotation = Math.round(upperRotation / 45f) * 45f;
        } else if (activeRing == 2 && !lowerLocked) {
            lowerRotation = Math.round(lowerRotation / 45f) * 45f;
        }

        activeRing = 0;
        pointerId = -1;

        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }

        postInvalidateOnAnimation();
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    public CongenitalTrigram getUpperTrigram() {
        int index = Math.floorMod(Math.round(-upperRotation / 45f), 8);
        return CongenitalTrigram.fromOrder(index + 1);
    }

    public AcquiredTrigram getLowerTrigram() {
        int index = Math.floorMod(Math.round(-lowerRotation / 45f), 8);
        return LOWER_TRIGRAMS[index];
    }

    public void setLowerTrigram(AcquiredTrigram trigram) {

        for (int i = 0; i < LOWER_TRIGRAMS.length; i++) {

            if (LOWER_TRIGRAMS[i] == trigram) {

                lowerRotation = displayedLower
                        + shortestDelta(displayedLower, -i * 45f);

                lowerRotation = Math.round(lowerRotation / 45f) * 45f;

                postInvalidateOnAnimation();

                return;
            }
        }
    }

    public void setLowerLocked(boolean locked) {
        if (locked && activeRing == 2) {
            finishDrag();
        }

        lowerLocked = locked;
        postInvalidateOnAnimation();
    }

    public void setEnglish(boolean english) {
        this.english = english;
        invalidate();
    }

    public void setHeading(double azimuth) {

        if (Double.isFinite(azimuth)) {
            heading = displayedHeading
                    + shortestDelta(displayedHeading, (float) azimuth);

            postInvalidateOnAnimation();
        }
    }
}

package com.example.kezou.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import com.example.kezou.R;

import java.util.ArrayList;
import java.util.Random;

public class CoverView extends View {

    private static final int PAPER = Color.rgb(185, 161, 132);
    private static final int SPINE = Color.rgb(174, 148, 118);
    private static final int THREAD = Color.rgb(98, 95, 78);
    private static final int WOOD = Color.rgb(81, 42, 35);
    private static final int INK = Color.rgb(104, 76, 55);
    private static final String[] TRIGRAMS = {
            "乾", "兑", "离", "震", "巽", "坎", "艮", "坤"
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final ArrayList<Typeface> fonts = new ArrayList<>();
    private final Glyph[] glyphs = new Glyph[TRIGRAMS.length];
    private final RectF contentBounds = new RectF();
    private final RectF cornerBounds = new RectF();
    private final RectF languageBounds = new RectF();
    private final RectF candidate = new RectF();
    private final Rect textBounds = new Rect();
    private final int[] coverPosition = new int[2];
    private final int[] contentPosition = new int[2];
    private final Path lattice = new Path();
    private final float density;
    private View homeContent;
    private boolean initialized;

    public CoverView(Context context) {
        this(context, null);
    }

    public CoverView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        loadFont("fonts/serif.otf");
        loadFont("fonts/brush.ttf");
        loadFont("fonts/grass.ttf");
        loadFont("fonts/seal.ttf");
        if (fonts.isEmpty()) {
            fonts.add(Typeface.DEFAULT);
        }

        for (int i = 0; i < glyphs.length; i++) {
            glyphs[i] = new Glyph(TRIGRAMS[i]);
        }

        setClickable(false);
        setFocusable(false);
    }

    private void loadFont(String name) {
        try {
            fonts.add(Typeface.createFromAsset(getContext().getAssets(), name));
        } catch (RuntimeException ignored) {
        }
    }

    private float dp(float value) {
        return value * density;
    }

    private float range(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        initialized = false;
        for (Glyph glyph : glyphs) {
            glyph.placed = false;
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            invalidate();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float width = getWidth();
        float height = getHeight();
        canvas.drawColor(PAPER);

        updateContentBounds();
        float cornerSize = Math.min(dp(100), Math.min(width * 0.27f, height * 0.19f));
        cornerBounds.set(width - cornerSize - dp(6), 0, width, cornerSize + dp(6));
        languageBounds.set(width - dp(96), height - dp(66), width, height);

        long now = SystemClock.uptimeMillis();

        for (Glyph glyph : glyphs) {
            if (!initialized || now - glyph.start >= glyph.duration) {
                placeGlyph(glyph, now, !initialized);
            }

            if (!glyph.placed || RectF.intersects(glyph.bounds, contentBounds)
                    || RectF.intersects(glyph.bounds, cornerBounds)
                    || RectF.intersects(glyph.bounds, languageBounds)) {
                continue;
            }

            float progress = Math.max(0f, Math.min(1f,
                    (float) (now - glyph.start) / glyph.duration));
            float fade = (float) Math.sin(Math.PI * progress);
            fade *= fade;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(INK);
            paint.setAlpha(Math.round(glyph.opacity * fade));
            paint.setTypeface(glyph.font);
            paint.setTextSize(glyph.size);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(glyph.text, glyph.x, glyph.baseline, paint);
        }

        initialized = true;
        paint.setAlpha(255);

        drawBinding(canvas, width, height);
        drawCorner(canvas, width, cornerSize);

        if (isShown() && getWindowVisibility() == VISIBLE) {
            postInvalidateDelayed(33);
        }
    }

    private void updateContentBounds() {
        if (homeContent == null) {
            homeContent = getRootView().findViewById(R.id.homeContent);
        }

        if (homeContent == null || homeContent.getHeight() == 0) {
            contentBounds.set(0, getHeight() * 0.32f, getWidth(), getHeight() * 0.68f);
            return;
        }

        getLocationInWindow(coverPosition);
        homeContent.getLocationInWindow(contentPosition);

        float left = contentPosition[0] - coverPosition[0];
        float top = contentPosition[1] - coverPosition[1];
        contentBounds.set(left - dp(8), top - dp(12),
                left + homeContent.getWidth() + dp(8),
                top + homeContent.getHeight() + dp(12));
    }

    private void placeGlyph(Glyph glyph, long now, boolean initial) {
        glyph.placed = false;
        glyph.start = now;
        glyph.duration = 5800 + random.nextInt(6200);
        glyph.opacity = 40 + random.nextInt(29);

        Typeface previous = glyph.font;
        int next = random.nextInt(fonts.size());
        if (fonts.size() > 1 && fonts.get(next) == previous) {
            next = (next + 1 + random.nextInt(fonts.size() - 1)) % fonts.size();
        }
        glyph.font = fonts.get(next);

        for (int attempt = 0; attempt < 70; attempt++) {
            float size = dp(range(34, 67));
            paint.setTypeface(glyph.font);
            paint.setTextSize(size);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.getTextBounds(glyph.text, 0, glyph.text.length(), textBounds);

            float advance = paint.measureText(glyph.text);
            float leftOffset = textBounds.left - advance / 2;
            float rightOffset = textBounds.right - advance / 2;
            float minX = dp(34) - leftOffset;
            float maxX = getWidth() - dp(12) - rightOffset;
            float minBaseline = dp(14) - textBounds.top;
            float maxBaseline = getHeight() - dp(16) - textBounds.bottom;

            if (minX >= maxX || minBaseline >= maxBaseline) {
                continue;
            }

            float x = range(minX, maxX);
            float baseline = range(minBaseline, maxBaseline);

            candidate.set(x + leftOffset - dp(5), baseline + textBounds.top - dp(5),
                    x + rightOffset + dp(5), baseline + textBounds.bottom + dp(5));

            if (RectF.intersects(candidate, contentBounds)
                    || RectF.intersects(candidate, cornerBounds)
                    || RectF.intersects(candidate, languageBounds)
                    || overlapsGlyph(glyph)) {
                continue;
            }

            glyph.x = x;
            glyph.baseline = baseline;
            glyph.size = size;
            glyph.bounds.set(candidate);
            glyph.placed = true;

            if (initial) {
                glyph.start -= random.nextInt((int) glyph.duration);
            }
            return;
        }

        glyph.duration = 900 + random.nextInt(1500);
    }

    private boolean overlapsGlyph(Glyph current) {
        for (Glyph other : glyphs) {
            if (other != current && other.placed
                    && RectF.intersects(candidate, other.bounds)) {
                return true;
            }
        }
        return false;
    }

    private void drawBinding(Canvas canvas, float width, float height) {
        float spine = Math.min(dp(24), width * 0.09f);
        float holeX = spine * 0.64f;
        float first = height * 0.14f;
        float spacing = height * 0.72f / 3f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(SPINE);
        canvas.drawRect(0, 0, spine, height, paint);

        paint.setStrokeWidth(dp(0.7f));
        paint.setColor(Color.rgb(145, 120, 91));
        canvas.drawLine(spine, 0, spine, height, paint);

        paint.setColor(THREAD);
        paint.setStrokeWidth(dp(1.65f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(holeX, first, holeX, first + spacing * 3, paint);
        canvas.drawLine(holeX, first, holeX, 0, paint);
        canvas.drawLine(holeX, first + spacing * 3, holeX, height, paint);

        for (int i = 0; i < 4; i++) {
            float y = first + spacing * i;

            paint.setColor(Color.rgb(91, 70, 49));
            canvas.drawCircle(holeX, y, dp(2.9f), paint);

            paint.setColor(THREAD);
            paint.setStrokeWidth(dp(1.65f));
            canvas.drawLine(0, y - dp(1.2f), holeX, y, paint);
            canvas.drawLine(0, y + dp(1.2f), holeX, y, paint);

            paint.setColor(Color.rgb(126, 122, 96));
            canvas.drawCircle(holeX, y, dp(1.35f), paint);
        }

        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawCorner(Canvas canvas, float width, float size) {
        if (size < dp(28)) {
            return;
        }

        canvas.save();
        canvas.translate(width, 0);
        canvas.scale(-size / 100f, size / 100f);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.MITER);
        paint.setColor(WOOD);
        paint.setAlpha(195);
        paint.setStrokeWidth(3f);

        lattice.reset();
        lattice.moveTo(100, 0);
        lattice.lineTo(100, 11);
        lattice.lineTo(11, 11);
        lattice.lineTo(11, 100);
        lattice.lineTo(0, 100);
        lattice.moveTo(11, 38);
        lattice.lineTo(38, 38);
        lattice.lineTo(38, 11);
        lattice.moveTo(38, 38);
        lattice.lineTo(62, 38);
        lattice.lineTo(62, 24);
        lattice.lineTo(76, 24);
        lattice.lineTo(76, 11);
        lattice.moveTo(38, 38);
        lattice.lineTo(38, 62);
        lattice.lineTo(24, 62);
        lattice.lineTo(24, 76);
        lattice.lineTo(11, 76);
        canvas.drawPath(lattice, paint);

        paint.setStrokeWidth(1f);
        paint.setAlpha(168);
        canvas.drawLine(5, 5, 100, 5, paint);
        canvas.drawLine(5, 5, 5, 100, paint);

        canvas.restore();
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
    }

    private static class Glyph {
        private final String text;
        private final RectF bounds = new RectF();
        private Typeface font;
        private float x;
        private float baseline;
        private float size;
        private int opacity;
        private long start;
        private long duration;
        private boolean placed;

        private Glyph(String text) {
            this.text = text;
        }
    }
}

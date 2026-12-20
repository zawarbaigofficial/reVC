package com.revc.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Painted start-screen backdrop: a purple and orange Vice City sunset, sea
 * reflections, a skyline with lit windows and two palm silhouettes. Drawn with
 * plain shapes, so it needs no image files and looks sharp on every screen.
 */
public class ViceBackdropView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path cityLeft = new Path();
    private final Path cityRight = new Path();
    private final Path leaf = new Path();

    private float w, h, horizon;
    private float sunX, sunY, sunR;
    private LinearGradient skyShader;
    private LinearGradient seaShader;
    private LinearGradient bottomFade;
    private RadialGradient sunShader;

    public ViceBackdropView(Context context) {
        super(context);
        setWillNotDraw(false);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldw, int oldh) {
        super.onSizeChanged(width, height, oldw, oldh);
        w = width;
        h = height;
        horizon = h * 0.62f;
        sunX = w * 0.72f;
        sunY = horizon * 0.78f;
        sunR = Math.min(w, h) * 0.23f;

        skyShader = new LinearGradient(0, 0, 0, horizon,
                new int[] {
                        Color.parseColor("#08031C"),
                        Color.parseColor("#1D0B45"),
                        Color.parseColor("#5E1A70"),
                        Color.parseColor("#C93A78"),
                        Color.parseColor("#FF8A5B")
                },
                new float[] { 0f, 0.28f, 0.55f, 0.82f, 1f }, Shader.TileMode.CLAMP);

        sunShader = new RadialGradient(sunX, sunY, sunR,
                new int[] {
                        Color.parseColor("#FFFFF4BC"),
                        Color.parseColor("#FFFFC46B"),
                        Color.parseColor("#FFFF5E91"),
                        Color.parseColor("#00FF5E91")
                },
                new float[] { 0f, 0.42f, 0.78f, 1f }, Shader.TileMode.CLAMP);

        seaShader = new LinearGradient(0, horizon, 0, h,
                new int[] {
                        Color.parseColor("#3A155C"),
                        Color.parseColor("#111443"),
                        Color.parseColor("#06061A")
                },
                new float[] { 0f, 0.35f, 1f }, Shader.TileMode.CLAMP);

        bottomFade = new LinearGradient(0, h * 0.55f, 0, h,
                new int[] { Color.TRANSPARENT, Color.parseColor("#CC05030F") },
                null, Shader.TileMode.CLAMP);

        buildSkyline();
        buildLeaf();
    }

    private void buildSkyline() {
        cityLeft.reset();
        cityRight.reset();

        // Simple deterministic block rows, kept to the two sides so the sun
        // stays clear in the middle.
        float ground = horizon + h * 0.012f;
        float x = 0f;
        int i = 0;
        while (x < w * 0.46f) {
            float bw = w * (0.028f + ((i * 7) % 5) * 0.008f);
            float bh = h * (0.035f + ((i * 11) % 7) * 0.014f);
            cityLeft.addRect(x, ground - bh, x + bw, ground, Path.Direction.CW);
            x += bw + w * 0.004f;
            i++;
        }

        x = w * 0.84f;
        i = 0;
        while (x < w) {
            float bw = w * (0.03f + ((i * 5) % 4) * 0.009f);
            float bh = h * (0.04f + ((i * 9) % 6) * 0.016f);
            cityRight.addRect(x, ground - bh, Math.min(w, x + bw), ground, Path.Direction.CW);
            x += bw + w * 0.004f;
            i++;
        }
    }

    private void buildLeaf() {
        leaf.reset();
        leaf.moveTo(0, 0);
        leaf.cubicTo(8, -15, 30, -22, 68, -4);
        leaf.cubicTo(42, -6, 30, 0, 24, 12);
        leaf.cubicTo(34, 8, 46, 12, 58, 22);
        leaf.cubicTo(34, 18, 16, 16, 0, 0);
        leaf.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (w <= 0 || h <= 0) return;

        // Sky
        paint.setShader(skyShader);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, w, horizon, paint);
        paint.setShader(null);

        // Stars
        for (int i = 0; i < 44; i++) {
            float sx = ((i * 73) % 97) / 97f * w;
            float sy = ((i * 37) % 41) / 41f * horizon * 0.52f;
            paint.setColor(Color.argb(70 + (i * 29) % 120, 255, 236, 255));
            canvas.drawCircle(sx, sy, 0.8f + (i % 3) * 0.55f, paint);
        }

        // Sun with neon halo
        paint.setShader(sunShader);
        canvas.drawCircle(sunX, sunY, sunR, paint);
        paint.setShader(null);

        // Retro stripes across the lower sun.
        paint.setColor(Color.parseColor("#D95A1C6E"));
        float stripeTop = sunY + sunR * 0.18f;
        float gap = sunR * 0.17f;
        for (int i = 0; i < 4; i++) {
            float top = stripeTop + i * gap;
            float height = sunR * (0.035f + i * 0.02f);
            rect.set(sunX - sunR, top, sunX + sunR, top + height);
            canvas.drawRect(rect, paint);
        }

        // Sea
        paint.setShader(seaShader);
        canvas.drawRect(0, horizon, w, h, paint);
        paint.setShader(null);

        // Sun reflection on the water.
        for (int i = 0; i < 15; i++) {
            float t = i / 14f;
            float y = horizon + h * 0.018f + t * (h - horizon) * 0.42f;
            float halfW = sunR * (0.85f - t * 0.55f) * (0.7f + ((i * 13) % 5) * 0.08f);
            int alpha = (int) (150 * (1f - t * 0.82f));
            paint.setColor(Color.argb(alpha, 255, 190 - (int) (t * 50), 130));
            rect.set(sunX - halfW, y, sunX + halfW, y + h * 0.008f + t * h * 0.004f);
            canvas.drawRoundRect(rect, 99f, 99f, paint);
        }

        // Horizon glow
        paint.setColor(Color.parseColor("#B3FFC27A"));
        canvas.drawRect(0, horizon - h * 0.003f, w, horizon + h * 0.004f, paint);

        // City silhouettes
        paint.setColor(Color.parseColor("#F20C0624"));
        canvas.drawPath(cityLeft, paint);
        canvas.drawPath(cityRight, paint);

        // A few lit windows in the city blocks.
        for (int i = 0; i < 26; i++) {
            float bx = ((i * 53) % 43) / 43f * w * 0.44f;
            float by = horizon - h * (0.012f + ((i * 17) % 9) * 0.008f);
            paint.setColor((i % 3 == 0) ? Color.parseColor("#CCFF5FA2") : Color.parseColor("#B34DE8FF"));
            canvas.drawRect(bx, by, bx + w * 0.006f, by + h * 0.007f, paint);
        }
        for (int i = 0; i < 12; i++) {
            float bx = w * 0.85f + ((i * 31) % 29) / 29f * w * 0.14f;
            float by = horizon - h * (0.014f + ((i * 19) % 8) * 0.009f);
            paint.setColor((i % 2 == 0) ? Color.parseColor("#CCFFD36B") : Color.parseColor("#B34DE8FF"));
            canvas.drawRect(bx, by, bx + w * 0.006f, by + h * 0.007f, paint);
        }

        // Palm silhouettes in the corners.
        paint.setColor(Color.parseColor("#F5050310"));
        drawPalm(canvas, w * 0.055f, h * 1.03f, w * 0.105f, h * 0.45f, w * 0.034f, false);
        drawPalm(canvas, w * 0.975f, h * 1.04f, -w * 0.115f, h * 0.42f, w * 0.036f, true);

        // Soft dark fade at the bottom so text stays easy to read.
        paint.setShader(bottomFade);
        canvas.drawRect(0, h * 0.55f, w, h, paint);
        paint.setShader(null);
    }

    private void drawPalm(Canvas canvas, float baseX, float baseY, float dx, float dy, float trunkW, boolean flip) {
        float crownX = baseX + dx;
        float crownY = baseY + dy;

        Path trunk = new Path();
        trunk.moveTo(baseX - trunkW * 0.5f, baseY);
        trunk.quadTo(baseX + dx * 0.25f - trunkW * 0.2f, baseY + dy * 0.55f, crownX - trunkW * 0.32f, crownY);
        trunk.lineTo(crownX + trunkW * 0.32f, crownY);
        trunk.quadTo(baseX + dx * 0.25f + trunkW * 0.35f, baseY + dy * 0.55f, baseX + trunkW * 0.58f, baseY);
        trunk.close();
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(trunk, paint);

        final float[] angles = { -168f, -138f, -104f, -72f, -38f, -10f, 20f };
        final float[] scales = { 0.88f, 1.05f, 1.0f, 1.02f, 1.04f, 0.94f, 0.72f };
        float unit = Math.min(w, h) * 0.19f;
        for (int i = 0; i < angles.length; i++) {
            canvas.save();
            canvas.translate(crownX, crownY);
            canvas.rotate(angles[i] + (flip ? 180f : 0f));
            canvas.scale(scales[i] * unit / 68f, scales[i] * unit / 68f);
            canvas.drawPath(leaf, paint);
            canvas.restore();
        }
        canvas.drawCircle(crownX, crownY, Math.max(trunkW * 0.42f, 3f), paint);
    }
}

package app.frameandroid;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

final class LiquidRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    void draw(Canvas canvas, int width, int height, long timeMs, float offsetX,
              float rippleX, float rippleY, float rippleAge) {
        float t = timeMs / 1000f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, width, height,
                new int[]{Color.rgb(5, 13, 32), Color.rgb(8, 35, 58), Color.rgb(4, 22, 38)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);

        // Soft drifting glows.
        drawGlow(canvas, width * (0.22f + 0.05f * (float) Math.sin(t * 0.35f) - offsetX * 0.03f),
                height * 0.24f, width * 0.46f, Color.argb(92, 124, 92, 255));
        drawGlow(canvas, width * (0.82f + 0.04f * (float) Math.cos(t * 0.28f) - offsetX * 0.02f),
                height * 0.38f, width * 0.42f, Color.argb(78, 20, 184, 166));

        // Sparkles, deterministic so they do not flicker randomly.
        paint.setColor(Color.argb(150, 220, 248, 255));
        for (int i = 0; i < 42; i++) {
            float x = ((i * 137.5f) % 100f) / 100f * width;
            float y = ((i * 61.7f) % 72f) / 100f * height;
            float twinkle = 0.45f + 0.55f * (0.5f + 0.5f * (float) Math.sin(t * 1.7f + i));
            paint.setAlpha((int) (120 * twinkle));
            canvas.drawCircle(x, y, 1.2f + (i % 3), paint);
        }
        paint.setAlpha(255);

        drawWave(canvas, width, height, t, 0.58f, 0.055f, Color.argb(120, 76, 61, 190), 0.55f, offsetX);
        drawWave(canvas, width, height, t, 0.68f, 0.065f, Color.argb(145, 18, 105, 178), 0.42f, offsetX);
        drawWave(canvas, width, height, t, 0.79f, 0.058f, Color.argb(165, 13, 148, 156), 0.72f, offsetX);
        drawWave(canvas, width, height, t, 0.90f, 0.045f, Color.argb(190, 28, 92, 120), 0.95f, offsetX);

        // Thin bright crest on the front wave.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, width * 0.0035f));
        paint.setColor(Color.argb(150, 183, 243, 74));
        path.reset();
        for (int x = 0; x <= width; x += Math.max(8, width / 60)) {
            float y = waveY(x, width, height, t, 0.90f, 0.045f, 0.95f, offsetX);
            if (x == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);

        if (rippleAge >= 0f && rippleAge < 1f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3f);
            paint.setColor(Color.argb((int) (170 * (1f - rippleAge)), 210, 250, 255));
            canvas.drawCircle(rippleX, rippleY, 24f + rippleAge * width * 0.42f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawGlow(Canvas canvas, float cx, float cy, float radius, int color) {
        paint.setShader(new android.graphics.RadialGradient(cx, cy, radius,
                color, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);
    }

    private void drawWave(Canvas canvas, int width, int height, float t, float base,
                          float amp, int color, float speed, float offsetX) {
        paint.setColor(color);
        path.reset();
        path.moveTo(0, height);
        int step = Math.max(8, width / 64);
        for (int x = 0; x <= width; x += step) {
            path.lineTo(x, waveY(x, width, height, t, base, amp, speed, offsetX));
        }
        path.lineTo(width, height);
        path.close();
        canvas.drawPath(path, paint);
    }

    private float waveY(float x, int width, int height, float t, float base,
                        float amp, float speed, float offsetX) {
        float phase = (x / (float) width) * (float) Math.PI * 2.2f
                + t * speed + offsetX * 1.4f;
        float y = base * height
                + (float) Math.sin(phase) * amp * height
                + (float) Math.sin(phase * 0.53f - t * speed * 0.7f) * amp * height * 0.45f;
        return y;
    }
}

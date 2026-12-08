package com.whoisfadi.liquidglass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** Paints the aurora backdrop used behind the icon grid and as the wallpaper. */
public final class AuroraPainter {

    private AuroraPainter() {
    }

    public static Bitmap paint(int width, int height) {
        int w = Math.max(2, width);
        int h = Math.max(2, height);

        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFF06060B);

        float span = Math.max(w, h);
        blob(canvas, w * 0.18f, h * 0.14f, span * 0.55f, 0x662F6BFF);
        blob(canvas, w * 0.88f, h * 0.24f, span * 0.48f, 0x5540E0FF);
        blob(canvas, w * 0.62f, h * 0.80f, span * 0.60f, 0x55FF4FA8);
        blob(canvas, w * 0.10f, h * 0.74f, span * 0.46f, 0x445C3DFF);
        blob(canvas, w * 0.50f, h * 0.48f, span * 0.72f, 0x2200FFC2);
        blob(canvas, w * 0.30f, h * 0.96f, span * 0.40f, 0x332F6BFF);

        return bitmap;
    }

    private static void blob(Canvas canvas, float x, float y, float radius, int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new RadialGradient(
                x, y, radius,
                color,
                color & 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, radius, paint);
    }
}

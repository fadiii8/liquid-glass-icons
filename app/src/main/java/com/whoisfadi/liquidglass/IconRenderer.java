package com.whoisfadi.liquidglass;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.BitmapShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Turns an app icon into a "liquid glass" tile: colour bleed underneath,
 * the original mark suspended in the middle, then milk, specular highlights
 * and a bright rim on top.
 */
public final class IconRenderer {

    public static final int PRESET_CLEAR = 0;
    public static final int PRESET_FROSTED = 1;
    public static final int PRESET_TINTED = 2;
    public static final int PRESET_AURORA = 3;

    public static final int SHAPE_SQUIRCLE = 0;
    public static final int SHAPE_CIRCLE = 1;
    public static final int SHAPE_ROUNDED = 2;

    private IconRenderer() {
    }

    public static Bitmap drawableToBitmap(Drawable drawable, int size) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        synchronized (drawable) {
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
        }
        return bitmap;
    }

    public static Bitmap render(Bitmap source, int size, int preset, int shape) {
        int px = Math.max(48, size);
        Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        float s = px;

        float inset = s * 0.075f;
        float box = s - inset * 2f;
        Path path = shapePath(shape, inset, box);
        int accent = dominantColor(source);

        drawShadow(canvas, path, s, accent);

        canvas.save();
        canvas.clipPath(path);
        drawColourBleed(canvas, source, s, preset);
        drawGlyph(canvas, source, s, preset, accent);
        drawGlass(canvas, path, s, preset);
        canvas.restore();

        drawRim(canvas, path, s);

        return out;
    }

    private static Path shapePath(int shape, float inset, float box) {
        Path path = new Path();
        if (shape == SHAPE_CIRCLE) {
            path.addOval(inset, inset, inset + box, inset + box, Path.Direction.CW);
            return path;
        }
        if (shape == SHAPE_ROUNDED) {
            float r = box * 0.22f;
            path.addRoundRect(new RectF(inset, inset, inset + box, inset + box), r, r, Path.Direction.CW);
            return path;
        }

        // Superellipse, close to the shape iOS uses for app icons.
        float cx = inset + box / 2f;
        float cy = inset + box / 2f;
        float radius = box / 2f;
        double exponent = 2.0 / 4.2;
        int segments = 96;
        for (int i = 0; i <= segments; i++) {
            double t = Math.PI * 2.0 * i / segments;
            double ct = Math.cos(t);
            double st = Math.sin(t);
            float x = (float) (Math.signum(ct) * Math.pow(Math.abs(ct), exponent));
            float y = (float) (Math.signum(st) * Math.pow(Math.abs(st), exponent));
            if (i == 0) {
                path.moveTo(cx + x * radius, cy + y * radius);
            } else {
                path.lineTo(cx + x * radius, cy + y * radius);
            }
        }
        path.close();
        return path;
    }

    private static void drawShadow(Canvas canvas, Path path, float s, int accent) {
        Paint ambient = new Paint(Paint.ANTI_ALIAS_FLAG);
        ambient.setColor(0xFF000000);
        ambient.setAlpha(110);
        ambient.setMaskFilter(new BlurMaskFilter(s * 0.11f, BlurMaskFilter.Blur.NORMAL));
        canvas.save();
        canvas.translate(0f, s * 0.05f);
        canvas.drawPath(path, ambient);
        canvas.restore();

        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setColor(accent);
        glow.setAlpha(70);
        glow.setMaskFilter(new BlurMaskFilter(s * 0.075f, BlurMaskFilter.Blur.NORMAL));
        canvas.save();
        canvas.translate(0f, s * 0.035f);
        canvas.drawPath(path, glow);
        canvas.restore();
    }

    private static void drawColourBleed(Canvas canvas, Bitmap source, float s, int preset) {
        Bitmap soft = blurred(source, preset == PRESET_FROSTED ? 10 : 18);
        BitmapShader shader = new BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);

        float cover = s / Math.min(soft.getWidth(), soft.getHeight());
        float scale = cover * 1.05f;
        Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate(
                (s - soft.getWidth() * scale) / 2f,
                (s - soft.getHeight() * scale) / 2f);
        shader.setLocalMatrix(matrix);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setShader(shader);
        paint.setAlpha(preset == PRESET_FROSTED ? 135 : 175);
        canvas.drawRect(0, 0, s, s, paint);
    }

    private static void drawGlyph(Canvas canvas, Bitmap source, float s, int preset, int accent) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setFilterBitmap(true);

        if (preset == PRESET_TINTED) {
            paint.setColorFilter(tintFilter(accent));
        } else if (preset == PRESET_AURORA) {
            paint.setColorFilter(monoFilter(0.8f));
        }

        float glyph = preset == PRESET_FROSTED ? 0.84f : 0.68f;
        float left = (s - s * glyph) / 2f;
        float right = left + s * glyph;

        Rect src = new Rect(0, 0, source.getWidth(), source.getHeight());
        RectF dst = new RectF(left, left, right, right);
        canvas.drawBitmap(source, src, dst, paint);
    }

    private static void drawGlass(Canvas canvas, Path path, float s, int preset) {
        int top;
        int middle;
        int bottom;

        switch (preset) {
            case PRESET_FROSTED:
                top = 0xA6FFFFFF;
                middle = 0x70FFFFFF;
                bottom = 0x8CFFFFFF;
                break;
            case PRESET_TINTED:
                top = 0x59FFFFFF;
                middle = 0x26FFFFFF;
                bottom = 0x4DFFFFFF;
                break;
            case PRESET_AURORA:
                top = 0x47FFFFFF;
                middle = 0x1AFFFFFF;
                bottom = 0x3DFFFFFF;
                break;
            default:
                top = 0x3DFFFFFF;
                middle = 0x0DFFFFFF;
                bottom = 0x29FFFFFF;
                break;
        }

        Paint milk = new Paint(Paint.ANTI_ALIAS_FLAG);
        milk.setShader(new LinearGradient(
                0f, 0f, 0f, s,
                new int[]{top, middle, bottom},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, s, s, milk);

        if (preset == PRESET_AURORA) {
            Paint iridescent = new Paint(Paint.ANTI_ALIAS_FLAG);
            iridescent.setShader(new LinearGradient(
                    0f, s, s, 0f,
                    new int[]{0x00000000, 0x2E7FD4FF, 0x22FFFFFF, 0x2EFF9BE0, 0x00000000},
                    new float[]{0f, 0.3f, 0.5f, 0.72f, 1f},
                    Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, s, s, iridescent);
        }

        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(s * 0.07f);
        edge.setColor(0x1F000000);
        edge.setMaskFilter(new BlurMaskFilter(s * 0.04f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawPath(path, edge);

        Paint specular = new Paint(Paint.ANTI_ALIAS_FLAG);
        specular.setShader(new RadialGradient(
                s * 0.34f, s * 0.12f, s * 0.7f,
                new int[]{0x66FFFFFF, 0x1AFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.42f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, s, s, specular);

        Paint hotspot = new Paint(Paint.ANTI_ALIAS_FLAG);
        hotspot.setShader(new RadialGradient(
                s * 0.22f, s * 0.10f, s * 0.26f,
                new int[]{0x8CFFFFFF, 0x00FFFFFF},
                null,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, s, s, hotspot);

        Paint lift = new Paint(Paint.ANTI_ALIAS_FLAG);
        lift.setShader(new RadialGradient(
                s * 0.5f, s * 1.02f, s * 0.62f,
                new int[]{0x40FFFFFF, 0x00FFFFFF},
                null,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, s, s, lift);
    }

    private static void drawRim(Canvas canvas, Path path, float s) {
        Paint bloom = new Paint(Paint.ANTI_ALIAS_FLAG);
        bloom.setStyle(Paint.Style.STROKE);
        bloom.setStrokeWidth(Math.max(2f, s * 0.02f));
        bloom.setColor(0x66FFFFFF);
        bloom.setMaskFilter(new BlurMaskFilter(Math.max(1.5f, s * 0.012f), BlurMaskFilter.Blur.NORMAL));
        canvas.drawPath(path, bloom);

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1.5f, s * 0.012f));
        rim.setShader(new LinearGradient(
                0f, 0f, s, s,
                new int[]{0xFFFFFFFF, 0x40FFFFFF, 0xB3FFFFFF},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawPath(path, rim);
    }

    private static Bitmap blurred(Bitmap source, int factor) {
        int w = Math.max(6, source.getWidth() / factor);
        int h = Math.max(6, source.getHeight() / factor);
        Bitmap small = Bitmap.createScaledBitmap(source, w, h, true);
        Bitmap big = Bitmap.createScaledBitmap(small, source.getWidth(), source.getHeight(), true);
        if (small != source && small != big) {
            small.recycle();
        }
        return big;
    }

    private static ColorMatrixColorFilter monoFilter(float saturation) {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(saturation);
        return new ColorMatrixColorFilter(matrix);
    }

    private static ColorMatrixColorFilter tintFilter(int accent) {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(0f);

        float r = Math.min(1f, Color.red(accent) / 255f * 1.15f);
        float g = Math.min(1f, Color.green(accent) / 255f * 1.15f);
        float b = Math.min(1f, Color.blue(accent) / 255f * 1.15f);
        ColorMatrix tint = new ColorMatrix(new float[]{
                r, 0f, 0f, 0f, 0f,
                0f, g, 0f, 0f, 0f,
                0f, 0f, b, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
        });
        matrix.postConcat(tint);
        return new ColorMatrixColorFilter(matrix);
    }

    public static int dominantColor(Bitmap bitmap) {
        if (bitmap == null) {
            return 0xFF5B7CFF;
        }
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        if (w < 2 || h < 2) {
            return 0xFF5B7CFF;
        }

        long rSum = 0;
        long gSum = 0;
        long bSum = 0;
        long weightSum = 0;

        for (int gy = 0; gy < 8; gy++) {
            for (int gx = 0; gx < 8; gx++) {
                int x = gx * (w - 1) / 7;
                int y = gy * (h - 1) / 7;
                int pixel = bitmap.getPixel(x, y);
                if (Color.alpha(pixel) < 40) {
                    continue;
                }
                int r = Color.red(pixel);
                int g = Color.green(pixel);
                int b = Color.blue(pixel);
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                int saturation = max - min;
                if (saturation < 22) {
                    continue;
                }
                int weight = saturation + 30;
                rSum += (long) r * weight;
                gSum += (long) g * weight;
                bSum += (long) b * weight;
                weightSum += weight;
            }
        }

        if (weightSum == 0) {
            return 0xFF5B7CFF;
        }

        int r = (int) (rSum / weightSum);
        int g = (int) (gSum / weightSum);
        int b = (int) (bSum / weightSum);
        return Color.rgb(Math.min(r, 235), Math.min(g, 235), Math.min(b, 235));
    }
}

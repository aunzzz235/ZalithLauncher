package com.movtery.zalithlauncher.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** One tiny blurred wallpaper sample per launcher; no screenshot or blur work during panel drawing. */
public final class WallpaperGlassBackdrop {
    private final ImageView source;
    private final WeakHashMap<View, Boolean> panels = new WeakHashMap<>();
    private WeakReference<Drawable> lastDrawable = new WeakReference<>(null);
    private int lastWidth, lastHeight;
    private float lastAlpha = -1;
    private ImageView.ScaleType lastScale;
    private Bitmap blurred;
    private final int[] sourceLocation = new int[2], panelLocation = new int[2];
    private final RectF destination = new RectF();

    public WallpaperGlassBackdrop(ImageView source) { this.source = source; }

    public void register(View panel) { panels.put(panel, Boolean.TRUE); }

    public void refresh() {
        int w = source.getWidth(), h = source.getHeight();
        Drawable drawable = source.getDrawable();
        if (w <= 0 || h <= 0 || drawable == null) return;
        if (lastDrawable.get() == drawable && lastWidth == w && lastHeight == h &&
            lastAlpha == source.getAlpha() && lastScale == source.getScaleType()) return;
        lastDrawable = new WeakReference<>(drawable);
        lastWidth = w; lastHeight = h;
        lastAlpha = source.getAlpha(); lastScale = source.getScaleType();
        Bitmap sample = null;
        try {
            float scale = Math.min(1f, 320f / Math.max(w, h));
            int sw = Math.max(1, Math.round(w * scale)), sh = Math.max(1, Math.round(h * scale));
            sample = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(sample);
            canvas.drawColor(0xff080f1c);
            canvas.scale(sw / (float) w, sh / (float) h);
            int layer = canvas.saveLayerAlpha(0, 0, w, h, Math.round(255 * source.getAlpha()));
            source.draw(canvas); // Reflects centerCrop / fitCenter / stretch and current image.
            canvas.restoreToCount(layer);
            int[] pixels = new int[sw * sh];
            sample.getPixels(pixels, 0, sw, 0, 0, sw, sh);
            int[] soft = GlassStylePolicy.blur(pixels, sw, sh, 3);
            sample.setPixels(soft, 0, sw, 0, 0, sw, sh);
            blurred = sample;
        } catch (RuntimeException ignored) {
            // Unsupported/hardware-only drawable: keep the translucent colored glass, without blur.
            if (sample != null) sample.recycle();
            blurred = null;
        }
        for (View panel : panels.keySet()) if (panel != null) panel.invalidate();
    }

    public void draw(Canvas canvas, View panel, Paint paint) {
        Bitmap image = blurred;
        if (image == null || !source.isAttachedToWindow() || !panel.isAttachedToWindow() ||
            !java.util.Objects.equals(source.getWindowToken(), panel.getWindowToken())) return;
        source.getLocationInWindow(sourceLocation);
        panel.getLocationInWindow(panelLocation);
        float x = sourceLocation[0] - panelLocation[0], y = sourceLocation[1] - panelLocation[1];
        destination.set(x, y, x + source.getWidth(), y + source.getHeight());
        canvas.drawBitmap(image, null, destination, paint);
    }
}

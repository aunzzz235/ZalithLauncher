package com.movtery.zalithlauncher.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Rounded wallpaper-backed glass with a translucent tint and subtle accent border. */
public final class FrostedPanelDrawable extends Drawable {
    private final WallpaperGlassBackdrop backdrop;
    private final View owner;
    private final float radius, strokeWidth;
    private final RectF rectangle = new RectF();
    private final RectF border = new RectF();
    private final Path clip = new Path();
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int strength = 255;
    private int tint, outline;
    private boolean pressed;

    public FrostedPanelDrawable(WallpaperGlassBackdrop backdrop, View owner, float radius, float strokeWidth) {
        this.backdrop = backdrop;
        this.owner = owner;
        this.radius = radius;
        this.strokeWidth = strokeWidth;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(strokeWidth);
        backdrop.register(owner);
    }

    public void setTone(int tint, int outline) {
        if (this.tint == tint && this.outline == outline) return;
        this.tint = tint;
        this.outline = outline;
        invalidateSelf();
    }

    @Override protected void onBoundsChange(Rect bounds) {
        rectangle.set(bounds);
        border.set(rectangle);
        border.inset(strokeWidth / 2, strokeWidth / 2);
        clip.reset();
        clip.addRoundRect(rectangle, radius, radius, Path.Direction.CW);
    }

    @Override public void draw(Canvas canvas) {
        if (strength == 0 || rectangle.isEmpty()) return;
        int saved = canvas.save();
        canvas.clipPath(clip);
        bitmapPaint.setAlpha(GlassStylePolicy.blurAlpha(strength));
        backdrop.draw(canvas, owner, bitmapPaint);
        fill.setColor(tint);
        int tintAlpha = GlassStylePolicy.tintAlpha(strength);
        fill.setAlpha(pressed ? Math.min(255, tintAlpha + 30) : tintAlpha);
        canvas.drawRoundRect(rectangle, radius, radius, fill);
        canvas.restoreToCount(saved);
        line.setColor(outline);
        line.setAlpha(GlassStylePolicy.strokeAlpha(strength));
        canvas.drawRoundRect(border, Math.max(0, radius - strokeWidth / 2), Math.max(0, radius - strokeWidth / 2), line);
    }

    @Override public void setAlpha(int alpha) {
        alpha = Math.max(0, Math.min(255, alpha));
        if (strength != alpha) { strength = alpha; invalidateSelf(); }
    }
    @Override public int getAlpha() { return strength; }
    @Override public void setColorFilter(ColorFilter filter) { fill.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public boolean isStateful() { return true; }
    @Override protected boolean onStateChange(int[] state) {
        boolean down = false;
        for (int s : state) if (s == android.R.attr.state_pressed) { down = true; break; }
        if (pressed != down) { pressed = down; invalidateSelf(); return true; }
        return false;
    }
}

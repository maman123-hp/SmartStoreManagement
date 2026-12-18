package com.example.smartstore;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;

public class AppIcons {

    public static Drawable googleLogoDrawable(Context ctx, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                float cx = px / 2f, cy = px / 2f, r = px * 0.38f, stroke = px * 0.16f;
                RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(stroke);
                p.setStrokeCap(Paint.Cap.BUTT);

                p.setColor(0xFFEA4335); canvas.drawArc(oval, -145f, 105f, false, p);
                p.setColor(0xFFFBBC05); canvas.drawArc(oval, 155f, 60f, false, p);
                p.setColor(0xFF34A853); canvas.drawArc(oval, 45f, 110f, false, p);
                p.setColor(0xFF4285F4); canvas.drawArc(oval, -8f, 55f, false, p);

                Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
                bar.setColor(0xFF4285F4);
                canvas.drawRect(cx, cy - stroke * 0.48f, cx + r + stroke * 0.42f, cy + stroke * 0.48f, bar);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable mailVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = strokePaint(tint, px * 0.08f);
                float padX = px * 0.16f, padY = px * 0.24f;
                canvas.drawRoundRect(new RectF(padX, padY, px - padX, px - padY), px * 0.08f, px * 0.08f, p);
                Path flap = new Path();
                flap.moveTo(padX, padY + px * 0.04f);
                flap.lineTo(px / 2f, px * 0.54f);
                flap.lineTo(px - padX, padY + px * 0.04f);
                canvas.drawPath(flap, p);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable gearVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                float cx = px / 2f, cy = px / 2f;
                Paint p = strokePaint(tint, px * 0.085f);
                Path gear = new Path();
                int teeth = 6;
                float rOuter = px * 0.37f, rInner = px * 0.27f;
                for (int i = 0; i < teeth; i++) {
                    double base = Math.toRadians(i * (360.0 / teeth) - 90.0);
                    double step = Math.toRadians(360.0 / teeth);
                    float x1 = (float) (cx + Math.cos(base - step * 0.24) * rInner);
                    float y1 = (float) (cy + Math.sin(base - step * 0.24) * rInner);
                    float x2 = (float) (cx + Math.cos(base - step * 0.14) * rOuter);
                    float y2 = (float) (cy + Math.sin(base - step * 0.14) * rOuter);
                    float x3 = (float) (cx + Math.cos(base + step * 0.14) * rOuter);
                    float y3 = (float) (cy + Math.sin(base + step * 0.14) * rOuter);
                    float x4 = (float) (cx + Math.cos(base + step * 0.24) * rInner);
                    float y4 = (float) (cy + Math.sin(base + step * 0.24) * rInner);
                    if (i == 0) gear.moveTo(x1, y1); else gear.lineTo(x1, y1);
                    gear.lineTo(x2, y2); gear.lineTo(x3, y3); gear.lineTo(x4, y4);
                }
                gear.close();
                canvas.drawPath(gear, p);
                canvas.drawCircle(cx, cy, px * 0.11f, p);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable storeVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = strokePaint(tint, px * 0.08f);
                Path roof = new Path();
                roof.moveTo(px * 0.16f, px * 0.40f);
                roof.lineTo(px * 0.24f, px * 0.22f);
                roof.lineTo(px * 0.76f, px * 0.22f);
                roof.lineTo(px * 0.84f, px * 0.40f);
                roof.close();
                canvas.drawPath(roof, p);
                canvas.drawRect(px * 0.22f, px * 0.40f, px * 0.78f, px * 0.78f, p);
                canvas.drawRect(px * 0.43f, px * 0.56f, px * 0.57f, px * 0.78f, p);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable categoryTagVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = strokePaint(tint, px * 0.08f);
                Path tag = new Path();
                tag.moveTo(px * 0.22f, px * 0.22f);
                tag.lineTo(px * 0.52f, px * 0.22f);
                tag.lineTo(px * 0.80f, px * 0.50f);
                tag.lineTo(px * 0.50f, px * 0.80f);
                tag.lineTo(px * 0.22f, px * 0.52f);
                tag.close();
                canvas.drawPath(tag, p);
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(tint);
                canvas.drawCircle(px * 0.36f, px * 0.36f, px * 0.045f, dot);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable imageVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = strokePaint(tint, px * 0.08f);
                canvas.drawRoundRect(new RectF(px * 0.20f, px * 0.22f, px * 0.80f, px * 0.78f), px * 0.09f, px * 0.09f, p);
                Path hills = new Path();
                hills.moveTo(px * 0.24f, px * 0.70f);
                hills.lineTo(px * 0.42f, px * 0.50f);
                hills.lineTo(px * 0.55f, px * 0.63f);
                hills.lineTo(px * 0.64f, px * 0.54f);
                hills.lineTo(px * 0.76f, px * 0.70f);
                canvas.drawPath(hills, p);
                Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
                sun.setColor(tint);
                canvas.drawCircle(px * 0.63f, px * 0.37f, px * 0.05f, sun);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable lockVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = strokePaint(tint, px * 0.08f);
                canvas.drawRoundRect(new RectF(px * 0.25f, px * 0.46f, px * 0.75f, px * 0.80f), px * 0.08f, px * 0.08f, p);
                canvas.drawArc(new RectF(px * 0.35f, px * 0.22f, px * 0.65f, px * 0.52f), 180f, 180f, false, p);
                canvas.drawLine(px * 0.35f, px * 0.37f, px * 0.35f, px * 0.46f, p);
                canvas.drawLine(px * 0.65f, px * 0.37f, px * 0.65f, px * 0.46f, p);
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(tint);
                canvas.drawCircle(px * 0.50f, px * 0.63f, px * 0.05f, dot);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable shareVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = strokePaint(tint, px * 0.085f);
                float lx = px * 0.28f, ly = px * 0.50f, rx = px * 0.70f, ty = px * 0.26f, by = px * 0.74f;
                canvas.drawLine(lx, ly, rx, ty, p);
                canvas.drawLine(lx, ly, rx, by, p);
                Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                fill.setColor(tint);
                float r = px * 0.10f;
                canvas.drawCircle(lx, ly, r, fill);
                canvas.drawCircle(rx, ty, r, fill);
                canvas.drawCircle(rx, by, r, fill);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    public static Drawable galleryDownloadVectorDrawable(Context ctx, int tint, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = strokePaint(tint, px * 0.085f);
                canvas.drawLine(px * 0.50f, px * 0.20f, px * 0.50f, px * 0.58f, p);
                Path arrow = new Path();
                arrow.moveTo(px * 0.35f, px * 0.45f);
                arrow.lineTo(px * 0.50f, px * 0.60f);
                arrow.lineTo(px * 0.65f, px * 0.45f);
                canvas.drawPath(arrow, p);
                Path tray = new Path();
                tray.moveTo(px * 0.22f, px * 0.64f);
                tray.lineTo(px * 0.22f, px * 0.78f);
                tray.lineTo(px * 0.78f, px * 0.78f);
                tray.lineTo(px * 0.78f, px * 0.64f);
                canvas.drawPath(tray, p);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private static Paint strokePaint(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        return p;
    }

    private static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                ctx.getResources().getDisplayMetrics()
        ));
    }
}
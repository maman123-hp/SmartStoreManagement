package com.example.smartstore;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

public final class UiKit {
    private UiKit() {}

    // ---------- MODERN ENTERPRISE PALETTE ----------
    public static final int BG = 0xFFF4F6FA;
    public static final int SURFACE = 0xFFFFFFFF;
    public static final int BORDER = 0xFFE2E8F0;
    public static final int DIVIDER = 0xFFE2E8F0;
    public static final int INK = 0xFF0F172A;
    public static final int SUB_INK = 0xFF334155;
    public static final int MUTED = 0xFF64748B;

    public static final int ACCENT = 0xFF4F46E5;
    public static final int ACCENT_DARK = 0xFF3730A3;
    public static final int ACCENT_SOFT = 0xFFEEF2FF;

    public static final int SUCCESS = 0xFF059669;
    public static final int SUCCESS_SOFT = 0xFFECFDF5;
    public static final int WHATSAPP_GREEN = 0xFF25D366;
    public static final int WHATSAPP_DARK = 0xFF128C7E;

    public static final int WARNING = 0xFFD97706;
    public static final int WARNING_SOFT = 0xFFFFFBEB;

    public static final int DANGER = 0xFFDC2626;
    public static final int DANGER_SOFT = 0xFFFEF2F2;

    public static final int INFO = 0xFF0284C7;
    public static final int INFO_SOFT = 0xFFF0F9FF;

    public static final int[] G_BRAND = {0xFF0F172A, 0xFF1E1B4B, 0xFF4338CA};
    public static final int[] G_AI    = {0xFF2563EB, 0xFF7C3AED, 0xFFEC4899};

    public static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable rounded(Activity a, int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(a, radiusDp));
        return g;
    }

    public static GradientDrawable outlined(Activity a, int fill, int stroke, float radiusDp) {
        GradientDrawable g = rounded(a, fill, radiusDp);
        if (stroke != 0) g.setStroke(dp(a, 1), stroke);
        return g;
    }

    public static Drawable ripple(Activity a, int fill, int stroke, float radiusDp) {
        GradientDrawable content = outlined(a, fill, stroke, radiusDp);
        GradientDrawable mask = rounded(a, 0xFFFFFFFF, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(0x224F46E5), content, mask);
    }

    public static Drawable circularRipple(Activity a) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(0xFFFFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(0x260F172A), null, mask);
    }

    public static GradientDrawable gradient(Activity a, int[] colors, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(a, radiusDp));
        return g;
    }

    /** Crisp, light haptic tick + subtle tactile press feel */
    public static void attachSpring(View v) {
        v.setOnTouchListener((view, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    int feedback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
                            ? HapticFeedbackConstants.TEXT_HANDLE_MOVE
                            : HapticFeedbackConstants.CLOCK_TICK;
                    view.performHapticFeedback(feedback, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                    view.animate().scaleX(0.98f).scaleY(0.98f).alpha(0.90f).setDuration(75).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120)
                            .setInterpolator(new DecelerateInterpolator()).start();
                    break;
            }
            return false;
        });
    }

    public static void animateEntrance(View v) {
        v.setAlpha(0f);
        v.setTranslationY(12f);
        v.animate().alpha(1f).translationY(0f).setDuration(190)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    public static LinearLayout card(Activity a) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(a, 16), dp(a, 16), dp(a, 16), dp(a, 16));
        c.setBackground(outlined(a, SURFACE, BORDER, 16));
        c.setElevation(dp(a, 1));
        return c;
    }

    public static TextView text(Activity a, String value, int size, int color) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (size >= 20) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView badge(Activity a, String label, int textColor, int bgColor) {
        TextView b = new TextView(a);
        b.setText(label);
        b.setTextSize(11);
        b.setTextColor(textColor);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(a, 10), dp(a, 4), dp(a, 10), dp(a, 4));
        b.setBackground(rounded(a, bgColor, 20));
        return b;
    }

    public static EditText field(Activity a, String hint, int type) {
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(INK);
        e.setTextSize(14);
        e.setPadding(dp(a, 14), dp(a, 13), dp(a, 14), dp(a, 13));
        e.setBackground(outlined(a, BG, BORDER, 12));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(a, 4), 0, dp(a, 10));
        e.setLayoutParams(lp);
        if (type != 0) e.setInputType(type);
        return e;
    }

    public static MaterialButton filledButton(Activity a, String label, int color) {
        MaterialButton b = new MaterialButton(a);
        b.setText(label);
        b.setTextSize(14);
        b.setTextColor(SURFACE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setCornerRadius(dp(a, 12));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setMinHeight(dp(a, 48));
        b.setElevation(0);
        b.setBackgroundTintList(ColorStateList.valueOf(color));
        b.setRippleColor(ColorStateList.valueOf(0x33FFFFFF));
        attachSpring(b);
        return b;
    }

    public static MaterialButton outlineButton(Activity a, String label, int color) {
        MaterialButton b = filledButton(a, label, SURFACE);
        b.setTextColor(color);
        b.setStrokeColor(ColorStateList.valueOf(color));
        b.setStrokeWidth(dp(a, 1));
        b.setRippleColor(ColorStateList.valueOf((color & 0x00FFFFFF) | 0x1F000000));
        return b;
    }

    public static LinearLayout.LayoutParams lp(Activity a, int topDp, int bottomDp) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.setMargins(0, dp(a, topDp), 0, dp(a, bottomDp));
        return l;
    }

    /** Official WhatsApp Vector Logo Drawable (Speech Bubble + Phone Receiver) */
    public static Drawable whatsappLogoDrawable(Activity a, int sizeDp) {
        int px = dp(a, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                float cx = px * 0.50f;
                float cy = px * 0.48f;
                float r = px * 0.40f;

                // Outer white speech bubble ring
                p.setColor(0xFFFFFFFF);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.085f);
                canvas.drawCircle(cx, cy, r, p);

                // Speech bubble bottom-left tail
                Path tail = new Path();
                tail.moveTo(px * 0.22f, px * 0.76f);
                tail.lineTo(px * 0.14f, px * 0.90f);
                tail.lineTo(px * 0.30f, px * 0.84f);
                tail.close();
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                p.setStrokeWidth(px * 0.03f);
                p.setStrokeJoin(Paint.Join.ROUND);
                canvas.drawPath(tail, p);

                // Clean white phone receiver inside
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.095f);
                p.setStrokeCap(Paint.Cap.ROUND);
                RectF arc = new RectF(px * 0.33f, px * 0.31f, px * 0.67f, px * 0.65f);
                canvas.drawArc(arc, 45, 95, false, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    /** Crisp Vector Checkmark Circle for Digital Receipt Header */
    public static Drawable receiptCheckDrawable(Activity a, int color, int sizeDp) {
        int px = dp(a, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(color);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.09f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);

                canvas.drawCircle(px * 0.50f, px * 0.50f, px * 0.40f, p);

                Path check = new Path();
                check.moveTo(px * 0.32f, px * 0.51f);
                check.lineTo(px * 0.45f, px * 0.64f);
                check.lineTo(px * 0.69f, px * 0.38f);
                canvas.drawPath(check, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    /** WhatsApp-Style Crisp Vector Back Arrow */
    public static Drawable backArrowDrawable(Activity a, int color, int sizeDp) {
        int px = dp(a, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(color);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.10f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);

                Path path = new Path();
                path.moveTo(px * 0.80f, px * 0.50f);
                path.lineTo(px * 0.22f, px * 0.50f);
                path.moveTo(px * 0.48f, px * 0.24f);
                path.lineTo(px * 0.22f, px * 0.50f);
                path.lineTo(px * 0.48f, px * 0.76f);
                canvas.drawPath(path, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    /** Clean Vector Camera Icon for Profile DP Badge */
    public static Drawable cameraIconDrawable(Activity a, int color, int sizeDp) {
        int px = dp(a, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(color);
                p.setStyle(Paint.Style.FILL);

                RectF body = new RectF(px * 0.14f, px * 0.30f, px * 0.86f, px * 0.78f);
                canvas.drawRoundRect(body, px * 0.12f, px * 0.12f, p);

                Path top = new Path();
                top.moveTo(px * 0.34f, px * 0.30f);
                top.lineTo(px * 0.40f, px * 0.18f);
                top.lineTo(px * 0.60f, px * 0.18f);
                top.lineTo(px * 0.66f, px * 0.30f);
                top.close();
                canvas.drawPath(top, p);

                p.setColor(ACCENT);
                canvas.drawCircle(px * 0.50f, px * 0.54f, px * 0.16f, p);
                p.setColor(color);
                canvas.drawCircle(px * 0.50f, px * 0.54f, px * 0.09f, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    /** Official 4-Color Google 'G' Vector Logo Drawable */
    public static Drawable googleLogoDrawable(Activity a, int sizeDp) {
        int px = dp(a, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                float stroke = px * 0.19f;
                p.setStrokeWidth(stroke);
                float pad = stroke * 0.65f;
                RectF rect = new RectF(pad, pad, px - pad, px - pad);

                p.setColor(0xFFEA4335);
                canvas.drawArc(rect, -145, 100, false, p);
                p.setColor(0xFFFBBC05);
                canvas.drawArc(rect, 155, 60, false, p);
                p.setColor(0xFF34A853);
                canvas.drawArc(rect, 45, 110, false, p);
                p.setColor(0xFF4285F4);
                canvas.drawArc(rect, -10, 55, false, p);

                p.setStyle(Paint.Style.FILL);
                float midY = px * 0.5f;
                canvas.drawRect(midY, midY - stroke * 0.48f, px - pad * 0.4f, midY + stroke * 0.48f, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }
}
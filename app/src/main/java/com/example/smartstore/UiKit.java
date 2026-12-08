package com.example.smartstore;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

/** Shared colours and small view helpers used by AuthScreen and AiScreen. */
public final class UiKit {
    private UiKit() {}

    public static final int BG = 0xFFF5F0FF;
    public static final int INK = 0xFF14233B;
    public static final int MUTED = 0xFF64748B;
    public static final int ACCENT = 0xFFC026D3;
    public static final int ACCENT_SOFT = 0xFFFBE8F8;
    public static final int DANGER = 0xFFDC2626;
    public static final int DIVIDER = 0xFFE9DDF7;

    public static final int[] G_BRAND = {0xFF7C3AED, 0xFFC026D3};
    public static final int[] G_AI = {0xFF6D28D9, 0xFFDB2777};

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable gradient(Context c, int[] colors, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static TextView text(Context c, String value, int sizeSp, int color) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        return t;
    }

    public static EditText field(Context c, String hint, int inputType) {
        EditText e = new EditText(c);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setHintTextColor(0xFF9AA5B5);
        e.setTextColor(INK);
        e.setTextSize(15);
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        GradientDrawable bg = rounded(c, 0xFFFAF7FF, 14);
        bg.setStroke(dp(c, 1), 0xFFE0D4F2);
        e.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(c, 5), 0, dp(c, 7));
        e.setLayoutParams(lp);
        if (inputType != 0) e.setInputType(inputType);
        return e;
    }

    public static MaterialButton filledButton(Context c, String label, int color) {
        MaterialButton b = new MaterialButton(c);
        b.setText(label);
        b.setTextSize(14);
        b.setTextColor(0xFFFFFFFF);
        b.setTypeface(null, 1);
        b.setAllCaps(false);
        b.setCornerRadius(dp(c, 16));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setMinHeight(dp(c, 52));
        b.setBackgroundTintList(ColorStateList.valueOf(color));
        return b;
    }

    public static LinearLayout card(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        card.setBackground(rounded(c, 0xFFFFFFFF, 20));
        card.setElevation(dp(c, 2));
        return card;
    }

    public static LinearLayout.LayoutParams lp(Context c, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(c, 4), dp(c, topDp), dp(c, 4), dp(c, bottomDp));
        return lp;
    }
}

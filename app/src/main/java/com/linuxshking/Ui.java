package com.linuxshking;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/** Gaya visual terpusat: warna, tombol, dan teks. Dipakai oleh MainActivity. */
public final class Ui {

    public static final int BG = 0xFF0D1117;
    public static final int SURFACE = 0xFF161B22;
    public static final int BORDER = 0xFF30363D;
    public static final int TEXT = 0xFFE6EDF3;
    public static final int MUTED = 0xFF8B949E;
    public static final int TERM = 0xFF7EE787;
    public static final int ACCENT = 0xFF238636;
    public static final int ACCENT_TEXT = 0xFFFFFFFF;
    public static final int DANGER = 0xFFDA3633;
    public static final int OK = 0xFF3FB950;
    public static final int WARN = 0xFFD29922;

    private Ui() {}

    public static int dp(Context c, int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable rounded(Context c, int color, int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(c, radiusDp));
        g.setColor(color);
        if (strokeColor != 0) g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    /** Tombol dengan sudut membulat dan efek sentuh. variant: "primary", "secondary", atau "danger". */
    public static Button button(Context c, String text, String variant) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(ACCENT_TEXT);
        b.setMinHeight(dp(c, 40));
        b.setMinimumHeight(dp(c, 40));
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        b.setStateListAnimator(null);
        int fill;
        int stroke = 0;
        if ("primary".equals(variant)) {
            fill = ACCENT;
        } else if ("danger".equals(variant)) {
            fill = DANGER;
        } else {
            fill = SURFACE;
            stroke = BORDER;
            b.setTextColor(TEXT);
        }
        GradientDrawable shape = rounded(c, fill, 10, stroke);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x33FFFFFF), shape, null));
        return b;
    }

    /** Label kecil berwarna (untuk status). */
    public static TextView label(Context c, String text, int color, int sizeSp) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    /** Teks layar terminal (monospace, hijau terang di atas hitam). */
    public static TextView terminalText(Context c) {
        TextView t = new TextView(c);
        t.setTextColor(TERM);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setLineSpacing(dp(c, 2), 1f);
        t.setTextIsSelectable(true);
        return t;
    }

    public static View panel(Context c, View child) {
        child.setBackground(rounded(c, SURFACE, 12, BORDER));
        child.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        return child;
    }
}

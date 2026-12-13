package com.buddyapps.approstrick;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/** Small drawing / styling helpers shared by the screens. */
public final class Ui {

    public static final int BG = 0xFFF1F5F9;
    public static final int SURFACE = 0xFFF8FAFC;
    public static final int CARD = 0xFFFFFFFF;
    public static final int BORDER = 0xFFE2E8F0;
    public static final int INK = 0xFF0F172A;
    public static final int MUTED = 0xFF64748B;
    public static final int EMERALD = 0xFF10B981;
    public static final int EMERALD_DARK = 0xFF059669;

    private static Typeface regular, medium, bold, black;

    private Ui() {
    }

    public static float dp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static int dpi(Context c, float v) {
        return Math.round(dp(c, v));
    }

    public static GradientDrawable round(int fill, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable round(int fill, float radiusDp, int stroke, float strokeDp, Context c) {
        GradientDrawable d = round(fill, radiusDp, c);
        d.setStroke(Math.max(1, dpi(c, strokeDp)), stroke);
        return d;
    }

    public static GradientDrawable circle(int fill, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        return d;
    }

    public static GradientDrawable circle(int fill, int stroke, float strokeDp, Context c) {
        GradientDrawable d = circle(fill, c);
        d.setStroke(Math.max(1, dpi(c, strokeDp)), stroke);
        return d;
    }

    /** Cairo from the assets, at the given weight (400, 700 or 900). */
    public static Typeface font(Context c, int weight) {
        if (weight >= 900 && black != null) return black;
        if (weight >= 700 && bold != null) return bold;
        if (weight < 700 && regular != null) return regular;
        Typeface t;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                t = new Typeface.Builder(c.getAssets(), "fonts/Cairo.ttf")
                        .setFontVariationSettings("'wght' " + weight)
                        .build();
                if (t == null) t = Typeface.createFromAsset(c.getAssets(), "fonts/Cairo.ttf");
            } else {
                t = Typeface.createFromAsset(c.getAssets(), "fonts/Cairo.ttf");
            }
        } catch (Throwable ex) {
            t = Typeface.create(Typeface.SANS_SERIF, weight >= 700 ? Typeface.BOLD : Typeface.NORMAL);
        }
        if (weight >= 900) black = t;
        else if (weight >= 700) bold = t;
        else regular = t;
        return t;
    }

    public static TextView text(Context c, String s, float sp, int color, int weight, int gravity) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(font(c, weight));
        t.setGravity(gravity);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView label(Context c, String s, float sp) {
        return text(c, s, sp, MUTED, 700, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
    }

    public static TextView sectionTitle(Context c, String s) {
        TextView t = text(c, s, 12.5f, MUTED, 800, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        return t;
    }

    /** A white, soft bordered card. */
    public static GradientDrawable card(Context c) {
        return round(CARD, 26, 0xFFF1F5F9, 1.5f, c);
    }

    public static int tint(int color, float alpha) {
        int a = Math.round(255 * Math.max(0f, Math.min(1f, alpha)));
        return (color & 0x00FFFFFF) | (a << 24);
    }
}

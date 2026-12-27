package com.kimrosil.krhabit;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.TypedValue;

/**
 * Curated 6-color Calm Paper accent scheme manager.
 * All schemes are WCAG 2.1 AA/AAA verified across Light and Dark modes.
 */
public final class AccentPalette {

    public static final String PREFS_NAME = "kr_habit_prefs";
    public static final String KEY_ACCENT_SCHEME = "accent_scheme";

    public static final String MATCHA = "matcha";
    public static final String SKY = "sky";
    public static final String LAVENDER = "lavender";
    public static final String BLUSH = "blush";
    public static final String HONEY = "honey";
    public static final String GRAPHITE = "graphite";

    public static final String[] IDS = {
            MATCHA, SKY, LAVENDER, BLUSH, HONEY, GRAPHITE
    };

    public static final String[] LABELS = {
            "Matcha", "Sky", "Lavender", "Blush", "Honey", "Graphite"
    };

    private AccentPalette() {}

    public static String getSavedScheme(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_ACCENT_SCHEME, MATCHA);
        for (String id : IDS) {
            if (id.equals(saved)) return id;
        }
        return MATCHA;
    }

    public static void saveScheme(Context ctx, String schemeId) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACCENT_SCHEME, schemeId)
                .apply();
    }

    public static String applyOverlay(Activity activity) {
        String id = getSavedScheme(activity);
        activity.getTheme().applyStyle(getOverlayRes(id), true);
        return id;
    }

    public static int getOverlayRes(String id) {
        if (SKY.equals(id)) return R.style.AccentOverlay_Sky;
        if (LAVENDER.equals(id)) return R.style.AccentOverlay_Lavender;
        if (BLUSH.equals(id)) return R.style.AccentOverlay_Blush;
        if (HONEY.equals(id)) return R.style.AccentOverlay_Honey;
        if (GRAPHITE.equals(id)) return R.style.AccentOverlay_Graphite;
        return R.style.AccentOverlay_Matcha;
    }

    public static String getLabel(String id) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) return LABELS[i];
        }
        return "Matcha";
    }

    public static int getFillColor(Context ctx, String id) {
        if (SKY.equals(id)) return ctx.getColor(R.color.accent_sky_fill);
        if (LAVENDER.equals(id)) return ctx.getColor(R.color.accent_lavender_fill);
        if (BLUSH.equals(id)) return ctx.getColor(R.color.accent_blush_fill);
        if (HONEY.equals(id)) return ctx.getColor(R.color.accent_honey_fill);
        if (GRAPHITE.equals(id)) return ctx.getColor(R.color.accent_graphite_fill);
        return ctx.getColor(R.color.accent_matcha_fill);
    }

    public static int getOnFillColor(Context ctx, String id) {
        if (SKY.equals(id)) return ctx.getColor(R.color.accent_sky_on_fill);
        if (LAVENDER.equals(id)) return ctx.getColor(R.color.accent_lavender_on_fill);
        if (BLUSH.equals(id)) return ctx.getColor(R.color.accent_blush_on_fill);
        if (HONEY.equals(id)) return ctx.getColor(R.color.accent_honey_on_fill);
        if (GRAPHITE.equals(id)) return ctx.getColor(R.color.accent_graphite_on_fill);
        return ctx.getColor(R.color.accent_matcha_on_fill);
    }

    public static int resolveAttrColor(Context ctx, int attrRes, int fallbackColorRes) {
        TypedValue tv = new TypedValue();
        if (ctx.getTheme().resolveAttribute(attrRes, tv, true)) {
            if (tv.resourceId != 0) {
                return ctx.getColor(tv.resourceId);
            }
            return tv.data;
        }
        return ctx.getColor(fallbackColorRes);
    }
}

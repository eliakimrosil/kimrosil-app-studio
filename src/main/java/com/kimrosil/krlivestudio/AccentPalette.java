package com.kimrosil.krlivestudio;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.TypedValue;

/**
 * Curated 6-color Broadcast Console accent scheme manager.
 * All schemes are WCAG 2.1 AA/AAA verified across Light and Dark modes.
 */
public final class AccentPalette {

    public static final String PREFS_NAME = "kim_live_studio_prefs";
    public static final String KEY_ACCENT_SCHEME = "pref_accent_scheme";

    public static final String TITANIUM = "titanium";
    public static final String COBALT = "cobalt";
    public static final String AMBER = "amber";
    public static final String EMERALD = "emerald";
    public static final String CRIMSON = "crimson";
    public static final String VIOLET = "violet";

    public static final String[] IDS = {
            TITANIUM, COBALT, AMBER, EMERALD, CRIMSON, VIOLET
    };

    public static final String[] LABELS = {
            "Titanium", "Cobalt", "Amber", "Emerald", "Crimson", "Violet"
    };

    private AccentPalette() {}

    public static String getSavedScheme(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_ACCENT_SCHEME, TITANIUM);
        for (String id : IDS) {
            if (id.equals(saved)) return id;
        }
        return TITANIUM;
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
        if (COBALT.equals(id)) return R.style.AccentOverlay_Cobalt;
        if (AMBER.equals(id)) return R.style.AccentOverlay_Amber;
        if (EMERALD.equals(id)) return R.style.AccentOverlay_Emerald;
        if (CRIMSON.equals(id)) return R.style.AccentOverlay_Crimson;
        if (VIOLET.equals(id)) return R.style.AccentOverlay_Violet;
        return R.style.AccentOverlay_Titanium;
    }

    public static String getLabel(String id) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) return LABELS[i];
        }
        return "Titanium";
    }

    public static int getFillColor(Context ctx, String id) {
        if (COBALT.equals(id)) return ctx.getColor(R.color.accent_cobalt_fill);
        if (AMBER.equals(id)) return ctx.getColor(R.color.accent_amber_fill);
        if (EMERALD.equals(id)) return ctx.getColor(R.color.accent_emerald_fill);
        if (CRIMSON.equals(id)) return ctx.getColor(R.color.accent_crimson_fill);
        if (VIOLET.equals(id)) return ctx.getColor(R.color.accent_violet_fill);
        return ctx.getColor(R.color.accent_titanium_fill);
    }

    public static int getOnFillColor(Context ctx, String id) {
        if (COBALT.equals(id)) return ctx.getColor(R.color.accent_cobalt_on_fill);
        if (AMBER.equals(id)) return ctx.getColor(R.color.accent_amber_on_fill);
        if (EMERALD.equals(id)) return ctx.getColor(R.color.accent_emerald_on_fill);
        if (CRIMSON.equals(id)) return ctx.getColor(R.color.accent_crimson_on_fill);
        if (VIOLET.equals(id)) return ctx.getColor(R.color.accent_violet_on_fill);
        return ctx.getColor(R.color.accent_titanium_on_fill);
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

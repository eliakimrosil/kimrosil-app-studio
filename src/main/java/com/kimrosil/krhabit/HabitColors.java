package com.kimrosil.krhabit;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * Soft Botanical & Pastel Palette Engine for KR Habits.
 * Provides cute, relaxing stationery-inspired colors harmonized across
 * Light and Dark themes with WCAG-verified contrast for icons and text.
 */
public final class HabitColors {

    // 8 Cute, Relaxing Soft Pastel Colors (Light-mode base values stored in DB/Cloud)
    public static final String[] PALETTE = new String[]{
            "#6CC29E", // Matcha Sage (Calm Botanical Mint)
            "#64BCC0", // Seafoam Mist (Tranquil Spa Aqua)
            "#75A9EB", // Sky Cloud (Serene Baby Blue)
            "#A790EA", // Soft Lavender (Calming Lilac)
            "#EA8BA4", // Sakura Blush (Cherry Blossom Pink)
            "#F0977B", // Warm Peach (Cozy Apricot Cream)
            "#EBB85E", // Honey Cream (Gentle Marigold)
            "#B8988E"  // Milk Tea (Warm Blush Taupe)
    };

    // Harmonized Dark-Mode Counterparts (soft luminous pastels on #1A1A1E charcoal)
    private static final String[] PALETTE_DARK = new String[]{
            "#7ED6B0", // Soft Matcha
            "#7CD1D5", // Soft Seafoam
            "#8BBDF7", // Soft Sky
            "#BBA6F5", // Soft Lavender
            "#F5A0B6", // Soft Sakura
            "#F7AD94", // Soft Peach
            "#F4C976", // Soft Honey
            "#C9ACA3"  // Soft Milk Tea
    };

    // Readable Light-Mode Text Counterparts (all WCAG 2.1 AA >= 4.7:1 on #FFFFFF)
    private static final String[] PALETTE_TEXT_LIGHT = new String[]{
            "#2A7A5A", // Deep Matcha
            "#24767A", // Deep Seafoam
            "#2F66AE", // Deep Sky
            "#634AB3", // Deep Lavender
            "#B04260", // Deep Sakura
            "#B55336", // Deep Peach
            "#9A6914", // Deep Honey
            "#78584E"  // Deep Milk Tea
    };

    public static final String DEFAULT_COLOR = PALETTE[0];

    private HabitColors() {}

    public static String getColorForIndex(int index) {
        if (index < 0) index = 0;
        return PALETTE[index % PALETTE.length];
    }

    public static int parseColor(String hex, int defaultColor) {
        if (hex == null || hex.trim().isEmpty()) return defaultColor;
        try {
            return Color.parseColor(hex.trim());
        } catch (Exception e) {
            return defaultColor;
        }
    }

    public static int parseColor(String hex) {
        return parseColor(hex, Color.parseColor(DEFAULT_COLOR));
    }

    public static boolean isNightMode(Context context) {
        int uiMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return uiMode == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * Maps any current or legacy stored hex code to its index in PALETTE, or -1 if custom.
     */
    private static int findPaletteIndex(String hex) {
        if (hex == null || hex.trim().isEmpty()) return 0;
        String t = hex.trim();
        for (int i = 0; i < PALETTE.length; i++) {
            if (PALETTE[i].equalsIgnoreCase(t) || PALETTE_DARK[i].equalsIgnoreCase(t)) {
                return i;
            }
        }
        // Gracefully map legacy v1.2 / v1.3.0 hex codes to the new relaxing pastel equivalents
        if ("#1F7A5A".equalsIgnoreCase(t) || "#10B981".equalsIgnoreCase(t) || "#059669".equalsIgnoreCase(t)) return 0; // Matcha Sage
        if ("#14747F".equalsIgnoreCase(t) || "#0D9488".equalsIgnoreCase(t)) return 1; // Seafoam Mist
        if ("#2B5CE6".equalsIgnoreCase(t) || "#2563EB".equalsIgnoreCase(t)) return 2; // Sky Cloud
        if ("#6342E8".equalsIgnoreCase(t) || "#7C3AED".equalsIgnoreCase(t) || "#4F46E5".equalsIgnoreCase(t)) return 3; // Soft Lavender
        if ("#BE3151".equalsIgnoreCase(t) || "#E11D48".equalsIgnoreCase(t)) return 4; // Sakura Blush
        if ("#C24E23".equalsIgnoreCase(t) || "#EA580C".equalsIgnoreCase(t)) return 5; // Warm Peach
        if ("#B86018".equalsIgnoreCase(t) || "#D97706".equalsIgnoreCase(t)) return 6; // Honey Cream
        if ("#475569".equalsIgnoreCase(t)) return 7; // Milk Tea
        return -1;
    }

    /**
     * Resolves a stored habit color hex into a theme-harmonized display pigment
     * for swatches, accent bars, heatmap tiles, and filled check-in rings.
     */
    public static int resolveDisplayColor(Context context, String hex) {
        boolean dark = isNightMode(context);
        int idx = findPaletteIndex(hex);
        if (idx >= 0) {
            return Color.parseColor(dark ? PALETTE_DARK[idx] : PALETTE[idx]);
        }
        int raw = parseColor(hex);
        return dark ? blend(raw, Color.WHITE, 0.25f) : raw;
    }

    /**
     * Resolves a stored habit color hex into a high-contrast text color suitable for
     * numbers and labels placed directly on card surfaces in Light and Dark modes.
     */
    public static int resolveTextColor(Context context, String hex) {
        boolean dark = isNightMode(context);
        int idx = findPaletteIndex(hex);
        if (idx >= 0) {
            return Color.parseColor(dark ? PALETTE_DARK[idx] : PALETTE_TEXT_LIGHT[idx]);
        }
        int raw = parseColor(hex);
        return dark ? blend(raw, Color.WHITE, 0.30f) : blend(raw, Color.parseColor("#18181B"), 0.35f);
    }

    /**
     * Returns deep warm ink on soft pastels or pure white on deep fills for crisp contrast.
     */
    public static int getContrastIconColor(int bgColor) {
        double lum = relativeLuminance(bgColor);
        return lum > 0.32 ? Color.parseColor("#18181B") : Color.WHITE;
    }

    private static double relativeLuminance(int color) {
        double r = linearChannel(Color.red(color) / 255.0);
        double g = linearChannel(Color.green(color) / 255.0);
        double b = linearChannel(Color.blue(color) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.722 * b;
    }

    private static double linearChannel(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    public static int blend(int c1, int c2, float ratioToC2) {
        float inv = 1f - ratioToC2;
        int r = (int) (Color.red(c1) * inv + Color.red(c2) * ratioToC2);
        int g = (int) (Color.green(c1) * inv + Color.green(c2) * ratioToC2);
        int b = (int) (Color.blue(c1) * inv + Color.blue(c2) * ratioToC2);
        return Color.rgb(r, g, b);
    }

    /**
     * Signature circular momentum check-in button: soft relaxing pastel fill when completed.
     */
    public static Drawable createCheckInDoneDrawable(Context context, int displayColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(displayColor);

        int rippleColor = Color.argb(60, 24, 24, 27);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, null);
    }

    /**
     * Signature circular momentum check-in button: clean hollow ring when pending.
     */
    public static Drawable createCheckInPendingDrawable(Context context, int displayColor) {
        float density = context.getResources().getDisplayMetrics().density;

        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(Color.TRANSPARENT);
        int strokeColor = context.getColor(R.color.border_strong);
        shape.setStroke(Math.max(2, (int) (1.6f * density)), strokeColor);

        int rippleColor = Color.argb(55, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, null);
    }

    /**
     * Rounded accent button drawable (e.g. Detail hero CTA).
     */
    public static Drawable createRoundedAccentDrawable(Context context, int displayColor, float radiusDp) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(radiusDp * density);
        shape.setColor(displayColor);

        int rippleColor = Color.argb(48, 24, 24, 27);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, null);
    }

    public static Drawable createRoundedOutlineDrawable(Context context, int displayColor, float radiusDp) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(radiusDp * density);
        shape.setColor(Color.argb(isNightMode(context) ? 30 : 36, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor)));
        shape.setStroke(Math.max(1, (int) (1.2f * density)), Color.argb(140, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor)));

        int rippleColor = Color.argb(45, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, null);
    }

    public static Drawable createAccentBarDrawable(Context context, int displayColor) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(2f * density);
        shape.setColor(displayColor);
        return shape;
    }

    public static Drawable createDotDrawable(int displayColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(displayColor);
        return shape;
    }

    public interface OnColorSelectedListener {
        void onColorSelected(String colorHex);
    }

    /**
     * Populates a balanced 8-swatch horizontal pastel color picker with vector checkmarks.
     */
    public static void populateColorPicker(final Context context,
                                           final LinearLayout container,
                                           final String selectedHex,
                                           final OnColorSelectedListener listener) {
        container.removeAllViews();
        int total = PALETTE.length;
        float density = context.getResources().getDisplayMetrics().density;
        int outerSize = (int) (34 * density);
        String current = normalizeToPalette(selectedHex);

        for (int i = 0; i < total; i++) {
            final String hex = PALETTE[i];
            final int displayColor = resolveDisplayColor(context, hex);
            final boolean isSelected = hex.equalsIgnoreCase(current);

            FrameLayout slot = new FrameLayout(context);
            LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(0, outerSize, 1f);
            slot.setLayoutParams(slotLp);

            FrameLayout swatch = new FrameLayout(context);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(outerSize, outerSize, Gravity.CENTER);
            swatch.setLayoutParams(lp);
            swatch.setClickable(true);
            swatch.setFocusable(true);

            if (isSelected) {
                GradientDrawable outerRing = new GradientDrawable();
                outerRing.setShape(GradientDrawable.OVAL);
                outerRing.setColor(Color.TRANSPARENT);
                outerRing.setStroke((int) (2f * density), displayColor);

                GradientDrawable innerFill = new GradientDrawable();
                innerFill.setShape(GradientDrawable.OVAL);
                innerFill.setColor(displayColor);

                LayerDrawable layered = new LayerDrawable(new Drawable[]{outerRing, innerFill});
                int inset = (int) (3.5f * density);
                layered.setLayerInset(1, inset, inset, inset, inset);
                swatch.setBackground(layered);

                ImageView ivCheck = new ImageView(context);
                int iconSize = (int) (14 * density);
                FrameLayout.LayoutParams checkLp = new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER);
                ivCheck.setLayoutParams(checkLp);
                ivCheck.setImageResource(R.drawable.ic_check);
                ivCheck.setImageTintList(ColorStateList.valueOf(getContrastIconColor(displayColor)));
                swatch.addView(ivCheck);
            } else {
                GradientDrawable fill = new GradientDrawable();
                fill.setShape(GradientDrawable.OVAL);
                fill.setColor(displayColor);
                LayerDrawable insetCircle = new LayerDrawable(new Drawable[]{fill});
                int inset = (int) (3f * density);
                insetCircle.setLayerInset(0, inset, inset, inset, inset);
                swatch.setBackground(insetCircle);
            }

            swatch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (listener != null) {
                        listener.onColorSelected(hex);
                    }
                    populateColorPicker(context, container, hex, listener);
                }
            });

            slot.addView(swatch);
            container.addView(slot);
        }
    }

    private static String normalizeToPalette(String hex) {
        int idx = findPaletteIndex(hex);
        return idx >= 0 ? PALETTE[idx] : DEFAULT_COLOR;
    }
}

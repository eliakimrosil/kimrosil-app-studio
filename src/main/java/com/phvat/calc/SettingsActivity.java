package com.phvat.calc;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Full-screen Calm Paper Settings screen for VatCal PH.
 */
public class SettingsActivity extends Activity {

    private SharedPreferences prefs;
    private int themeMode = 0; // 0 = Auto, 1 = Light, 2 = Dark
    private String accentScheme = AccentPalette.MATCHA;
    private boolean defaultInclusive = true;
    private double defaultWhtRate = 0.02;
    private boolean hapticsEnabled = true;

    private TextView tvDefInclusive, tvDefExclusive;
    private TextView tvDefEwt1, tvDefEwt2, tvDefEwt5;
    private Switch swHaptics;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE);
        themeMode = sp.getInt(MainActivity.KEY_THEME_MODE, 0);

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        if (themeMode == 1) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
        }
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (themeMode == 1) {
            setTheme(R.style.AppTheme_Light);
        } else if (themeMode == 2) {
            setTheme(R.style.AppTheme_Dark);
        } else {
            setTheme(R.style.AppTheme);
        }
        accentScheme = AccentPalette.applyOverlay(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE);
        defaultInclusive = prefs.getBoolean(MainActivity.KEY_DEFAULT_INCLUSIVE, true);
        defaultWhtRate = Double.longBitsToDouble(
                prefs.getLong(MainActivity.KEY_DEFAULT_WHT_BITS, Double.doubleToLongBits(0.02)));
        hapticsEnabled = prefs.getBoolean(MainActivity.KEY_HAPTICS, true);

        initViews();
    }

    private void initViews() {
        View btnBack = findViewById(R.id.btnBackSettings);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                finish();
            });
        }

        TextView tvAppVersion = findViewById(R.id.tvSettingsAppVersion);
        if (tvAppVersion != null) {
            try {
                String ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                tvAppVersion.setText("VatCal PH · v" + ver);
            } catch (Exception e) {
                tvAppVersion.setText("VatCal PH");
            }
        }

        // Soft pastel row icon badges (Calm Paper)
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        stylePastelBadge(findViewById(R.id.badgeStorefront), (ImageView) findViewById(R.id.ivStorefrontIcon),
                dark ? "#BBA6F5" : "#A790EA", dark ? "#BBA6F5" : "#634AB3", dark);
        stylePastelBadge(findViewById(R.id.badgeReset), (ImageView) findViewById(R.id.ivResetIcon),
                dark ? "#F5A0B6" : "#EA8BA4", dark ? "#F28FA3" : "#B03E54", dark);

        // 1. Appearance (Light | Dark | Auto) — 48dp hitboxes, sleek 32dp elevated paper pills
        View btnLight = findViewById(R.id.btnThemeLight);
        View btnDark = findViewById(R.id.btnThemeDark);
        View btnAuto = findViewById(R.id.btnThemeAuto);
        View pillLight = findViewById(R.id.pillLight);
        View pillDark = findViewById(R.id.pillDark);
        View pillAuto = findViewById(R.id.pillAuto);
        TextView lblLight = findViewById(R.id.labelLight);
        TextView lblDark = findViewById(R.id.labelDark);
        TextView lblAuto = findViewById(R.id.labelAuto);
        ImageView icLight = findViewById(R.id.iconLight);
        ImageView icDark = findViewById(R.id.iconDark);
        ImageView icAuto = findViewById(R.id.iconAuto);

        updateThemeSegments(
                new View[]{pillAuto, pillLight, pillDark},
                new TextView[]{lblAuto, lblLight, lblDark},
                new ImageView[]{icAuto, icLight, icDark}
        );

        btnLight.setOnClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.CONFIRM); setThemeMode(1); });
        btnDark.setOnClickListener(v ->  { v.performHapticFeedback(HapticFeedbackConstants.CONFIRM); setThemeMode(2); });
        btnAuto.setOnClickListener(v ->  { v.performHapticFeedback(HapticFeedbackConstants.CONFIRM); setThemeMode(0); });

        // 1b. Accent Color Swatches (6 WCAG-verified Calm Paper schemes)
        setupAccentSwatches();

        // 2. Default VAT Mode
        View btnDefInclusive = findViewById(R.id.btnDefInclusive);
        View btnDefExclusive = findViewById(R.id.btnDefExclusive);
        tvDefInclusive = findViewById(R.id.tvDefInclusive);
        tvDefExclusive = findViewById(R.id.tvDefExclusive);
        refreshDefaultModeTabs();

        btnDefInclusive.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            defaultInclusive = true;
            prefs.edit().putBoolean(MainActivity.KEY_DEFAULT_INCLUSIVE, true).apply();
            refreshDefaultModeTabs();
        });
        btnDefExclusive.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            defaultInclusive = false;
            prefs.edit().putBoolean(MainActivity.KEY_DEFAULT_INCLUSIVE, false).apply();
            refreshDefaultModeTabs();
        });

        // 3. Default EWT Rate
        View btnDefEwt1 = findViewById(R.id.btnDefEwt1);
        View btnDefEwt2 = findViewById(R.id.btnDefEwt2);
        View btnDefEwt5 = findViewById(R.id.btnDefEwt5);
        tvDefEwt1 = findViewById(R.id.tvDefEwt1);
        tvDefEwt2 = findViewById(R.id.tvDefEwt2);
        tvDefEwt5 = findViewById(R.id.tvDefEwt5);
        refreshDefaultEwtTabs();

        btnDefEwt1.setOnClickListener(v -> selectDefaultEwt(0.01, v));
        btnDefEwt2.setOnClickListener(v -> selectDefaultEwt(0.02, v));
        btnDefEwt5.setOnClickListener(v -> selectDefaultEwt(0.05, v));

        // 4. Haptic feedback switch (uses native Calm Paper colorControlActivated)
        swHaptics = findViewById(R.id.swHaptics);
        if (swHaptics != null) {
            swHaptics.setChecked(hapticsEnabled);
            swHaptics.setOnCheckedChangeListener((btn, checked) -> {
                hapticsEnabled = checked;
                prefs.edit().putBoolean(MainActivity.KEY_HAPTICS, checked).apply();
                if (checked) btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            });
        }

        // 5. Storefront Link
        View btnStorefront = findViewById(R.id.btnStorefrontLink);
        if (btnStorefront != null) {
            btnStorefront.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                String url = "https://apps.kimrosil.com/ph-vat-calculator/";
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("VatCal PH Storefront", url));
                    }
                    Toast.makeText(this, "Link copied", Toast.LENGTH_SHORT).show();
                }
            });
        }

        // 6. Reset Defaults
        View btnReset = findViewById(R.id.btnResetDefaults);
        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                defaultInclusive = true;
                defaultWhtRate = 0.02;
                hapticsEnabled = true;
                prefs.edit()
                        .putBoolean(MainActivity.KEY_DEFAULT_INCLUSIVE, true)
                        .putLong(MainActivity.KEY_DEFAULT_WHT_BITS, Double.doubleToLongBits(0.02))
                        .putBoolean(MainActivity.KEY_HAPTICS, true)
                        .putLong(MainActivity.KEY_RESET_TIMESTAMP, System.currentTimeMillis())
                        .apply();
                if (swHaptics != null) swHaptics.setChecked(true);
                refreshDefaultModeTabs();
                refreshDefaultEwtTabs();
                Toast.makeText(this, "Calculator defaults restored", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void setupAccentSwatches() {
        TextView tvAccentName = findViewById(R.id.tvAccentName);
        if (tvAccentName != null) {
            tvAccentName.setText(AccentPalette.getLabel(accentScheme));
        }

        int[] btnIds = {
                R.id.btnSwatchMatcha, R.id.btnSwatchSky, R.id.btnSwatchLavender,
                R.id.btnSwatchBlush, R.id.btnSwatchHoney, R.id.btnSwatchGraphite
        };
        int[] ringIds = {
                R.id.ringSwatchMatcha, R.id.ringSwatchSky, R.id.ringSwatchLavender,
                R.id.ringSwatchBlush, R.id.ringSwatchHoney, R.id.ringSwatchGraphite
        };
        int[] dotIds = {
                R.id.dotSwatchMatcha, R.id.dotSwatchSky, R.id.dotSwatchLavender,
                R.id.dotSwatchBlush, R.id.dotSwatchHoney, R.id.dotSwatchGraphite
        };
        int[] chkIds = {
                R.id.chkSwatchMatcha, R.id.chkSwatchSky, R.id.chkSwatchLavender,
                R.id.chkSwatchBlush, R.id.chkSwatchHoney, R.id.chkSwatchGraphite
        };

        float density = getResources().getDisplayMetrics().density;
        int hairlineColor = getColor(R.color.border_hairline);

        for (int i = 0; i < AccentPalette.IDS.length; i++) {
            final String id = AccentPalette.IDS[i];
            boolean selected = id.equals(accentScheme);
            int fillColor = AccentPalette.getFillColor(this, id);
            int onFillColor = AccentPalette.getOnFillColor(this, id);

            View btn = findViewById(btnIds[i]);
            View ring = findViewById(ringIds[i]);
            View dot = findViewById(dotIds[i]);
            ImageView chk = findViewById(chkIds[i]);

            if (dot != null) {
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(fillColor);
                dotBg.setStroke(Math.max(1, Math.round(1f * density)), hairlineColor);
                dot.setBackground(dotBg);
            }

            if (ring != null) {
                if (selected) {
                    GradientDrawable ringBg = new GradientDrawable();
                    ringBg.setShape(GradientDrawable.OVAL);
                    ringBg.setColor(Color.TRANSPARENT);
                    ringBg.setStroke(Math.max(2, Math.round(1.5f * density)), fillColor);
                    ring.setBackground(ringBg);
                    ring.setVisibility(View.VISIBLE);
                } else {
                    ring.setVisibility(View.INVISIBLE);
                }
            }

            if (chk != null) {
                chk.setImageTintList(ColorStateList.valueOf(onFillColor));
                chk.setVisibility(selected ? View.VISIBLE : View.GONE);
            }

            if (btn != null) {
                btn.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                    if (!id.equals(accentScheme)) {
                        accentScheme = id;
                        AccentPalette.saveScheme(this, id);
                        recreate();
                        overridePendingTransition(0, 0);
                    }
                });
            }
        }
    }

    private void selectDefaultEwt(double rate, View v) {
        v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        defaultWhtRate = rate;
        prefs.edit().putLong(MainActivity.KEY_DEFAULT_WHT_BITS, Double.doubleToLongBits(rate)).apply();
        refreshDefaultEwtTabs();
    }

    private void styleSegmentTab(TextView tv, boolean active) {
        if (tv == null) return;
        Typeface semi = null;
        Typeface med = null;
        try {
            semi = getResources().getFont(R.font.jakarta_semibold);
            med = getResources().getFont(R.font.jakarta_medium);
        } catch (Throwable ignored) {}

        int onAccentColor = AccentPalette.resolveAttrColor(this, R.attr.colorAccentOnFill, R.color.text_on_accent);
        tv.setBackgroundResource(active ? R.drawable.bg_segmented_active : R.drawable.bg_segmented_inactive);
        tv.setTextColor(active ? onAccentColor : getColor(R.color.text_secondary));
        if (active && semi != null) tv.setTypeface(semi);
        else if (!active && med != null) tv.setTypeface(med);
    }

    private void refreshDefaultModeTabs() {
        styleSegmentTab(tvDefInclusive, defaultInclusive);
        styleSegmentTab(tvDefExclusive, !defaultInclusive);
    }

    private void refreshDefaultEwtTabs() {
        styleSegmentTab(tvDefEwt1, Math.abs(defaultWhtRate - 0.01) < 0.0001);
        styleSegmentTab(tvDefEwt2, Math.abs(defaultWhtRate - 0.02) < 0.0001);
        styleSegmentTab(tvDefEwt5, Math.abs(defaultWhtRate - 0.05) < 0.0001);
    }

    private void stylePastelBadge(View badgeView, ImageView iconView, String bgHex, String iconHex, boolean dark) {
        if (badgeView == null) return;
        float density = getResources().getDisplayMetrics().density;
        int c = Color.parseColor(bgHex);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(9f * density);
        gd.setColor(Color.argb(dark ? 36 : 44, Color.red(c), Color.green(c), Color.blue(c)));
        badgeView.setBackground(gd);

        if (iconView != null) {
            iconView.setImageTintList(ColorStateList.valueOf(Color.parseColor(iconHex)));
        }
    }

    private void setThemeMode(int mode) {
        if (themeMode != mode) {
            themeMode = mode;
            prefs.edit().putInt(MainActivity.KEY_THEME_MODE, themeMode).apply();
            recreate();
            overridePendingTransition(0, 0);
        }
    }

    private void updateThemeSegments(View[] containers, TextView[] labels, ImageView[] icons) {
        Typeface activeTf = null;
        Typeface inactiveTf = null;
        try {
            activeTf = getResources().getFont(R.font.jakarta_semibold);
            inactiveTf = getResources().getFont(R.font.jakarta_medium);
        } catch (Throwable ignored) {}

        int activeColor = AccentPalette.resolveAttrColor(this, R.attr.colorAccentOnFill, R.color.text_on_accent);
        int inactiveColor = getColor(R.color.text_secondary);

        for (int i = 0; i < 3; i++) {
            boolean active = (themeMode == i);
            containers[i].setBackgroundResource(active ? R.drawable.bg_segmented_active : R.drawable.bg_segmented_inactive);
            labels[i].setTextColor(active ? activeColor : inactiveColor);
            if (active && activeTf != null) {
                labels[i].setTypeface(activeTf);
            } else if (!active && inactiveTf != null) {
                labels[i].setTypeface(inactiveTf);
            } else {
                labels[i].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            }
            icons[i].setImageTintList(ColorStateList.valueOf(active ? activeColor : inactiveColor));
        }
    }
}

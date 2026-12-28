package com.kimrosil.krlivestudio;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Full-screen Broadcast Console Settings activity with Appearance switcher,
 * 6-color WCAG-verified Console Accent picker, Guides & Support, and Studio Colophon.
 */
public class SettingsActivity extends Activity {

    public static final String EXTRA_REQUEST_WALKTHROUGH = "request_walkthrough";
    public static final String PREF_DEFAULTS_RESET_TS = "pref_defaults_reset_ts";

    private int themeMode = 2; // 0 = Auto, 1 = Light, 2 = Dark (default)
    private String accentScheme = AccentPalette.TITANIUM;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences(AccentPalette.PREFS_NAME, MODE_PRIVATE);
        themeMode = sp.getInt("pref_theme_mode", 2);

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        if (themeMode == 0) {
            int sysNight = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
            if (sysNight == 2) {
                config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
            } else {
                config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_NO;
            }
        } else if (themeMode == 1) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_NO;
        } else {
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
        applySystemBars();
        initViews();
    }

    private void applySystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
                if (!isNight) {
                    controller.setSystemBarsAppearance(
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                } else {
                    controller.setSystemBarsAppearance(0,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            }
        }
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
                tvAppVersion.setText("KR Live Studio · v" + ver);
            } catch (Exception e) {
                tvAppVersion.setText("KR Live Studio");
            }
        }

        // Theme Mode Segmented Controls
        View btnAuto = findViewById(R.id.btnThemeAuto);
        View btnLight = findViewById(R.id.btnThemeLight);
        View btnDark = findViewById(R.id.btnThemeDark);
        View pillAuto = findViewById(R.id.pillAuto);
        View pillLight = findViewById(R.id.pillLight);
        View pillDark = findViewById(R.id.pillDark);
        TextView tvAuto = findViewById(R.id.labelAuto);
        TextView tvLight = findViewById(R.id.labelLight);
        TextView tvDark = findViewById(R.id.labelDark);
        ImageView ivAuto = findViewById(R.id.iconAuto);
        ImageView ivLight = findViewById(R.id.iconLight);
        ImageView ivDark = findViewById(R.id.iconDark);

        updateThemeSegments(
                new View[]{pillAuto, pillLight, pillDark},
                new TextView[]{tvAuto, tvLight, tvDark},
                new ImageView[]{ivAuto, ivLight, ivDark}
        );

        btnAuto.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            setThemeMode(0);
        });
        btnLight.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            setThemeMode(1);
        });
        btnDark.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            setThemeMode(2);
        });

        setupAccentSwatches();

        // Guides & Support
        View btnWalkthrough = findViewById(R.id.btnSettingsWalkthrough);
        if (btnWalkthrough != null) {
            btnWalkthrough.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                Intent data = new Intent();
                data.putExtra(EXTRA_REQUEST_WALKTHROUGH, true);
                setResult(RESULT_OK, data);
                finish();
            });
        }

        View btnFaq = findViewById(R.id.btnSettingsFaq);
        if (btnFaq != null) {
            btnFaq.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                StudioDialogs.showFaq(SettingsActivity.this);
            });
        }

        View btnFeedback = findViewById(R.id.btnSettingsFeedback);
        if (btnFeedback != null) {
            btnFeedback.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                StudioDialogs.showFeedback(SettingsActivity.this);
            });
        }

        // Resources
        View btnShowcase = findViewById(R.id.btnSettingsShowcase);
        if (btnShowcase != null) {
            btnShowcase.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                openWebUrl("https://apps.kimrosil.com/kim-live-studio/");
            });
        }

        View btnPrivacy = findViewById(R.id.btnSettingsPrivacy);
        if (btnPrivacy != null) {
            btnPrivacy.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                openWebUrl("https://apps.kimrosil.com/kim-live-studio/privacy.html");
            });
        }

        View btnReset = findViewById(R.id.btnSettingsResetDefaults);
        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                SharedPreferences sp = getSharedPreferences(AccentPalette.PREFS_NAME, MODE_PRIVATE);
                sp.edit()
                        .remove("pref_server_url_platform_0")
                        .remove("pref_server_url_platform_1")
                        .remove("pref_server_url_platform_2")
                        .remove("pref_server_url_platform_3")
                        .remove("pref_server_url_platform_4")
                        .putInt("pref_res_preset", 1080)
                        .putInt("pref_width", 1920)
                        .putInt("pref_height", 1080)
                        .putInt("pref_fps", 30)
                        .putInt("pref_orientation", MainActivity.ORIENT_LANDSCAPE)
                        .putInt("pref_bitrate_kbps", 2500)
                        .putBoolean("pref_abr_enabled", true)
                        .putInt("pref_audio_mode", MainActivity.AUDIO_MODE_MIC)
                        .putBoolean("pref_mic_enabled", true)
                        .putInt("pref_mic_gain", 100)
                        .putInt("pref_internal_gain", 80)
                        .putBoolean("pref_auto_duck", true)
                        .putBoolean("pref_local_record", false)
                        .putLong(PREF_DEFAULTS_RESET_TS, System.currentTimeMillis())
                        .apply();
                Toast.makeText(SettingsActivity.this, "Encoder defaults restored", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void setupAccentSwatches() {
        TextView tvAccentName = findViewById(R.id.tvAccentName);
        if (tvAccentName != null) {
            tvAccentName.setText(AccentPalette.getLabel(accentScheme));
        }

        int[] btnIds = {
                R.id.btnSwatchTitanium, R.id.btnSwatchCobalt, R.id.btnSwatchAmber,
                R.id.btnSwatchEmerald, R.id.btnSwatchCrimson, R.id.btnSwatchViolet
        };
        int[] ringIds = {
                R.id.ringSwatchTitanium, R.id.ringSwatchCobalt, R.id.ringSwatchAmber,
                R.id.ringSwatchEmerald, R.id.ringSwatchCrimson, R.id.ringSwatchViolet
        };
        int[] dotIds = {
                R.id.dotSwatchTitanium, R.id.dotSwatchCobalt, R.id.dotSwatchAmber,
                R.id.dotSwatchEmerald, R.id.dotSwatchCrimson, R.id.dotSwatchViolet
        };
        int[] chkIds = {
                R.id.chkSwatchTitanium, R.id.chkSwatchCobalt, R.id.chkSwatchAmber,
                R.id.chkSwatchEmerald, R.id.chkSwatchCrimson, R.id.chkSwatchViolet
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
                        AccentPalette.saveScheme(SettingsActivity.this, id);
                        recreate();
                        overridePendingTransition(0, 0);
                    }
                });
            }
        }
    }

    private void setThemeMode(int mode) {
        if (themeMode != mode) {
            themeMode = mode;
            SharedPreferences sp = getSharedPreferences(AccentPalette.PREFS_NAME, MODE_PRIVATE);
            sp.edit().putInt("pref_theme_mode", themeMode).apply();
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
            }
            icons[i].setImageTintList(ColorStateList.valueOf(active ? activeColor : inactiveColor));
        }
    }

    private void openWebUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open browser", Toast.LENGTH_SHORT).show();
        }
    }
}

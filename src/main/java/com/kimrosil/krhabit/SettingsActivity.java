package com.kimrosil.krhabit;

import android.Manifest;
import android.accounts.AccountManager;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/**
 * Full-screen calm Settings screen with grouped preference cards,
 * Matcha Sage appearance switcher, Cloud Sync controls, and studio colophon.
 */
public class SettingsActivity extends Activity {

    private static final int REQ_CODE_ACCOUNT_PICKER = 2001;

    private DatabaseHelper dbHelper;
    private FirebaseSyncEngine syncEngine;
    private int themeMode = 0; // 0 = Auto, 1 = Light, 2 = Dark
    private String accentScheme = AccentPalette.MATCHA;

    private TextView tvUserName;
    private TextView tvUserEmail;
    private ImageView ivAvatarIcon;
    private TextView tvAvatar;
    private ImageView ivAvatar;
    private View viewSyncDot;
    private TextView tvSyncStatus;
    private View layoutSignedInActions;
    private View layoutSignedOutActions;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences("kr_habit_theme", Context.MODE_PRIVATE);
        themeMode = sp.getInt("theme_mode", 0);

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        if (themeMode == 1) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
        }
        Context context = newBase.createConfigurationContext(config);
        super.attachBaseContext(context);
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

        dbHelper = new DatabaseHelper(this);
        syncEngine = new FirebaseSyncEngine(this, dbHelper);

        initViews();
        updateAccountUi();
    }

    private void initViews() {
        View btnBack = findViewById(R.id.btnBackSettings);
        if (btnBack != null) {
            btnBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    finish();
                }
            });
        }

        // Dynamic version colophon
        TextView tvAppVersion = findViewById(R.id.tvSettingsAppVersion);
        if (tvAppVersion != null) {
            try {
                String ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                tvAppVersion.setText("KR Habits · v" + ver);
            } catch (Exception e) {
                tvAppVersion.setText("KR Habits");
            }
        }

        // Style soft pastel icon badges
        stylePastelBadge(findViewById(R.id.badgeSyncNow), (ImageView) findViewById(R.id.ivSyncNowIcon), HabitColors.PALETTE[0]); // Matcha Sage
        stylePastelBadge(findViewById(R.id.badgeSwitchAccount), (ImageView) findViewById(R.id.ivSwitchAccountIcon), HabitColors.PALETTE[2]); // Sky Cloud
        stylePastelBadge(findViewById(R.id.badgeSignOut), (ImageView) findViewById(R.id.ivSignOutIcon), HabitColors.PALETTE[4]); // Sakura Blush
        stylePastelBadge(findViewById(R.id.badgeNotification), (ImageView) findViewById(R.id.ivNotificationIcon), HabitColors.PALETTE[6]); // Honey Cream
        stylePastelBadge(findViewById(R.id.badgeStorefront), (ImageView) findViewById(R.id.ivStorefrontIcon), HabitColors.PALETTE[3]); // Soft Lavender

        // Account views
        tvUserName = findViewById(R.id.tvSettingsUserName);
        tvUserEmail = findViewById(R.id.tvSettingsUserEmail);
        ivAvatarIcon = findViewById(R.id.ivSettingsAvatarIcon);
        tvAvatar = findViewById(R.id.tvSettingsAvatar);
        ivAvatar = findViewById(R.id.ivSettingsAvatar);
        viewSyncDot = findViewById(R.id.viewSettingsSyncDot);
        tvSyncStatus = findViewById(R.id.tvSettingsSyncStatus);
        layoutSignedInActions = findViewById(R.id.layoutSettingsSignedInActions);
        layoutSignedOutActions = findViewById(R.id.layoutSettingsSignedOutActions);

        // Appearance segmented controls (48dp invisible hitboxes + sleek 36dp pills)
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

        btnAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                setThemeMode(0);
            }
        });
        btnLight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                setThemeMode(1);
            }
        });
        btnDark.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                setThemeMode(2);
            }
        });

        setupAccentSwatches();

        // Cloud Sync actions
        Button btnSignIn = findViewById(R.id.btnSettingsSignIn);
        View btnSyncNow = findViewById(R.id.btnSettingsSyncNow);
        View btnSwitch = findViewById(R.id.btnSettingsSwitchAccount);
        View btnSignOut = findViewById(R.id.btnSettingsSignOut);

        btnSignIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                promptAccountSelection();
            }
        });

        btnSyncNow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                triggerManualSync();
            }
        });

        btnSwitch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                promptAccountSelection();
            }
        });

        btnSignOut.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                syncEngine.signOut();
                Toast.makeText(SettingsActivity.this, "Signed out", Toast.LENGTH_SHORT).show();
                updateAccountUi();
            }
        });

        // General tools
        View btnTestNotification = findViewById(R.id.btnSettingsTestNotification);
        if (btnTestNotification != null) {
            btnTestNotification.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
                            return;
                        }
                    }
                    List<DatabaseHelper.HabitItem> habits = dbHelper.getAllHabits(null);
                    DatabaseHelper.HabitItem targetHabit = (habits != null && !habits.isEmpty()) ? habits.get(0) : null;
                    if (targetHabit == null) {
                        targetHabit = new DatabaseHelper.HabitItem();
                        targetHabit.uuid = "demo-preview-uuid";
                        targetHabit.title = "Daily Focus Ritual";
                        targetHabit.description = "Time to complete your habit today.";
                        targetHabit.currentStreak = 7;
                        targetHabit.reminderEnabled = true;
                    }
                    HabitReminderReceiver.showNotification(SettingsActivity.this, targetHabit);
                    Toast.makeText(SettingsActivity.this, "Test reminder sent", Toast.LENGTH_SHORT).show();
                }
            });
        }

        View tvWebLink = findViewById(R.id.tvSettingsWebLink);
        if (tvWebLink != null) {
            tvWebLink.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    try {
                        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://apps.kimrosil.com/kr-habit/"));
                        startActivity(browserIntent);
                    } catch (Exception ignored) {
                    }
                }
            });
        }
    }

    private void stylePastelBadge(View badgeView, ImageView iconView, String pastelHex) {
        if (badgeView == null) return;
        float density = getResources().getDisplayMetrics().density;
        int displayColor = HabitColors.resolveDisplayColor(this, pastelHex);
        int textColor = HabitColors.resolveTextColor(this, pastelHex);
        boolean dark = HabitColors.isNightMode(this);

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(9f * density);
        gd.setColor(Color.argb(dark ? 36 : 44, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor)));
        badgeView.setBackground(gd);

        if (iconView != null) {
            iconView.setImageTintList(ColorStateList.valueOf(textColor));
        }
    }

    private void updateAccountUi() {
        if (syncEngine.isSignedIn()) {
            layoutSignedInActions.setVisibility(View.VISIBLE);
            layoutSignedOutActions.setVisibility(View.GONE);
            tvUserName.setText(syncEngine.getUserName());
            tvUserEmail.setText(syncEngine.getUserEmail());
            String name = syncEngine.getUserName();
            if (name != null && !name.isEmpty()) {
                tvAvatar.setText(String.valueOf(name.charAt(0)).toUpperCase(Locale.US));
                tvAvatar.setVisibility(View.VISIBLE);
                if (ivAvatarIcon != null) ivAvatarIcon.setVisibility(View.GONE);
            }
            tvSyncStatus.setText("Synced · " + syncEngine.getLastSyncTimeFormatted());
            viewSyncDot.setBackground(HabitColors.createDotDrawable(getColor(R.color.sync_online)));

            ProfileImageHelper.loadProfileImage(this, syncEngine.getUserEmail(), ivAvatar, true, new ProfileImageHelper.ImageCallback() {
                @Override
                public void onLoaded(Bitmap bitmap) {
                    if (ivAvatar != null) ivAvatar.setVisibility(View.VISIBLE);
                    if (tvAvatar != null) tvAvatar.setVisibility(View.GONE);
                    if (ivAvatarIcon != null) ivAvatarIcon.setVisibility(View.GONE);
                }
            });
        } else {
            layoutSignedInActions.setVisibility(View.GONE);
            layoutSignedOutActions.setVisibility(View.VISIBLE);
            tvUserName.setText("Local Profile");
            tvUserEmail.setText("Sign in to back up habits across devices");
            if (ivAvatarIcon != null) ivAvatarIcon.setVisibility(View.VISIBLE);
            if (tvAvatar != null) tvAvatar.setVisibility(View.GONE);
            if (ivAvatar != null) ivAvatar.setVisibility(View.GONE);
            tvSyncStatus.setText("Local storage only");
            viewSyncDot.setBackground(HabitColors.createDotDrawable(getColor(R.color.sync_offline)));
        }
    }

    private void triggerManualSync() {
        if (!syncEngine.isSignedIn()) return;
        tvSyncStatus.setText("Syncing…");
        viewSyncDot.setBackground(HabitColors.createDotDrawable(getColor(R.color.sync_pending)));

        syncEngine.syncWithFirestore(new FirebaseSyncEngine.SyncCallback() {
            @Override
            public void onSyncStarted() {
                tvSyncStatus.setText("Syncing…");
                viewSyncDot.setBackground(HabitColors.createDotDrawable(getColor(R.color.sync_pending)));
            }

            @Override
            public void onSyncSuccess(int habitsSynced, int logsSynced, String message) {
                tvSyncStatus.setText("Synced · " + syncEngine.getLastSyncTimeFormatted());
                viewSyncDot.setBackground(HabitColors.createDotDrawable(getColor(R.color.sync_online)));
                Toast.makeText(SettingsActivity.this, "Habits synced", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onSyncError(String error) {
                tvSyncStatus.setText("Offline · Local storage active");
                viewSyncDot.setBackground(HabitColors.createDotDrawable(getColor(R.color.sync_offline)));
                Toast.makeText(SettingsActivity.this, "Sync unavailable offline", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void promptAccountSelection() {
        try {
            Intent intent = AccountManager.newChooseAccountIntent(
                    null,
                    null,
                    new String[]{"com.google"},
                    null,
                    null,
                    null,
                    null
            );
            startActivityForResult(intent, REQ_CODE_ACCOUNT_PICKER);
        } catch (Exception e) {
            Toast.makeText(this, "No Google account picker available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CODE_ACCOUNT_PICKER && resultCode == RESULT_OK && data != null) {
            String accountName = data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
            if (accountName != null && !accountName.trim().isEmpty()) {
                syncEngine.signInWithEmail(accountName.trim());
                Toast.makeText(this, "Connected: " + accountName.trim(), Toast.LENGTH_SHORT).show();
                updateAccountUi();
                triggerManualSync();
            }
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
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                        if (!id.equals(accentScheme)) {
                            accentScheme = id;
                            AccentPalette.saveScheme(SettingsActivity.this, id);
                            recreate();
                            overridePendingTransition(0, 0);
                        }
                    }
                });
            }
        }
    }

    private void setThemeMode(int mode) {
        if (themeMode != mode) {
            themeMode = mode;
            SharedPreferences sp = getSharedPreferences("kr_habit_theme", Context.MODE_PRIVATE);
            sp.edit().putInt("theme_mode", themeMode).apply();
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
        } catch (Throwable ignored) {
        }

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

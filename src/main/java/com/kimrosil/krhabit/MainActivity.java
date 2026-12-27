package com.kimrosil.krhabit;

import android.Manifest;
import android.accounts.AccountManager;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private DatabaseHelper dbHelper;
    private FirebaseSyncEngine syncEngine;
    private int themeMode = 0; // 0 = Auto, 1 = Light, 2 = Dark
    private String accentScheme = AccentPalette.MATCHA;

    private View viewSyncDot;
    private TextView tvSyncIndicator;
    private RingProgressView ringProgressView;
    private TextView tvDailyProgressValue;
    private TextView tvSummaryHeadline;
    private TextView tvSummarySubtitle;
    private WeekRhythmView weekRhythmView;
    private View layoutListHeader;
    private TextView tvRemainingStatus;
    private ReorderableLinearLayout habitListContainer;
    private LinearLayout layoutEmptyState;
    private PullToRefreshLayout pullToRefreshLayout;
    private View btnAccount;
    private ImageView ivTopBarAvatarPlaceholder;
    private ImageView ivTopBarAvatar;

    private String lastSyncLabel = "Local";
    private int lastSyncDotColorRes = R.color.sync_offline;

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
        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);
        syncEngine = new FirebaseSyncEngine(this, dbHelper);

        initViews();
        ReminderManager.createNotificationChannel(this);
        ReminderManager.rescheduleAllReminders(this);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        refreshDashboard();
        triggerAutoSync();

        SharedPreferences runPrefs = getSharedPreferences("kr_habit_meta", Context.MODE_PRIVATE);
        boolean firstRunDone = runPrefs.getBoolean("first_run_done", false);
        if (!firstRunDone && !syncEngine.isSignedIn()) {
            runPrefs.edit().putBoolean("first_run_done", true).apply();
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        promptAccountSelection();
                    }
                }
            }, 400);
        }
    }

    private static final int REQ_CODE_ACCOUNT_PICKER = 1001;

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
            showCloudSyncDialog();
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
                triggerAutoSync();
                refreshDashboard();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        SharedPreferences sp = getSharedPreferences("kr_habit_theme", Context.MODE_PRIVATE);
        int savedMode = sp.getInt("theme_mode", 0);
        String savedAccent = AccentPalette.getSavedScheme(this);
        if (savedMode != themeMode || !savedAccent.equals(accentScheme)) {
            recreate();
            return;
        }
        refreshDashboard();
        triggerAutoSync();
    }

    private String getFormattedHeaderDate() {
        return new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date());
    }

    private void updateHeaderSubtitle(String statusLabel, int dotColorRes) {
        lastSyncLabel = statusLabel;
        lastSyncDotColorRes = dotColorRes;
        if (tvSyncIndicator != null) {
            tvSyncIndicator.setText(getFormattedHeaderDate() + " · " + statusLabel);
            tvSyncIndicator.setTextColor(getColor(R.color.text_secondary));
        }
        if (viewSyncDot != null) {
            viewSyncDot.setBackground(HabitColors.createDotDrawable(getColor(dotColorRes)));
        }
    }

    private void triggerAutoSync() {
        triggerAutoSync(null);
    }

    private void triggerAutoSync(final Runnable onComplete) {
        if (!syncEngine.isSignedIn()) {
            updateHeaderSubtitle("Local", R.color.sync_offline);
            refreshDashboard();
            if (onComplete != null) {
                new Handler(Looper.getMainLooper()).postDelayed(onComplete, 300);
            }
            return;
        }

        updateHeaderSubtitle("Syncing…", R.color.sync_pending);

        syncEngine.syncWithFirestore(new FirebaseSyncEngine.SyncCallback() {
            @Override
            public void onSyncStarted() {
                updateHeaderSubtitle("Syncing…", R.color.sync_pending);
            }

            @Override
            public void onSyncSuccess(int habitsSynced, int logsSynced, String message) {
                updateHeaderSubtitle("Synced", R.color.sync_online);
                refreshDashboard();
                if (onComplete != null) {
                    onComplete.run();
                }
            }

            @Override
            public void onSyncError(String error) {
                updateHeaderSubtitle("Offline", R.color.sync_offline);
                refreshDashboard();
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        });
    }

    private void initViews() {
        viewSyncDot = findViewById(R.id.viewSyncDot);
        tvSyncIndicator = findViewById(R.id.tvSyncIndicator);
        ringProgressView = findViewById(R.id.ringProgressView);
        tvDailyProgressValue = findViewById(R.id.tvDailyProgressValue);
        tvSummaryHeadline = findViewById(R.id.tvSummaryHeadline);
        tvSummarySubtitle = findViewById(R.id.tvSummarySubtitle);
        weekRhythmView = findViewById(R.id.weekRhythmView);
        layoutListHeader = findViewById(R.id.layoutListHeader);
        tvRemainingStatus = findViewById(R.id.tvRemainingStatus);
        habitListContainer = findViewById(R.id.habitListContainer);
        if (habitListContainer != null) {
            habitListContainer.setOnOrderChangedListener(new ReorderableLinearLayout.OnOrderChangedListener() {
                @Override
                public void onOrderChanged(List<String> reorderedUuids) {
                    long now = System.currentTimeMillis();
                    dbHelper.updateHabitPositions(reorderedUuids);
                    syncEngine.markOrderNeedsSync(now);
                    triggerAutoSync();
                }
            });
        }
        layoutEmptyState = findViewById(R.id.layoutEmptyState);

        Button btnEmptyCreate = findViewById(R.id.btnEmptyCreateHabit);
        if (btnEmptyCreate != null) {
            btnEmptyCreate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    showAddHabitDialog();
                }
            });
        }

        pullToRefreshLayout = findViewById(R.id.pullToRefreshLayout);
        if (pullToRefreshLayout != null) {
            pullToRefreshLayout.setOnRefreshListener(new PullToRefreshLayout.OnRefreshListener() {
                @Override
                public void onRefresh() {
                    triggerAutoSync(new Runnable() {
                        @Override
                        public void run() {
                            if (pullToRefreshLayout != null) {
                                pullToRefreshLayout.setRefreshing(false);
                            }
                        }
                    });
                }
            });
        }

        View layoutBrandHeader = findViewById(R.id.layoutBrandHeader);
        if (layoutBrandHeader != null) {
            layoutBrandHeader.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    showSettingsDialog();
                }
            });
        }

        btnAccount = findViewById(R.id.btnAccount);
        ivTopBarAvatarPlaceholder = findViewById(R.id.ivTopBarAvatarPlaceholder);
        ivTopBarAvatar = findViewById(R.id.ivTopBarAvatar);
        if (btnAccount != null) {
            btnAccount.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    showSettingsDialog();
                }
            });
        }

        View btnAddNewHabit = findViewById(R.id.btnAddNewHabit);
        if (btnAddNewHabit != null) {
            btnAddNewHabit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    showAddHabitDialog();
                }
            });
        }

        updateHeaderSubtitle(lastSyncLabel, lastSyncDotColorRes);
    }

    private void updateSummaryHeader(List<DatabaseHelper.HabitItem> habits) {
        int total = habits.size();
        int completedToday = 0;
        int topStreak = 0;

        float[] sevenDayRatios = new float[7];

        for (DatabaseHelper.HabitItem h : habits) {
            if (h.isCompletedToday) completedToday++;
            if (h.bestStreak > topStreak) topStreak = h.bestStreak;
            if (h.thirtyDayHistory != null && h.thirtyDayHistory.length >= 30) {
                for (int d = 0; d < 7; d++) {
                    if (h.thirtyDayHistory[23 + d]) {
                        sevenDayRatios[d] += 1f;
                    }
                }
            }
        }

        if (total > 0) {
            for (int d = 0; d < 7; d++) {
                sevenDayRatios[d] /= total;
            }
        }

        int progressPct = total > 0 ? (int) Math.round((completedToday * 100.0) / total) : 0;
        tvDailyProgressValue.setText(progressPct + "%");
        if (ringProgressView != null) {
            ringProgressView.setProgress(progressPct);
        }
        if (weekRhythmView != null) {
            weekRhythmView.setDailyRatios(sevenDayRatios);
        }

        if (total == 0) {
            tvSummaryHeadline.setText("Ready when you are");
            tvSummarySubtitle.setText("Add a habit to start your daily rhythm");
            if (layoutListHeader != null) layoutListHeader.setVisibility(View.GONE);
        } else {
            if (completedToday == total) {
                tvSummaryHeadline.setText("All " + total + " done today");
            } else {
                tvSummaryHeadline.setText(completedToday + " of " + total + " completed");
            }

            if (topStreak > 0) {
                tvSummarySubtitle.setText("Best streak · " + topStreak + (topStreak == 1 ? " day" : " days"));
            } else {
                tvSummarySubtitle.setText("Tap any ring to check in");
            }

            if (layoutListHeader != null) layoutListHeader.setVisibility(View.VISIBLE);
            if (tvRemainingStatus != null) {
                int remaining = total - completedToday;
                tvRemainingStatus.setText(remaining == 0 ? "All clear" : remaining + " remaining");
            }
        }
    }

    private void refreshDashboard() {
        // Update Header Status & Squircle Profile Photo
        if (syncEngine.isSignedIn()) {
            if ("Local".equals(lastSyncLabel)) {
                updateHeaderSubtitle("Synced", R.color.sync_online);
            } else {
                updateHeaderSubtitle(lastSyncLabel, lastSyncDotColorRes);
            }
            final String userEmail = syncEngine.getUserEmail();
            ProfileImageHelper.loadProfileImage(this, userEmail, ivTopBarAvatar, true, new ProfileImageHelper.ImageCallback() {
                @Override
                public void onLoaded(Bitmap bitmap) {
                    if (ivTopBarAvatar != null) ivTopBarAvatar.setVisibility(View.VISIBLE);
                    if (ivTopBarAvatarPlaceholder != null) ivTopBarAvatarPlaceholder.setVisibility(View.GONE);
                }
            });
        } else {
            updateHeaderSubtitle("Local", R.color.sync_offline);
            if (ivTopBarAvatar != null) ivTopBarAvatar.setVisibility(View.GONE);
            if (ivTopBarAvatarPlaceholder != null) ivTopBarAvatarPlaceholder.setVisibility(View.VISIBLE);
        }

        final List<DatabaseHelper.HabitItem> habits = dbHelper.getAllHabits(null);
        updateSummaryHeader(habits);

        habitListContainer.removeAllViews();
        if (habits.isEmpty()) {
            layoutEmptyState.setVisibility(View.VISIBLE);
        } else {
            layoutEmptyState.setVisibility(View.GONE);
            LayoutInflater inflater = LayoutInflater.from(this);

            for (final DatabaseHelper.HabitItem habit : habits) {
                final View itemView = inflater.inflate(R.layout.item_habit, habitListContainer, false);
                itemView.setTag(habit.uuid);
                bindHabitCard(itemView, habit, false);

                // Card Click -> Open Detail Activity
                itemView.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (habitListContainer.isDragging()) return;
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        Intent intent = new Intent(MainActivity.this, DetailActivity.class);
                        intent.putExtra(DetailActivity.EXTRA_HABIT_UUID, habit.uuid);
                        startActivity(intent);
                    }
                });

                // Card Long-Click -> Fluid Drag & Drop Reordering
                itemView.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        return habitListContainer.startDragForChild(v);
                    }
                });

                habitListContainer.addView(itemView);
            }
        }
    }

    private void bindHabitCard(final View itemView, final DatabaseHelper.HabitItem habit, boolean animateToggle) {
        final View viewAccentBar = itemView.findViewById(R.id.viewAccentBar);
        final TextView tvTitle = itemView.findViewById(R.id.tvHabitTitle);
        final View layoutReminderMeta = itemView.findViewById(R.id.layoutReminderMeta);
        final TextView tvReminderBadge = itemView.findViewById(R.id.tvReminderBadge);
        final View layoutStreakMeta = itemView.findViewById(R.id.layoutStreakMeta);
        final TextView tvStreakBadge = itemView.findViewById(R.id.tvStreakBadge);
        final TextView tvMetaSummary = itemView.findViewById(R.id.tvMetaSummary);
        final View btnCheckIn = itemView.findViewById(R.id.btnCheckIn);
        final View viewCheckCircle = itemView.findViewById(R.id.viewCheckCircle);
        final ImageView ivCheckIcon = itemView.findViewById(R.id.ivCheckIcon);
        final LinearLayout layoutMicroHeatmap = itemView.findViewById(R.id.layoutMicroHeatmap);

        final int displayColor = HabitColors.resolveDisplayColor(this, habit.colorHex);

        // Card surface gently settles when completed today
        int bgRes = habit.isCompletedToday ? R.drawable.card_surface_done : R.drawable.card_surface;
        int pl = itemView.getPaddingLeft();
        int pt = itemView.getPaddingTop();
        int pr = itemView.getPaddingRight();
        int pb = itemView.getPaddingBottom();
        itemView.setBackgroundResource(bgRes);
        itemView.setPadding(pl, pt, pr, pb);
        itemView.setTag(R.id.cardHabitItem, bgRes);

        viewAccentBar.setBackground(HabitColors.createAccentBarDrawable(this, displayColor));
        viewAccentBar.setAlpha(habit.isCompletedToday ? 0.50f : 1.0f);

        tvTitle.setText(habit.title);
        tvTitle.setTextColor(getColor(habit.isCompletedToday ? R.color.text_secondary : R.color.text_primary));

        if (habit.reminderEnabled) {
            layoutReminderMeta.setVisibility(View.VISIBLE);
            tvReminderBadge.setText(ReminderManager.formatReminderTime(habit.reminderHour, habit.reminderMinute));
        } else {
            layoutReminderMeta.setVisibility(View.GONE);
        }

        if (habit.currentStreak > 0) {
            layoutStreakMeta.setVisibility(View.VISIBLE);
            tvStreakBadge.setText(habit.currentStreak + "d");
        } else {
            layoutStreakMeta.setVisibility(View.GONE);
        }

        String freqText = habit.targetDaysPerWeek == 7 ? "Daily" : habit.targetDaysPerWeek + "x/wk";
        int strengthPct = (int) Math.round(habit.strengthScore * 100.0);
        String prefix = (habit.reminderEnabled || habit.currentStreak > 0) ? "·  " : "";
        if (strengthPct > 0) {
            tvMetaSummary.setText(prefix + freqText + " · " + strengthPct + "%");
        } else {
            tvMetaSummary.setText(prefix + freqText);
        }

        updateCheckInVisual(viewCheckCircle, ivCheckIcon, habit.isCompletedToday, displayColor, animateToggle);
        btnCheckIn.setContentDescription((habit.isCompletedToday ? "Undo " : "Complete ") + habit.title);

        btnCheckIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                dbHelper.toggleCheckIn(habit.uuid, DatabaseHelper.getTodayDateString());
                DatabaseHelper.HabitItem updated = dbHelper.getHabitByUuid(habit.uuid);
                if (updated != null) {
                    bindHabitCard(itemView, updated, true);
                }
                updateSummaryHeader(dbHelper.getAllHabits(null));
                triggerSilentSync();
            }
        });

        populateMicroHeatmap(layoutMicroHeatmap, habit.thirtyDayHistory, displayColor);
    }

    /**
     * Triggers background sync after a check-in without rebuilding the list view immediately.
     */
    private void triggerSilentSync() {
        if (!syncEngine.isSignedIn()) return;
        updateHeaderSubtitle("Syncing…", R.color.sync_pending);
        syncEngine.syncWithFirestore(new FirebaseSyncEngine.SyncCallback() {
            @Override
            public void onSyncStarted() {
                updateHeaderSubtitle("Syncing…", R.color.sync_pending);
            }

            @Override
            public void onSyncSuccess(int habitsSynced, int logsSynced, String message) {
                updateHeaderSubtitle("Synced", R.color.sync_online);
            }

            @Override
            public void onSyncError(String error) {
                updateHeaderSubtitle("Offline", R.color.sync_offline);
            }
        });
    }

    private void updateCheckInVisual(View circleView, ImageView checkIcon, boolean completed, int displayColor, boolean animate) {
        if (completed) {
            circleView.setBackground(HabitColors.createCheckInDoneDrawable(this, displayColor));
            checkIcon.setVisibility(View.VISIBLE);
            checkIcon.setImageTintList(ColorStateList.valueOf(HabitColors.getContrastIconColor(displayColor)));
        } else {
            circleView.setBackground(HabitColors.createCheckInPendingDrawable(this, displayColor));
            checkIcon.setVisibility(View.INVISIBLE);
        }

        if (animate) {
            circleView.animate().cancel();
            circleView.setScaleX(0.84f);
            circleView.setScaleY(0.84f);
            circleView.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(240)
                    .setInterpolator(new OvershootInterpolator(2.2f))
                    .start();
        }
    }

    private void populateMicroHeatmap(LinearLayout container, boolean[] thirtyDayHistory, int displayColor) {
        container.removeAllViews();
        int len = thirtyDayHistory != null ? thirtyDayHistory.length : 0;
        int start = Math.max(0, len - 14);
        float density = getResources().getDisplayMetrics().density;
        int tileSize = (int) (9 * density);
        int tileGap = (int) (3 * density);
        float cornerRadius = 2.5f * density;
        int inactiveColor = getColor(R.color.heatmap_0);
        int todayPendingStroke = getColor(R.color.border_strong);

        for (int i = start; i < len; i++) {
            View tile = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileSize, tileSize);
            if (i > start) {
                lp.setMarginStart(tileGap);
            }
            tile.setLayoutParams(lp);

            boolean done = thirtyDayHistory[i];
            boolean isToday = (i == len - 1);

            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(cornerRadius);
            if (done) {
                gd.setColor(displayColor);
            } else {
                gd.setColor(inactiveColor);
                if (isToday) {
                    gd.setStroke(Math.max(1, (int) (1.2f * density)), todayPendingStroke);
                }
            }
            tile.setBackground(gd);
            container.addView(tile);
        }
    }

    private void setThemeMode(int mode) {
        if (themeMode != mode) {
            themeMode = mode;
            SharedPreferences sp = getSharedPreferences("kr_habit_theme", Context.MODE_PRIVATE);
            sp.edit().putInt("theme_mode", themeMode).apply();
            recreate();
        }
    }

    private void styleCleanDialog(AlertDialog dialog) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = window.getAttributes();
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int marginPx = (int) (36 * getResources().getDisplayMetrics().density);
            lp.width = screenWidth - marginPx;
            window.setAttributes(lp);
        }
    }

    // -------------------------------------------------------------
    // Dialogs: Add Habit, Cloud Sync, Settings
    // -------------------------------------------------------------

    private void showAddHabitDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_habit, null);
        builder.setView(dialogView);
        final AlertDialog dialog = builder.create();

        final EditText etTitle = dialogView.findViewById(R.id.etHabitTitle);
        final EditText etDesc = dialogView.findViewById(R.id.etHabitDesc);
        final Switch switchReminder = dialogView.findViewById(R.id.switchReminder);
        final TextView tvReminderLabel = dialogView.findViewById(R.id.tvReminderLabel);
        final Button btnPickTime = dialogView.findViewById(R.id.btnPickReminderTime);
        final LinearLayout layoutColorPicker = dialogView.findViewById(R.id.layoutAddColorPicker);
        Button btnCancel = dialogView.findViewById(R.id.btnCancelAdd);
        Button btnSave = dialogView.findViewById(R.id.btnSaveHabit);

        final int[] reminderTime = new int[]{8, 0};
        final String[] selectedColor = new String[]{HabitColors.getColorForIndex(dbHelper.getNextHabitPosition())};

        if (layoutColorPicker != null) {
            HabitColors.populateColorPicker(MainActivity.this, layoutColorPicker, selectedColor[0], new HabitColors.OnColorSelectedListener() {
                @Override
                public void onColorSelected(String colorHex) {
                    selectedColor[0] = colorHex;
                }
            });
        }

        switchReminder.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                btnPickTime.setVisibility(isChecked ? View.VISIBLE : View.GONE);
                tvReminderLabel.setText(isChecked ? "Daily at" : "Off");
                if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
                    }
                }
            }
        });

        btnPickTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TimePickerDialog tpd = new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                        reminderTime[0] = hourOfDay;
                        reminderTime[1] = minute;
                        btnPickTime.setText(ReminderManager.formatReminderTime(hourOfDay, minute));
                    }
                }, reminderTime[0], reminderTime[1], false);
                tpd.show();
            }
        });

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                String title = etTitle.getText().toString().trim();
                String desc = etDesc.getText().toString().trim();
                boolean reminderOn = switchReminder.isChecked();

                if (title.isEmpty()) {
                    etTitle.setError("Please enter a habit name");
                    return;
                }

                dbHelper.addHabit(title, desc, 7, reminderOn, reminderTime[0], reminderTime[1], selectedColor[0]);
                if (reminderOn) {
                    ReminderManager.rescheduleAllReminders(MainActivity.this);
                }
                dialog.dismiss();
                refreshDashboard();
                triggerAutoSync();
                Toast.makeText(MainActivity.this, "Habit created", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
        styleCleanDialog(dialog);
    }

    private void showCloudSyncDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_cloud_sync, null);
        builder.setView(dialogView);
        final AlertDialog dialog = builder.create();

        final TextView tvUserName = dialogView.findViewById(R.id.tvUserName);
        final TextView tvUserEmail = dialogView.findViewById(R.id.tvUserEmail);
        final ImageView ivUserAvatarIcon = dialogView.findViewById(R.id.ivUserAvatarIcon);
        final TextView tvUserAvatar = dialogView.findViewById(R.id.tvUserAvatar);
        final ImageView ivUserAvatar = dialogView.findViewById(R.id.ivUserAvatar);
        final TextView tvSyncStatus = dialogView.findViewById(R.id.tvSyncStatusDetails);
        final View layoutSignedOut = dialogView.findViewById(R.id.layoutSignedOutActions);
        final View layoutSignedIn = dialogView.findViewById(R.id.layoutSignedInActions);
        final Button btnPickDevice = dialogView.findViewById(R.id.btnPickGoogleAccountDevice);
        final EditText etEmail = dialogView.findViewById(R.id.etGoogleAccountEmail);
        final Button btnConnectManual = dialogView.findViewById(R.id.btnConnectManualEmail);
        final Button btnSwitch = dialogView.findViewById(R.id.btnSwitchGoogleAccount);
        final Button btnSignOut = dialogView.findViewById(R.id.btnGoogleSignOut);
        View btnClose = dialogView.findViewById(R.id.btnCloseSyncDialog);

        final Runnable updateUi = new Runnable() {
            @Override
            public void run() {
                if (syncEngine.isSignedIn()) {
                    layoutSignedOut.setVisibility(View.GONE);
                    layoutSignedIn.setVisibility(View.VISIBLE);
                    tvUserName.setText(syncEngine.getUserName());
                    tvUserEmail.setText(syncEngine.getUserEmail());
                    String name = syncEngine.getUserName();
                    if (name != null && !name.isEmpty()) {
                        tvUserAvatar.setText(String.valueOf(name.charAt(0)).toUpperCase(Locale.US));
                        tvUserAvatar.setVisibility(View.VISIBLE);
                        if (ivUserAvatarIcon != null) ivUserAvatarIcon.setVisibility(View.GONE);
                    }
                    tvSyncStatus.setText("Cloud sync active · Last synced " + syncEngine.getLastSyncTimeFormatted());

                    ProfileImageHelper.loadProfileImage(MainActivity.this, syncEngine.getUserEmail(), ivUserAvatar, true, new ProfileImageHelper.ImageCallback() {
                        @Override
                        public void onLoaded(Bitmap bitmap) {
                            if (ivUserAvatar != null) ivUserAvatar.setVisibility(View.VISIBLE);
                            if (tvUserAvatar != null) tvUserAvatar.setVisibility(View.GONE);
                            if (ivUserAvatarIcon != null) ivUserAvatarIcon.setVisibility(View.GONE);
                        }
                    });
                } else {
                    layoutSignedOut.setVisibility(View.VISIBLE);
                    layoutSignedIn.setVisibility(View.GONE);
                    tvUserName.setText("Not Signed In");
                    tvUserEmail.setText("Sync habits across your devices");
                    if (ivUserAvatarIcon != null) ivUserAvatarIcon.setVisibility(View.VISIBLE);
                    if (tvUserAvatar != null) tvUserAvatar.setVisibility(View.GONE);
                    if (ivUserAvatar != null) ivUserAvatar.setVisibility(View.GONE);
                    tvSyncStatus.setText("Local storage only");
                }
            }
        };

        updateUi.run();

        btnPickDevice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                dialog.dismiss();
                promptAccountSelection();
            }
        });

        btnConnectManual.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                String email = etEmail.getText().toString().trim();
                if (email.isEmpty()) {
                    email = "eliakimrosilarts@gmail.com";
                }
                syncEngine.signInWithEmail(email);
                Toast.makeText(MainActivity.this, "Connected: " + email, Toast.LENGTH_SHORT).show();
                triggerAutoSync();
                updateUi.run();
                refreshDashboard();
            }
        });

        btnSwitch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                dialog.dismiss();
                promptAccountSelection();
            }
        });

        btnSignOut.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                syncEngine.signOut();
                Toast.makeText(MainActivity.this, "Signed out", Toast.LENGTH_SHORT).show();
                updateUi.run();
                refreshDashboard();
            }
        });

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        dialog.show();
        styleCleanDialog(dialog);
    }

    private void openSettingsScreen() {
        Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
        startActivity(intent);
    }

    private void showSettingsDialog() {
        openSettingsScreen();
    }
}

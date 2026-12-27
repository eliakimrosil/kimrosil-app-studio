package com.kimrosil.krhabit;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.util.Set;

public class DetailActivity extends Activity {

    public static final String EXTRA_HABIT_UUID = "extra_habit_uuid";

    private DatabaseHelper dbHelper;
    private String habitUuid;
    private int themeMode = 0; // 0 = Auto, 1 = Light, 2 = Dark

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
        AccentPalette.applyOverlay(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        dbHelper = new DatabaseHelper(this);
        habitUuid = getIntent().getStringExtra(EXTRA_HABIT_UUID);

        if (habitUuid == null) {
            Toast.makeText(this, "Habit not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        loadHabitData();
    }

    private void initViews() {
        View btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                finish();
            }
        });

        View btnEdit = findViewById(R.id.btnEditHabit);
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                showEditHabitDialog();
            }
        });

        View btnDelete = findViewById(R.id.btnDeleteHabit);
        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                confirmDelete();
            }
        });
    }

    private void loadHabitData() {
        final DatabaseHelper.HabitItem item = dbHelper.getHabitByUuid(habitUuid);
        if (item == null) {
            finish();
            return;
        }

        View viewColorDot = findViewById(R.id.viewDetailColorDot);
        TextView tvTitle = findViewById(R.id.tvDetailTitle);
        TextView tvCategory = findViewById(R.id.tvDetailCategory);
        View btnTodayToggle = findViewById(R.id.btnDetailTodayToggle);
        ImageView ivTodayCheck = findViewById(R.id.ivDetailTodayCheck);
        TextView tvTodayToggle = findViewById(R.id.tvDetailTodayToggle);

        TextView tvStrength = findViewById(R.id.tvDetailStrength);
        TextView tvCurrentStreak = findViewById(R.id.tvDetailCurrentStreak);
        TextView tvBestStreak = findViewById(R.id.tvDetailBestStreak);
        TextView tvTotalCompletions = findViewById(R.id.tvDetailTotalCompletions);
        TextView tvPeriodCount = findViewById(R.id.tvHeatmapPeriodCount);
        TextView tvNotes = findViewById(R.id.tvDetailNotes);
        View viewLegendEmpty = findViewById(R.id.viewLegendEmpty);
        View viewLegendDone = findViewById(R.id.viewLegendDone);
        HeatmapGridView heatmapView = findViewById(R.id.heatmapView);

        final int displayColor = HabitColors.resolveDisplayColor(this, item.colorHex);
        final int readableTextColor = HabitColors.resolveTextColor(this, item.colorHex);
        if (viewColorDot != null) {
            viewColorDot.setBackground(HabitColors.createDotDrawable(displayColor));
        }

        tvTitle.setText(item.title);
        String freqText = item.targetDaysPerWeek == 7 ? "Daily" : item.targetDaysPerWeek + "x / week";
        if (item.reminderEnabled) {
            tvCategory.setText(freqText + " · Reminder " + ReminderManager.formatReminderTime(item.reminderHour, item.reminderMinute));
        } else {
            tvCategory.setText(freqText);
        }

        // Quick Today Toggle Bar
        if (item.isCompletedToday) {
            btnTodayToggle.setBackground(HabitColors.createRoundedOutlineDrawable(this, displayColor, 12f));
            tvTodayToggle.setText("Completed Today");
            tvTodayToggle.setTextColor(readableTextColor);
            ivTodayCheck.setVisibility(View.VISIBLE);
            ivTodayCheck.setImageTintList(ColorStateList.valueOf(readableTextColor));
        } else {
            btnTodayToggle.setBackground(HabitColors.createRoundedAccentDrawable(this, displayColor, 12f));
            int contrastInk = HabitColors.getContrastIconColor(displayColor);
            tvTodayToggle.setText("Mark Today Done");
            tvTodayToggle.setTextColor(contrastInk);
            ivTodayCheck.setVisibility(View.VISIBLE);
            ivTodayCheck.setImageTintList(ColorStateList.valueOf(contrastInk));
        }

        btnTodayToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                dbHelper.toggleCheckIn(habitUuid, DatabaseHelper.getTodayDateString());
                loadHabitData();
                syncIfSignedIn();
            }
        });

        // Metrics
        tvStrength.setText(HabitMath.formatStrength(item.strengthScore));
        tvStrength.setTextColor(readableTextColor);
        tvCurrentStreak.setText(item.currentStreak + "d");
        tvBestStreak.setText(item.bestStreak + "d");
        if (tvTotalCompletions != null) {
            tvTotalCompletions.setText(item.totalCompletions + (item.totalCompletions == 1 ? " day" : " days"));
        }

        if (item.description != null && !item.description.trim().isEmpty()) {
            tvNotes.setText(item.description);
        } else {
            tvNotes.setText("No notes added yet. Tap edit to add a routine cue.");
        }

        // Calendar Heatmap + Interactive Backfill
        Set<String> completedDates = dbHelper.getCompletedDatesSet(habitUuid);
        heatmapView.setAccentColor(displayColor);
        heatmapView.setCompletedDates(completedDates);
        heatmapView.setOnDayToggleListener(new HeatmapGridView.OnDayToggleListener() {
            @Override
            public void onDayToggled(String dateStr) {
                dbHelper.toggleCheckIn(habitUuid, dateStr);
                loadHabitData();
                syncIfSignedIn();
            }
        });

        if (tvPeriodCount != null) {
            tvPeriodCount.setText(heatmapView.countVisibleCompletions() + " / " + heatmapView.countVisibleActiveDays() + " days");
        }

        float density = getResources().getDisplayMetrics().density;
        if (viewLegendEmpty != null) {
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(2.5f * density);
            gd.setColor(getColor(R.color.heatmap_0));
            viewLegendEmpty.setBackground(gd);
        }
        if (viewLegendDone != null) {
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(2.5f * density);
            gd.setColor(displayColor);
            viewLegendDone.setBackground(gd);
        }

        // Reminder Controls
        final Switch switchReminder = findViewById(R.id.switchDetailReminder);
        final TextView tvReminderStatus = findViewById(R.id.tvDetailReminderStatus);
        final Button btnPickTime = findViewById(R.id.btnDetailPickTime);

        if (switchReminder != null) {
            switchReminder.setOnCheckedChangeListener(null);
            switchReminder.setChecked(item.reminderEnabled);
            btnPickTime.setVisibility(item.reminderEnabled ? View.VISIBLE : View.GONE);
            btnPickTime.setText(ReminderManager.formatReminderTime(item.reminderHour, item.reminderMinute));
            tvReminderStatus.setText(item.reminderEnabled ? "Scheduled daily" : "Off");

            switchReminder.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
                        }
                    }
                    item.reminderEnabled = isChecked;
                    dbHelper.updateReminder(habitUuid, isChecked, item.reminderHour, item.reminderMinute);
                    if (isChecked) {
                        ReminderManager.scheduleReminder(DetailActivity.this, item);
                    } else {
                        ReminderManager.cancelReminder(DetailActivity.this, habitUuid);
                    }
                    loadHabitData();
                    syncIfSignedIn();
                }
            });

            btnPickTime.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new TimePickerDialog(DetailActivity.this, new TimePickerDialog.OnTimeSetListener() {
                        @Override
                        public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                            item.reminderHour = hourOfDay;
                            item.reminderMinute = minute;
                            item.reminderEnabled = true;
                            dbHelper.updateReminder(habitUuid, true, hourOfDay, minute);
                            ReminderManager.scheduleReminder(DetailActivity.this, item);
                            loadHabitData();
                            syncIfSignedIn();
                        }
                    }, item.reminderHour, item.reminderMinute, false).show();
                }
            });
        }
    }

    private void syncIfSignedIn() {
        FirebaseSyncEngine syncEngine = new FirebaseSyncEngine(DetailActivity.this, dbHelper);
        if (syncEngine.isSignedIn()) {
            syncEngine.syncWithFirestore(null);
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

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Habit")
                .setMessage("Remove this habit and all of its check-in history? This cannot be undone.")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dbHelper.deleteHabit(habitUuid);
                        Toast.makeText(DetailActivity.this, "Habit deleted", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEditHabitDialog() {
        final DatabaseHelper.HabitItem item = dbHelper.getHabitByUuid(habitUuid);
        if (item == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_habit, null);
        builder.setView(dialogView);
        final AlertDialog dialog = builder.create();

        final EditText etTitle = dialogView.findViewById(R.id.etEditHabitTitle);
        final EditText etDesc = dialogView.findViewById(R.id.etEditHabitDesc);
        final Switch switchReminder = dialogView.findViewById(R.id.switchEditReminder);
        final TextView tvReminderLabel = dialogView.findViewById(R.id.tvEditReminderLabel);
        final Button btnPickTime = dialogView.findViewById(R.id.btnEditPickReminderTime);
        final LinearLayout layoutColorPicker = dialogView.findViewById(R.id.layoutEditColorPicker);
        Button btnCancel = dialogView.findViewById(R.id.btnCancelEdit);
        Button btnSave = dialogView.findViewById(R.id.btnSaveEditHabit);

        final String[] selectedColor = new String[]{item.colorHex};
        if (layoutColorPicker != null) {
            HabitColors.populateColorPicker(DetailActivity.this, layoutColorPicker, selectedColor[0], new HabitColors.OnColorSelectedListener() {
                @Override
                public void onColorSelected(String colorHex) {
                    selectedColor[0] = colorHex;
                }
            });
        }

        etTitle.setText(item.title);
        etTitle.setSelection(item.title.length());
        if (item.description != null) {
            etDesc.setText(item.description);
        }

        final int[] reminderTime = new int[]{item.reminderHour, item.reminderMinute};
        switchReminder.setChecked(item.reminderEnabled);
        btnPickTime.setVisibility(item.reminderEnabled ? View.VISIBLE : View.GONE);
        btnPickTime.setText(ReminderManager.formatReminderTime(reminderTime[0], reminderTime[1]));
        tvReminderLabel.setText(item.reminderEnabled ? "Daily at" : "Off");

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
                new TimePickerDialog(DetailActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                        reminderTime[0] = hourOfDay;
                        reminderTime[1] = minute;
                        btnPickTime.setText(ReminderManager.formatReminderTime(hourOfDay, minute));
                    }
                }, reminderTime[0], reminderTime[1], false).show();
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
                String newTitle = etTitle.getText().toString().trim();
                String newDesc = etDesc.getText().toString().trim();
                boolean reminderOn = switchReminder.isChecked();

                if (newTitle.isEmpty()) {
                    etTitle.setError("Please enter a habit name");
                    return;
                }

                dbHelper.updateHabit(habitUuid, newTitle, newDesc, item.targetDaysPerWeek, reminderOn, reminderTime[0], reminderTime[1], selectedColor[0]);
                item.colorHex = selectedColor[0];
                if (reminderOn) {
                    item.reminderEnabled = true;
                    item.reminderHour = reminderTime[0];
                    item.reminderMinute = reminderTime[1];
                    ReminderManager.scheduleReminder(DetailActivity.this, item);
                } else {
                    item.reminderEnabled = false;
                    ReminderManager.cancelReminder(DetailActivity.this, habitUuid);
                }

                dialog.dismiss();
                loadHabitData();
                Toast.makeText(DetailActivity.this, "Habit updated", Toast.LENGTH_SHORT).show();
                syncIfSignedIn();
            }
        });

        dialog.show();
        styleCleanDialog(dialog);
    }
}

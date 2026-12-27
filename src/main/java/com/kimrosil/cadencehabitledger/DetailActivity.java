package com.kimrosil.cadencehabitledger;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class DetailActivity extends Activity {

    private static final String PREFS_NAME = "cadence-habit-ledger_prefs";
    private static final String PREF_THEME_MODE = "pref_theme_mode";

    private DatabaseHelper dbHelper;
    private long habitId = -1;
    private DatabaseHelper.HabitItem currentItem;

    private Button btnUpNavigation;
    private EditText etDetailTitle;
    private Spinner spinnerDetailCategory;
    private Button btnSaveMetadata;

    private HeatmapGridView heatmapView;
    private TextView tvTotalCompletions;
    private TextView tvCurrentStreak;
    private TextView tvLongestStreak;

    private Button btnForceCheckIn;
    private Button btnDeleteHabit;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int themeMode = prefs.getInt(PREF_THEME_MODE, 0);
        int nightMode = Configuration.UI_MODE_NIGHT_NO;

        if (themeMode == 0) {
            int systemNight = 0;
            try {
                systemNight = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
            } catch (Exception ignored) {
            }
            if (systemNight == 2) {
                nightMode = Configuration.UI_MODE_NIGHT_YES;
            } else {
                int currentNight = newBase.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                nightMode = (currentNight == Configuration.UI_MODE_NIGHT_YES) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            }
        } else if (themeMode == 2) {
            nightMode = Configuration.UI_MODE_NIGHT_YES;
        } else {
            nightMode = Configuration.UI_MODE_NIGHT_NO;
        }

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightMode;
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        dbHelper = new DatabaseHelper(this);
        habitId = getIntent().getLongExtra("EXTRA_HABIT_ID", -1);

        if (habitId == -1) {
            Toast.makeText(this, "Habit record not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        configureStatusBar();
        setupCategorySpinner();
        loadHabitData();
        setupActions();
    }

    private void initViews() {
        btnUpNavigation = findViewById(R.id.btnUpNavigation);
        etDetailTitle = findViewById(R.id.etDetailTitle);
        spinnerDetailCategory = findViewById(R.id.spinnerDetailCategory);
        btnSaveMetadata = findViewById(R.id.btnSaveMetadata);

        heatmapView = findViewById(R.id.heatmapView);
        tvTotalCompletions = findViewById(R.id.tvTotalCompletions);
        tvCurrentStreak = findViewById(R.id.tvCurrentStreak);
        tvLongestStreak = findViewById(R.id.tvLongestStreak);

        btnForceCheckIn = findViewById(R.id.btnForceCheckIn);
        btnDeleteHabit = findViewById(R.id.btnDeleteHabit);
    }

    private void configureStatusBar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController insetsController = getWindow().getInsetsController();
            if (insetsController != null) {
                boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
                if (!isNight) {
                    insetsController.setSystemBarsAppearance(
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                } else {
                    insetsController.setSystemBarsAppearance(
                            0,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                }
            }
        }
    }

    private void setupCategorySpinner() {
        String[] categories = new String[]{"Mind", "Body", "Craft", "Focus"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerDetailCategory.setAdapter(adapter);
    }

    private void loadHabitData() {
        currentItem = dbHelper.getHabitById(habitId);
        if (currentItem == null) {
            Toast.makeText(this, "Unable to inspect ritual", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        etDetailTitle.setText(currentItem.title);
        String[] categories = new String[]{"Mind", "Body", "Craft", "Focus"};
        for (int i = 0; i < categories.length; i++) {
            if (categories[i].equalsIgnoreCase(currentItem.category)) {
                spinnerDetailCategory.setSelection(i);
                break;
            }
        }

        // Telemetry cards
        tvTotalCompletions.setText(String.valueOf(currentItem.totalCompletions));
        tvCurrentStreak.setText(currentItem.currentStreak + " days");
        tvLongestStreak.setText(currentItem.longestStreak + " days");

        // Heatmap
        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        heatmapView.setColors(0xFF2E7D32, isNight ? 0x22FFFFFF : 0x22000000);
        heatmapView.setHistory(currentItem.thirtyDayHistory);

        // Toggle button label
        if (currentItem.isCompletedToday) {
            btnForceCheckIn.setText("Revoke Today's Check-in");
        } else {
            btnForceCheckIn.setText("Mark Completed for Today");
        }
    }

    private void setupActions() {
        btnUpNavigation.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            finish();
        });

        btnSaveMetadata.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            saveMetadata();
        });

        btnForceCheckIn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            dbHelper.toggleHabitCheckIn(habitId, DatabaseHelper.getTodayIsoDate());
            loadHabitData();
        });

        btnDeleteHabit.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            confirmDeleteHabit();
        });
    }

    private void saveMetadata() {
        String newTitle = etDetailTitle.getText() != null ? etDetailTitle.getText().toString().trim() : "";
        if (TextUtils.isEmpty(newTitle) || newTitle.length() < 2 || newTitle.length() > 60) {
            Toast.makeText(this, "Title must be between 2 and 60 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        String newCat = spinnerDetailCategory.getSelectedItem() != null ? spinnerDetailCategory.getSelectedItem().toString() : "Mind";
        boolean success = dbHelper.updateHabit(habitId, newTitle, newCat);
        if (success) {
            Toast.makeText(this, "Ritual metadata updated", Toast.LENGTH_SHORT).show();
            loadHabitData();
        } else {
            Toast.makeText(this, "Failed to update ritual", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDeleteHabit() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Ritual")
                .setMessage("Are you sure you want to erase '" + currentItem.title + "' and its complete telemetry history?")
                .setPositiveButton("Erase", (dialog, which) -> {
                    dbHelper.deleteHabit(habitId);
                    Toast.makeText(DetailActivity.this, "Ritual deleted from ledger", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE) {
                finish();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
}
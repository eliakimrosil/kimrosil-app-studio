package com.kimrosil.cadencehabitledger;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowInsetsController;
import android.view.animation.Animation;
import android.view.animation.TranslateAnimation;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "cadence-habit-ledger_prefs";
    private static final String PREF_THEME_MODE = "pref_theme_mode"; // 0=Auto, 1=Light, 2=Dark
    private static final String PREF_IS_PRO = "is_pro_user";

    private DatabaseHelper dbHelper;
    private String selectedCategory = "All";

    // Header & Theme
    private Button btnThemeToggle;
    private TextView tvDateSubtitle;

    // Hero Completion Ring
    private LinearLayout cardHero;
    private CircularProgressRingView heroProgressRing;
    private TextView tvHeroProgressFraction;
    private TextView tvHeroPercentage;
    private TextView tvHeroMotivational;

    // Quick Add
    private EditText etHabitTitle;
    private Spinner spinnerCategory;
    private Button btnAddHabit;

    // Filter Chips
    private Button chipAll;
    private Button chipMind;
    private Button chipBody;
    private Button chipCraft;
    private Button chipFocus;

    // List & Empty state
    private LinearLayout llHabitContainer;
    private LinearLayout llEmptyState;
    private Button btnStarterMeditation;
    private Button btnStarterDeepWork;

    // Monetization
    private LinearLayout llAdContainer;
    private TextView tvAdNotice;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int themeMode = prefs.getInt(PREF_THEME_MODE, 0); // Default Auto
        int nightMode = Configuration.UI_MODE_NIGHT_NO;

        if (themeMode == 0) { // Auto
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
        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);

        initViews();
        setupThemeBar();
        setupCategorySpinner();
        setupCategoryChips();
        setupQuickAdd();
        setupStarterArchetypes();
        initMonetization();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDashboard();
    }

    private void initViews() {
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        tvDateSubtitle = findViewById(R.id.tvDateSubtitle);

        cardHero = findViewById(R.id.cardHero);
        heroProgressRing = findViewById(R.id.heroProgressRing);
        tvHeroProgressFraction = findViewById(R.id.tvHeroProgressFraction);
        tvHeroPercentage = findViewById(R.id.tvHeroPercentage);
        tvHeroMotivational = findViewById(R.id.tvHeroMotivational);

        etHabitTitle = findViewById(R.id.etHabitTitle);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        btnAddHabit = findViewById(R.id.btnAddHabit);

        chipAll = findViewById(R.id.chipAll);
        chipMind = findViewById(R.id.chipMind);
        chipBody = findViewById(R.id.chipBody);
        chipCraft = findViewById(R.id.chipCraft);
        chipFocus = findViewById(R.id.chipFocus);

        llHabitContainer = findViewById(R.id.llHabitContainer);
        llEmptyState = findViewById(R.id.llEmptyState);
        btnStarterMeditation = findViewById(R.id.btnStarterMeditation);
        btnStarterDeepWork = findViewById(R.id.btnStarterDeepWork);

        llAdContainer = findViewById(R.id.llAdContainer);
        tvAdNotice = findViewById(R.id.tvAdNotice);

        SimpleDateFormat df = new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US);
        tvDateSubtitle.setText(df.format(new Date()));
    }

    private void setupThemeBar() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int themeMode = prefs.getInt(PREF_THEME_MODE, 0);
        updateThemeToggleLabel(themeMode);

        btnThemeToggle.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            cycleThemeMode();
        });

        // Configure WindowInsetsController for Light Status Bars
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

    private void updateThemeToggleLabel(int mode) {
        if (mode == 1) {
            btnThemeToggle.setText("Light");
        } else if (mode == 2) {
            btnThemeToggle.setText("Dark");
        } else {
            btnThemeToggle.setText("Auto");
        }
    }

    private void cycleThemeMode() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int current = prefs.getInt(PREF_THEME_MODE, 0);
        int next = (current + 1) % 3;
        prefs.edit().putInt(PREF_THEME_MODE, next).apply();
        recreate();
    }

    private void setupCategorySpinner() {
        String[] categories = new String[]{"Mind", "Body", "Craft", "Focus"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(adapter);
    }

    private void setupCategoryChips() {
        View.OnClickListener chipListener = v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            int id = v.getId();
            if (id == R.id.chipAll) selectedCategory = "All";
            else if (id == R.id.chipMind) selectedCategory = "Mind";
            else if (id == R.id.chipBody) selectedCategory = "Body";
            else if (id == R.id.chipCraft) selectedCategory = "Craft";
            else if (id == R.id.chipFocus) selectedCategory = "Focus";

            updateChipStyles();
            refreshDashboard();
        };

        chipAll.setOnClickListener(chipListener);
        chipMind.setOnClickListener(chipListener);
        chipBody.setOnClickListener(chipListener);
        chipCraft.setOnClickListener(chipListener);
        chipFocus.setOnClickListener(chipListener);

        updateChipStyles();
    }

    private void updateChipStyles() {
        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int activeBg = isNight ? 0xFF8B5E3C : 0xFF5D4037;
        int inactiveBg = isNight ? 0xFF2A2826 : 0xFFE0D7CD;
        int activeText = Color.WHITE;
        int inactiveText = isNight ? 0xFFE0E0E0 : 0xFF333333;

        Button[] chips = new Button[]{chipAll, chipMind, chipBody, chipCraft, chipFocus};
        String[] tags = new String[]{"All", "Mind", "Body", "Craft", "Focus"};

        for (int i = 0; i < chips.length; i++) {
            boolean isSelected = tags[i].equalsIgnoreCase(selectedCategory);
            chips[i].setBackgroundColor(isSelected ? activeBg : inactiveBg);
            chips[i].setTextColor(isSelected ? activeText : inactiveText);
        }
    }

    private void setupQuickAdd() {
        btnAddHabit.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            commitNewHabit();
        });

        etHabitTitle.setOnEditorActionListener((v, actionId, event) -> {
            commitNewHabit();
            return true;
        });
    }

    private void commitNewHabit() {
        String title = etHabitTitle.getText() != null ? etHabitTitle.getText().toString().trim() : "";
        if (TextUtils.isEmpty(title) || title.length() < 2 || title.length() > 60) {
            shakeView(etHabitTitle);
            Toast.makeText(this, "Title must be between 2 and 60 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        String category = spinnerCategory.getSelectedItem() != null ? spinnerCategory.getSelectedItem().toString() : "Mind";
        long res = dbHelper.insertHabit(title, category);
        if (res == -2) {
            shakeView(etHabitTitle);
            Toast.makeText(this, "A ritual named '" + title + "' already exists in " + category, Toast.LENGTH_SHORT).show();
            return;
        }

        etHabitTitle.setText("");
        refreshDashboard();
        Toast.makeText(this, "Ritual inscribed into ledger", Toast.LENGTH_SHORT).show();
    }

    private void setupStarterArchetypes() {
        btnStarterMeditation.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            dbHelper.insertHabit("Morning Meditation", "Mind");
            refreshDashboard();
        });

        btnStarterDeepWork.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            dbHelper.insertHabit("Deep Work Protocol", "Focus");
            refreshDashboard();
        });
    }

    private void refreshDashboard() {
        List<DatabaseHelper.HabitItem> habits = dbHelper.getAllHabits(selectedCategory);
        List<DatabaseHelper.HabitItem> allHabits = dbHelper.getAllHabits("All");

        // Calculate Global Completion
        int total = allHabits.size();
        int completed = 0;
        for (DatabaseHelper.HabitItem h : allHabits) {
            if (h.isCompletedToday) completed++;
        }

        float progress = total > 0 ? (float) completed / total : 0f;
        int percentage = Math.round(progress * 100f);

        heroProgressRing.setProgress(progress, true);
        tvHeroProgressFraction.setText(completed + " of " + total + " completed");
        tvHeroPercentage.setText(percentage + "%");

        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        // 3-Phase State Flow (Empty, Active, Result)
        if (total == 0) {
            cardHero.setVisibility(View.GONE);
            llHabitContainer.setVisibility(View.GONE);
            llEmptyState.setVisibility(View.VISIBLE);
        } else {
            cardHero.setVisibility(View.VISIBLE);
            llEmptyState.setVisibility(View.GONE);
            llHabitContainer.setVisibility(View.VISIBLE);

            if (completed == total && total > 0) {
                // Result State (100% completion celebration)
                cardHero.setBackgroundColor(isNight ? 0xFF1B3820 : 0xFFE2EFE3);
                heroProgressRing.setRingColors(0x332E7D32, 0xFF2E7D32);
                tvHeroMotivational.setText("\"Excellence is not an act, but a habit.\" — Aristotle (All rituals completed today)");
                tvHeroMotivational.setTextColor(isNight ? 0xFFA5D6A7 : 0xFF1B5E20);
            } else {
                // Active State
                cardHero.setBackgroundColor(isNight ? 0xFF23211F : 0xFFF3ECE2);
                heroProgressRing.setRingColors(0x228B5E3C, 0xFF8B5E3C);
                tvHeroMotivational.setText("Consistency carves destiny. Check off today's rituals.");
                tvHeroMotivational.setTextColor(isNight ? 0xFFC7BDB3 : 0xFF5D4037);
            }
        }

        renderHabitList(habits);
    }

    private void renderHabitList(List<DatabaseHelper.HabitItem> habits) {
        llHabitContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        String todayIso = DatabaseHelper.getTodayIsoDate();
        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        for (DatabaseHelper.HabitItem habit : habits) {
            View itemView = inflater.inflate(R.layout.item_habit_ledger, llHabitContainer, false);

            TextView tvTitle = itemView.findViewById(R.id.tvHabitTitle);
            TextView tvCategory = itemView.findViewById(R.id.tvHabitCategory);
            TextView tvStreak = itemView.findViewById(R.id.tvHabitStreak);
            Button btnCheckIn = itemView.findViewById(R.id.btnCheckInToggle);

            tvTitle.setText(habit.title);
            tvCategory.setText(habit.category.toUpperCase(Locale.US));
            tvStreak.setText(habit.currentStreak + "d streak");

            updateItemAppearance(tvTitle, btnCheckIn, habit.isCompletedToday, isNight);

            btnCheckIn.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                boolean newStatus = dbHelper.toggleHabitCheckIn(habit.id, todayIso);
                habit.isCompletedToday = newStatus;
                updateItemAppearance(tvTitle, btnCheckIn, newStatus, isNight);
                refreshDashboard();
            });

            itemView.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                Intent intent = new Intent(MainActivity.this, DetailActivity.class);
                intent.putExtra("EXTRA_HABIT_ID", habit.id);
                startActivity(intent);
            });

            llHabitContainer.addView(itemView);
        }
    }

    private void updateItemAppearance(TextView tvTitle, Button btnCheckIn, boolean completed, boolean isNight) {
        if (completed) {
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            tvTitle.setTextColor(isNight ? 0xFF7A7570 : 0xFF8C827A);
            btnCheckIn.setText("✓");
            btnCheckIn.setBackgroundColor(0xFF2E7D32); // Emerald
            btnCheckIn.setTextColor(Color.WHITE);
        } else {
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            tvTitle.setTextColor(isNight ? 0xFFEDE6DE : 0xFF2C241E);
            btnCheckIn.setText("○");
            btnCheckIn.setBackgroundColor(isNight ? 0xFF35322F : 0xFFDACFBF);
            btnCheckIn.setTextColor(isNight ? 0xFFDDD6CF : 0xFF4A3E36);
        }
    }

    private void shakeView(View view) {
        TranslateAnimation shake = new TranslateAnimation(0, 15, 0, 0);
        shake.setDuration(350);
        shake.setInterpolator(new android.view.animation.CycleInterpolator(4));
        view.startAnimation(shake);
    }

    private void initMonetization() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean isPro = prefs.getBoolean(PREF_IS_PRO, false);
        if (isPro) {
            llAdContainer.setVisibility(View.GONE);
        } else {
            llAdContainer.setVisibility(View.VISIBLE);
            tvAdNotice.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                try {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://apps.kimrosil.com"));
                    startActivity(browserIntent);
                } catch (Exception ignored) {
                }
            });
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                if (etHabitTitle.hasFocus()) {
                    commitNewHabit();
                    return true;
                }
            } else if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                etHabitTitle.clearFocus();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        refreshDashboard();
    }
}
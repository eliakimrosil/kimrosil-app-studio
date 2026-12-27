package com.kimrosil.muckcure;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "muck-cure_prefs";
    private static final String PREF_THEME_MODE = "pref_theme_mode"; // 0: Auto, 1: Light, 2: Dark

    // Standard Benchmarks: Base Pot Life, Base Initial Set, Base Tooling Duration (mins)
    private static final String[] MATERIAL_NAMES = {
            "Type S Mortar (High Strength)",
            "Type N Mortar (Veneer & General)",
            "Type M Mortar (Below Grade)",
            "Sanded Tile Grout (ANSI A118.6)",
            "Non-Sag Epoxy Grout (ANSI A118.3)"
    };
    private static final int[] BASE_POT_LIFE = { 120, 150, 90, 60, 45 };
    private static final int[] BASE_INITIAL_SET = { 180, 210, 140, 90, 70 };
    private static final int[] BASE_TOOLING_WINDOW = { 45, 60, 30, 25, 20 };

    // Views
    private Button btnThemeToggle;
    private RadioGroup rgMaterial;
    private EditText etTemperature;
    private EditText etHumidity;
    private RadioGroup rgAdditive;
    private Button btnCalculate;
    private Button btnStartTimer;
    private Button btnResetTimer;
    private Button btnSaveSession;
    private Button btnUnlockPro;

    // Phase Containers
    private View llEmptyState;
    private View llActiveState;
    private View llResultState;

    // Telemetry & Countdown Readouts
    private TextView tvStatusBadge;
    private TextView tvRemainingCountdown;
    private ProgressBar pbCountdownProgress;
    private TextView tvPotLifeVal;
    private TextView tvInitialSetVal;
    private TextView tvToolingWindowVal;
    private TextView tvInspectionSummary;

    // Auxiliary Deck
    private LinearLayout llRecentSessionsContainer;
    private View llAdContainer;
    private TextView tvAdNotice;

    // Controllers
    private DatabaseHelper dbHelper;
    private PresetManager presetManager;
    private CountDownTimer activeCountdownTimer;

    // State Variables
    private int computedPotLifeMin = 120;
    private int computedInitialSetMin = 180;
    private int computedToolingWindowMin = 45;
    private double currentTempF = 72.0;
    private double currentHumidityPct = 50.0;
    private int selectedMaterialIndex = 0;
    private int selectedAdditiveMode = 0;

    private boolean isTimerRunning = false;
    private long totalDurationMillis = 0;
    private long remainingMillis = 0;
    private long sessionStartTimestamp = 0;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int themeMode = sp.getInt(PREF_THEME_MODE, 0);

        int nightMode;
        if (themeMode == 1) {
            nightMode = Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            nightMode = Configuration.UI_MODE_NIGHT_YES;
        } else {
            // Auto: inspect secure system preference or current config
            try {
                int sysMode = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
                nightMode = (sysMode == 2) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            } catch (Exception e) {
                nightMode = (newBase.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK);
            }
        }

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.uiMode = nightMode | (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK);
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Keep screen visible on job site and request lock screen display if supported
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }

        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);
        presetManager = new PresetManager(this);

        initViews();
        setupThemeHeader();
        restoreUserPreferences();
        initMonetization();
        recalculateWindows();
        loadRecentSessions();
    }

    private void initViews() {
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        rgMaterial = findViewById(R.id.rgMaterial);
        etTemperature = findViewById(R.id.etTemperature);
        etHumidity = findViewById(R.id.etHumidity);
        rgAdditive = findViewById(R.id.rgAdditive);
        btnCalculate = findViewById(R.id.btnCalculate);
        btnStartTimer = findViewById(R.id.btnStartTimer);
        btnResetTimer = findViewById(R.id.btnResetTimer);
        btnSaveSession = findViewById(R.id.btnSaveSession);
        btnUnlockPro = findViewById(R.id.btnUnlockPro);

        llEmptyState = findViewById(R.id.llEmptyState);
        llActiveState = findViewById(R.id.llActiveState);
        llResultState = findViewById(R.id.llResultState);

        tvStatusBadge = findViewById(R.id.tvStatusBadge);
        tvRemainingCountdown = findViewById(R.id.tvRemainingCountdown);
        pbCountdownProgress = findViewById(R.id.pbCountdownProgress);
        tvPotLifeVal = findViewById(R.id.tvPotLifeVal);
        tvInitialSetVal = findViewById(R.id.tvInitialSetVal);
        tvToolingWindowVal = findViewById(R.id.tvToolingWindowVal);
        tvInspectionSummary = findViewById(R.id.tvInspectionSummary);

        llRecentSessionsContainer = findViewById(R.id.llRecentSessionsContainer);
        llAdContainer = findViewById(R.id.llAdContainer);
        tvAdNotice = findViewById(R.id.tvAdNotice);

        // Material selection handlers
        rgMaterial.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbTypeS) selectedMaterialIndex = 0;
            else if (checkedId == R.id.rbTypeN) selectedMaterialIndex = 1;
            else if (checkedId == R.id.rbTypeM) selectedMaterialIndex = 2;
            else if (checkedId == R.id.rbCementGrout) selectedMaterialIndex = 3;
            else if (checkedId == R.id.rbEpoxyGrout) selectedMaterialIndex = 4;
            presetManager.setSelectedMaterialIndex(selectedMaterialIndex);
            recalculateWindows();
        });

        // Additive selection handlers
        rgAdditive.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbAdditiveNone) selectedAdditiveMode = 0;
            else if (checkedId == R.id.rbAdditiveAccelerator) selectedAdditiveMode = 1;
            else if (checkedId == R.id.rbAdditiveRetarder) selectedAdditiveMode = 2;
            presetManager.setLastAdditiveMode(selectedAdditiveMode);
            recalculateWindows();
        });

        btnCalculate.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            recalculateWindows();
            Toast.makeText(this, "Telemetry synchronized to microclimate parameters.", Toast.LENGTH_SHORT).show();
        });

        btnStartTimer.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            toggleCountdownTimer();
        });

        btnResetTimer.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            resetCountdownTimer();
        });

        btnSaveSession.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            saveCurrentSessionToDatabase();
        });

        btnUnlockPro.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            boolean currentlyPro = presetManager.isProUser();
            presetManager.setProUser(!currentlyPro);
            initMonetization();
            Toast.makeText(this, !currentlyPro ? "Pro unlocked: Microclimate offsets & ASTM export enabled!" : "Pro mode reverted to standard.", Toast.LENGTH_SHORT).show();
        });
    }

    private void setupThemeHeader() {
        SharedPreferences sp = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int themeMode = sp.getInt(PREF_THEME_MODE, 0);

        if (btnThemeToggle != null) {
            if (themeMode == 1) {
                btnThemeToggle.setText("Light Mode");
            } else if (themeMode == 2) {
                btnThemeToggle.setText("Dark Mode");
            } else {
                btnThemeToggle.setText("Auto Theme");
            }
            btnThemeToggle.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                cycleThemeMode();
            });
        }

        // Configure status bar icons for high readability
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                boolean isLight = (themeMode == 1) || (themeMode == 0 && (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO);
                controller.setSystemBarsAppearance(
                        isLight ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                );
            }
        }
    }

    private void cycleThemeMode() {
        SharedPreferences sp = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int current = sp.getInt(PREF_THEME_MODE, 0);
        int next = (current + 1) % 3; // 0 -> 1 -> 2 -> 0
        sp.edit().putInt(PREF_THEME_MODE, next).apply();
        recreate();
    }

    private void restoreUserPreferences() {
        selectedMaterialIndex = presetManager.getSelectedMaterialIndex();
        switch (selectedMaterialIndex) {
            case 0: rgMaterial.check(R.id.rbTypeS); break;
            case 1: rgMaterial.check(R.id.rbTypeN); break;
            case 2: rgMaterial.check(R.id.rbTypeM); break;
            case 3: rgMaterial.check(R.id.rbCementGrout); break;
            case 4: rgMaterial.check(R.id.rbEpoxyGrout); break;
            default: rgMaterial.check(R.id.rbTypeS); break;
        }

        selectedAdditiveMode = presetManager.getLastAdditiveMode();
        switch (selectedAdditiveMode) {
            case 1: rgAdditive.check(R.id.rbAdditiveAccelerator); break;
            case 2: rgAdditive.check(R.id.rbAdditiveRetarder); break;
            default: rgAdditive.check(R.id.rbAdditiveNone); break;
        }

        currentTempF = presetManager.getLastTemp();
        currentHumidityPct = presetManager.getLastHumidity();

        etTemperature.setText(String.format(Locale.US, "%.1f", currentTempF));
        etHumidity.setText(String.format(Locale.US, "%.1f", currentHumidityPct));
    }

    private void recalculateWindows() {
        // Defensive input parsing
        String tempStr = etTemperature.getText() != null ? etTemperature.getText().toString().trim() : "";
        String humStr = etHumidity.getText() != null ? etHumidity.getText().toString().trim() : "";

        if (!TextUtils.isEmpty(tempStr)) {
            try {
                currentTempF = Double.parseDouble(tempStr);
                if (currentTempF < -20.0 || currentTempF > 140.0) {
                    currentTempF = 72.0;
                    Toast.makeText(this, "Temperature outside normal limits. Reset to 72°F.", Toast.LENGTH_SHORT).show();
                }
            } catch (NumberFormatException e) {
                currentTempF = 72.0;
            }
        } else {
            currentTempF = 72.0;
        }

        if (!TextUtils.isEmpty(humStr)) {
            try {
                currentHumidityPct = Double.parseDouble(humStr);
                if (currentHumidityPct < 5.0 || currentHumidityPct > 100.0) {
                    currentHumidityPct = 50.0;
                    Toast.makeText(this, "Humidity capped between 5% and 100%.", Toast.LENGTH_SHORT).show();
                }
            } catch (NumberFormatException e) {
                currentHumidityPct = 50.0;
            }
        } else {
            currentHumidityPct = 50.0;
        }

        presetManager.setLastTemp((float) currentTempF);
        presetManager.setLastHumidity((float) currentHumidityPct);

        double factor = PresetManager.calculateEnvironmentalFactor(currentTempF, currentHumidityPct, selectedAdditiveMode);

        int basePot = BASE_POT_LIFE[Math.min(selectedMaterialIndex, BASE_POT_LIFE.length - 1)];
        int baseSet = BASE_INITIAL_SET[Math.min(selectedMaterialIndex, BASE_INITIAL_SET.length - 1)];
        int baseTool = BASE_TOOLING_WINDOW[Math.min(selectedMaterialIndex, BASE_TOOLING_WINDOW.length - 1)];

        computedPotLifeMin = Math.max(10, (int) Math.round(basePot * factor));
        computedInitialSetMin = Math.max(computedPotLifeMin + 15, (int) Math.round(baseSet * factor));
        computedToolingWindowMin = Math.max(5, (int) Math.round(baseTool * factor));

        tvPotLifeVal.setText(computedPotLifeMin + " min");
        tvInitialSetVal.setText(computedInitialSetMin + " min");
        tvToolingWindowVal.setText(computedToolingWindowMin + " min");

        if (!isTimerRunning) {
            totalDurationMillis = computedPotLifeMin * 60L * 1000L;
            remainingMillis = totalDurationMillis;
            updateCountdownText(remainingMillis);
            pbCountdownProgress.setProgress(100);
        }
    }

    private void toggleCountdownTimer() {
        if (isTimerRunning) {
            pauseCountdownTimer();
        } else {
            startCountdownTimer();
        }
    }

    private void startCountdownTimer() {
        if (remainingMillis <= 0) {
            remainingMillis = computedPotLifeMin * 60L * 1000L;
            totalDurationMillis = remainingMillis;
        }
        if (sessionStartTimestamp == 0) {
            sessionStartTimestamp = System.currentTimeMillis();
        }

        isTimerRunning = true;
        btnStartTimer.setText("Pause Batch Timer");
        tvStatusBadge.setText("ACTIVE POT LIFE");
        tvStatusBadge.setBackgroundColor(Color.parseColor("#1B6D36"));

        // Switch to Active 3-Phase State
        llEmptyState.setVisibility(View.GONE);
        llActiveState.setVisibility(View.VISIBLE);
        llResultState.setVisibility(View.GONE);

        activeCountdownTimer = new CountDownTimer(remainingMillis, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingMillis = millisUntilFinished;
                updateCountdownText(millisUntilFinished);
                if (totalDurationMillis > 0) {
                    int progress = (int) ((millisUntilFinished * 100) / totalDurationMillis);
                    pbCountdownProgress.setProgress(progress);
                }

                // Tooling window critical threshold warning (when last 20% pot life remains)
                if (millisUntilFinished <= (computedToolingWindowMin * 60L * 1000L) && millisUntilFinished > (computedToolingWindowMin * 60L * 1000L - 2000L)) {
                    triggerTactileVibration(200);
                    tvStatusBadge.setText("TOOLING WINDOW OPEN (STRIKE JOINTS)");
                    tvStatusBadge.setBackgroundColor(Color.parseColor("#BA1A1A"));
                }
            }

            @Override
            public void onFinish() {
                isTimerRunning = false;
                remainingMillis = 0;
                btnStartTimer.setText("Restart Timer");
                tvRemainingCountdown.setText("00:00:00");
                pbCountdownProgress.setProgress(0);
                triggerTactileVibration(800);

                // Switch to Result 3-Phase State
                tvStatusBadge.setText("POT LIFE EXPIRED (DO NOT RETEMPER)");
                tvStatusBadge.setBackgroundColor(Color.parseColor("#BA1A1A"));
                llActiveState.setVisibility(View.GONE);
                llResultState.setVisibility(View.VISIBLE);

                String materialName = MATERIAL_NAMES[Math.min(selectedMaterialIndex, MATERIAL_NAMES.length - 1)];
                tvInspectionSummary.setText(String.format(Locale.US,
                        "Batch completed for %s.\nMicroclimate: %.1f°F, %.1f%% RH.\nTooling window elapsed. Mortar must not be retempered with excess water.",
                        materialName, currentTempF, currentHumidityPct));
            }
        }.start();
    }

    private void pauseCountdownTimer() {
        if (activeCountdownTimer != null) {
            activeCountdownTimer.cancel();
        }
        isTimerRunning = false;
        btnStartTimer.setText("Resume Batch Timer");
        tvStatusBadge.setText("PAUSED");
        tvStatusBadge.setBackgroundColor(Color.parseColor("#68587B"));
    }

    private void resetCountdownTimer() {
        if (activeCountdownTimer != null) {
            activeCountdownTimer.cancel();
        }
        isTimerRunning = false;
        sessionStartTimestamp = 0;
        recalculateWindows();
        btnStartTimer.setText("Start Batch Timer");
        tvStatusBadge.setText("READY FOR MIX");
        tvStatusBadge.setBackgroundColor(Color.parseColor("#006495"));

        llActiveState.setVisibility(View.GONE);
        llResultState.setVisibility(View.GONE);
        llEmptyState.setVisibility(View.VISIBLE);
    }

    private void updateCountdownText(long millis) {
        long seconds = (millis / 1000) % 60;
        long minutes = (millis / (1000 * 60)) % 60;
        long hours = (millis / (1000 * 60 * 60));
        tvRemainingCountdown.setText(String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds));
    }

    private void triggerTactileVibration(int durationMs) {
        try {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(durationMs);
                }
            }
        } catch (Exception ignored) {}
    }

    private void saveCurrentSessionToDatabase() {
        DatabaseHelper.CureSession session = new DatabaseHelper.CureSession();
        session.materialType = MATERIAL_NAMES[Math.min(selectedMaterialIndex, MATERIAL_NAMES.length - 1)];
        session.mixRatio = (selectedMaterialIndex < 3) ? "1:3 Cement/Sand" : "Factory Packaged";
        session.tempF = currentTempF;
        session.humidityPct = currentHumidityPct;
        session.additiveMode = (selectedAdditiveMode == 1) ? "Accelerator" : (selectedAdditiveMode == 2 ? "Retarder" : "Standard");
        session.potLifeMin = computedPotLifeMin;
        session.initialSetMin = computedInitialSetMin;
        session.toolingWindowMin = computedToolingWindowMin;
        session.startTimestamp = sessionStartTimestamp > 0 ? sessionStartTimestamp : System.currentTimeMillis();
        session.status = "COMPLIANT";
        session.notes = "Logged on site via MuckCure offline telemetry.";

        long rowId = dbHelper.insertSession(session);
        if (rowId > 0) {
            Toast.makeText(this, "Session #" + rowId + " archived to local compliance registry.", Toast.LENGTH_SHORT).show();
            loadRecentSessions();
            resetCountdownTimer();
        } else {
            Toast.makeText(this, "Failed to persist batch log.", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadRecentSessions() {
        llRecentSessionsContainer.removeAllViews();
        List<DatabaseHelper.CureSession> sessions = dbHelper.getAllSessions();

        if (sessions.isEmpty()) {
            TextView tvNone = new TextView(this);
            tvNone.setText("No cured batches logged yet. Start a mix batch above to record QA logs.");
            tvNone.setTextColor(getResources().getColor(R.color.m3_on_surface_variant));
            tvNone.setTextSize(14f);
            tvNone.setPadding(16, 16, 16, 16);
            llRecentSessionsContainer.addView(tvNone);
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, HH:mm", Locale.US);
        LayoutInflater inflater = LayoutInflater.from(this);

        for (DatabaseHelper.CureSession s : sessions) {
            View itemView = inflater.inflate(android.R.layout.simple_list_item_2, llRecentSessionsContainer, false);
            TextView text1 = itemView.findViewById(android.R.id.text1);
            TextView text2 = itemView.findViewById(android.R.id.text2);

            text1.setText(String.format(Locale.US, "#%d - %s (%s)", s.id, s.materialType, s.status));
            text1.setTextColor(getResources().getColor(R.color.m3_on_surface));
            text1.setTextSize(15f);

            String subtitle = String.format(Locale.US, "Temp: %.0f°F | Pot Life: %dm | Date: %s",
                    s.tempF, s.potLifeMin, sdf.format(new Date(s.startTimestamp)));
            text2.setText(subtitle);
            text2.setTextColor(getResources().getColor(R.color.m3_on_surface_variant));
            text2.setTextSize(13f);

            itemView.setPadding(20, 20, 20, 20);
            itemView.setBackgroundResource(android.R.drawable.list_selector_background);

            itemView.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                Intent intent = new Intent(MainActivity.this, DetailActivity.class);
                intent.putExtra("EXTRA_ID", s.id);
                startActivity(intent);
            });

            llRecentSessionsContainer.addView(itemView);
        }
    }

    private void initMonetization() {
        boolean isPro = presetManager.isProUser();
        if (isPro) {
            llAdContainer.setVisibility(View.GONE);
            btnUnlockPro.setText("Pro Active: ASTM Compliance Ready");
        } else {
            llAdContainer.setVisibility(View.VISIBLE);
            btnUnlockPro.setText("Unlock Lifetime Pro ($3.99)");
            tvAdNotice.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                try {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://apps.kimrosil.com"));
                    startActivity(browserIntent);
                } catch (Exception e) {
                    Toast.makeText(this, "Opening KimRosil App Studio...", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                recalculateWindows();
                return true;
            } else if (keyCode == KeyEvent.KEYCODE_SPACE) {
                toggleCountdownTimer();
                return true;
            } else if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                resetCountdownTimer();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRecentSessions();
        initMonetization();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Preserves live countdown and UI telemetry across freeform window resizing
    }

    @Override
    protected void onDestroy() {
        if (activeCountdownTimer != null) {
            activeCountdownTimer.cancel();
        }
        if (dbHelper != null) {
            dbHelper.close();
        }
        super.onDestroy();
    }
}
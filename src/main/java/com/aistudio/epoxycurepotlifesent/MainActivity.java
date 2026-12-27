package com.aistudio.epoxycurepotlifesent;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "epoxy-cure-pot-life-sentinel_prefs";
    private static final String KEY_THEME_MODE = "pref_theme_mode"; // 0: Auto, 1: Light, 2: Dark
    private static final String KEY_RESIN_TYPE = "pref_resin_type";
    private static final String KEY_BASE_POT_LIFE = "pref_base_pot_life";
    private static final String KEY_BASE_TEMP = "pref_base_temp";
    private static final String KEY_BASE_MASS = "pref_base_mass";
    private static final String KEY_CURRENT_TEMP = "pref_current_temp";
    private static final String KEY_CURRENT_MASS = "pref_current_mass";
    private static final String KEY_DEPTH_MM = "pref_depth_mm";
    private static final String KEY_EXOTHERM_ALERT = "pref_exotherm_alert";
    private static final String KEY_HISTORY = "pref_cure_history";

    // Resin Types Data (0: Deep Pour, 1: Tabletop / Art, 2: Fast Cure 5-min, 3: Marine Structural)
    private static final String[] RESIN_NAMES = {
            "Deep Pour (2:1 / 3:1 Slow)",
            "Tabletop / Art Coating (1:1 Standard)",
            "Fast Cure Repair (1:1 Quick 5-Min)",
            "Marine & Structural Laminating"
    };
    private static final int[] RESIN_BASE_POT_MINS = { 180, 45, 7, 30 };
    private static final int[] RESIN_BASE_TEMPS_C = { 22, 23, 22, 21 };
    private static final int[] RESIN_BASE_MASS_G = { 500, 200, 25, 250 };
    private static final int[] RESIN_BASE_CLAMP_HRS = { 48, 16, 1, 12 };
    private static final int[] RESIN_BASE_FULL_HRS = { 96, 72, 24, 72 };

    private int selectedResinIndex = 1; // Default Tabletop
    private SharedPreferences prefs;

    // Header UI
    private Button btnThemeToggle;

    // Resin Selection UI
    private Button btnResinDeepPour, btnResinTabletop, btnResinFastCure, btnResinMarine;

    // Inputs UI
    private EditText etBasePotLife, etBaseTemp, etBaseMass;
    private SeekBar sbCurrentTemp, sbCurrentMass, sbDepthMm;
    private TextView tvTempDisplay, tvMassDisplay, tvDepthDisplay;
    private Switch swExothermAlert;

    // Calculations Display UI
    private TextView tvCalcPotLife, tvCalcClampTime, tvCalcFullCure;
    private TextView tvExothermRiskBadge, tvExothermWarningDetails;
    private View cardExothermWarning;

    // Active Pot Life Sentinel Timer UI
    private TextView tvTimerCountdown, tvTimerProgressStatus;
    private Button btnStartTimer, btnResetTimer;
    private CountDownTimer potLifeCountDown;
    private boolean isTimerRunning = false;
    private long timerRemainingMillis = 0;
    private long timerTotalMillis = 0;

    // Action & History UI
    private Button btnSaveLog, btnShareReport, btnCopySummary;
    private TextView tvHistoryLog;

    // System Feedback
    private Vibrator vibrator;
    private ToneGenerator toneGenerator;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int themeMode = sp.getInt(KEY_THEME_MODE, 0); // 0=Auto, 1=Light, 2=Dark
        int nightMode;

        if (themeMode == 1) {
            nightMode = Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            nightMode = Configuration.UI_MODE_NIGHT_YES;
        } else {
            // Auto mode: check system setting
            int sysNight = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
            nightMode = (sysNight == 2) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        }

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightMode;
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_ALARM, 85);
        } catch (Exception ignored) {}

        initViews();
        setupThemeHeader();
        setupListeners();
        loadSavedPreferences();
        recalculateSentinelMetrics();
    }

    private void initViews() {
        btnThemeToggle = findViewById(R.id.btnThemeToggle);

        btnResinDeepPour = findViewById(R.id.btnResinDeepPour);
        btnResinTabletop = findViewById(R.id.btnResinTabletop);
        btnResinFastCure = findViewById(R.id.btnResinFastCure);
        btnResinMarine = findViewById(R.id.btnResinMarine);

        etBasePotLife = findViewById(R.id.etBasePotLife);
        etBaseTemp = findViewById(R.id.etBaseTemp);
        etBaseMass = findViewById(R.id.etBaseMass);

        sbCurrentTemp = findViewById(R.id.sbCurrentTemp);
        sbCurrentMass = findViewById(R.id.sbCurrentMass);
        sbDepthMm = findViewById(R.id.sbDepthMm);

        tvTempDisplay = findViewById(R.id.tvTempDisplay);
        tvMassDisplay = findViewById(R.id.tvMassDisplay);
        tvDepthDisplay = findViewById(R.id.tvDepthDisplay);

        swExothermAlert = findViewById(R.id.swExothermAlert);

        tvCalcPotLife = findViewById(R.id.tvCalcPotLife);
        tvCalcClampTime = findViewById(R.id.tvCalcClampTime);
        tvCalcFullCure = findViewById(R.id.tvCalcFullCure);
        tvExothermRiskBadge = findViewById(R.id.tvExothermRiskBadge);
        tvExothermWarningDetails = findViewById(R.id.tvExothermWarningDetails);
        cardExothermWarning = findViewById(R.id.cardExothermWarning);

        tvTimerCountdown = findViewById(R.id.tvTimerCountdown);
        tvTimerProgressStatus = findViewById(R.id.tvTimerProgressStatus);
        btnStartTimer = findViewById(R.id.btnStartTimer);
        btnResetTimer = findViewById(R.id.btnResetTimer);

        btnSaveLog = findViewById(R.id.btnSaveLog);
        btnShareReport = findViewById(R.id.btnShareReport);
        btnCopySummary = findViewById(R.id.btnCopySummary);
        tvHistoryLog = findViewById(R.id.tvHistoryLog);
    }

    private void setupThemeHeader() {
        int themeMode = prefs.getInt(KEY_THEME_MODE, 0);
        switch (themeMode) {
            case 1:
                btnThemeToggle.setText("☀ Light");
                break;
            case 2:
                btnThemeToggle.setText("🌙 Dark");
                break;
            default:
                btnThemeToggle.setText("⚙ Auto");
                break;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                boolean isLight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                        == Configuration.UI_MODE_NIGHT_NO;
                if (isLight) {
                    controller.setSystemBarsAppearance(
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    );
                } else {
                    controller.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                }
            }
        }
    }

    private void cycleThemeMode() {
        int current = prefs.getInt(KEY_THEME_MODE, 0);
        int next = (current + 1) % 3;
        prefs.edit().putInt(KEY_THEME_MODE, next).apply();
        recreate();
    }

    private void setupListeners() {
        btnThemeToggle.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            cycleThemeMode();
        });

        btnResinDeepPour.setOnClickListener(v -> selectResinType(0));
        btnResinTabletop.setOnClickListener(v -> selectResinType(1));
        btnResinFastCure.setOnClickListener(v -> selectResinType(2));
        btnResinMarine.setOnClickListener(v -> selectResinType(3));

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int count, int after) {
                recalculateSentinelMetrics();
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        etBasePotLife.addTextChangedListener(watcher);
        etBaseTemp.addTextChangedListener(watcher);
        etBaseMass.addTextChangedListener(watcher);

        // Temp seekbar range: 10°C to 45°C (Progress 0 to 35)
        sbCurrentTemp.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int temp = 10 + progress;
                tvTempDisplay.setText(temp + " °C (" + Math.round(temp * 1.8f + 32) + " °F)");
                if (fromUser) recalculateSentinelMetrics();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Mass seekbar range: 10g to 3000g (Progress 0 to 299) * 10g
        sbCurrentMass.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int mass = 10 + (progress * 10);
                tvMassDisplay.setText(mass + " g / " + String.format(Locale.US, "%.2f kg", mass / 1000f));
                if (fromUser) recalculateSentinelMetrics();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Depth seekbar range: 1mm to 100mm (Progress 0 to 99) + 1
        sbDepthMm.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int depth = 1 + progress;
                tvDepthDisplay.setText(depth + " mm (" + String.format(Locale.US, "%.1f in", depth / 25.4f) + ")");
                if (fromUser) recalculateSentinelMetrics();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        swExothermAlert.setOnCheckedChangeListener((buttonView, isChecked) -> {
            buttonView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            saveCurrentInputsToPrefs();
        });

        btnStartTimer.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            togglePotLifeTimer();
        });

        btnResetTimer.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            resetPotLifeTimer();
        });

        btnSaveLog.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            saveCurrentCalculationToHistory();
        });

        btnShareReport.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            shareSentinelReport();
        });

        btnCopySummary.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            copySummaryToClipboard();
        });
    }

    private void selectResinType(int index) {
        selectedResinIndex = index;
        updateResinSelectionButtonsUI();

        etBasePotLife.setText(String.valueOf(RESIN_BASE_POT_MINS[index]));
        etBaseTemp.setText(String.valueOf(RESIN_BASE_TEMPS_C[index]));
        etBaseMass.setText(String.valueOf(RESIN_BASE_MASS_G[index]));

        recalculateSentinelMetrics();
        saveCurrentInputsToPrefs();
    }

    private void updateResinSelectionButtonsUI() {
        btnResinDeepPour.setAlpha(selectedResinIndex == 0 ? 1.0f : 0.65f);
        btnResinTabletop.setAlpha(selectedResinIndex == 1 ? 1.0f : 0.65f);
        btnResinFastCure.setAlpha(selectedResinIndex == 2 ? 1.0f : 0.65f);
        btnResinMarine.setAlpha(selectedResinIndex == 3 ? 1.0f : 0.65f);
    }

    private void recalculateSentinelMetrics() {
        double basePotLife = parseDoubleSafely(etBasePotLife.getText().toString(), RESIN_BASE_POT_MINS[selectedResinIndex]);
        double baseTemp = parseDoubleSafely(etBaseTemp.getText().toString(), RESIN_BASE_TEMPS_C[selectedResinIndex]);
        double baseMass = parseDoubleSafely(etBaseMass.getText().toString(), RESIN_BASE_MASS_G[selectedResinIndex]);

        int currentTemp = 10 + sbCurrentTemp.getProgress();
        int currentMass = 10 + (sbCurrentMass.getProgress() * 10);
        int pourDepthMm = 1 + sbDepthMm.getProgress();

        // Arrhenius Rule of Thumb: reaction rate doubles for every 10°C rise
        double tempDelta = currentTemp - baseTemp;
        double tempSpeedFactor = Math.pow(2.0, tempDelta / 10.0);

        // Mass Acceleration Factor: Larger bulk retains adiabatic heat (Exothermic feedback)
        // Logarithmic scaling for bulk factor: bulkFactor = 1 + log10(currentMass / baseMass) * 0.4
        double massRatio = Math.max(0.1, (double) currentMass / Math.max(1.0, baseMass));
        double massSpeedFactor = Math.max(0.5, 1.0 + (Math.log10(massRatio) * 0.5));

        // Pour Depth Factor: Thick pours have low surface-area-to-volume ratio, trapping heat
        // Thicker than 20mm accelerates exotherm drastically
        double depthFactor = 1.0;
        if (pourDepthMm > 25) {
            depthFactor = 1.0 + ((pourDepthMm - 25) * 0.015);
        } else if (pourDepthMm < 5) {
            depthFactor = 0.85; // Thin coats dissipate heat rapidly
        }

        double totalAccelerationFactor = tempSpeedFactor * massSpeedFactor * depthFactor;
        totalAccelerationFactor = Math.max(0.2, totalAccelerationFactor);

        // Adjusted pot life in minutes
        double adjustedPotLifeMinutes = basePotLife / totalAccelerationFactor;
        int roundedPotLifeMins = (int) Math.round(adjustedPotLifeMinutes);
        if (roundedPotLifeMins < 1) roundedPotLifeMins = 1;

        // Clamp & Demold Time scaling
        double baseClampHours = RESIN_BASE_CLAMP_HRS[selectedResinIndex];
        double adjustedClampHours = Math.max(0.5, baseClampHours / Math.sqrt(totalAccelerationFactor));

        // Full Chemical Cure Time (72-96h base, slow cure needs full temp)
        double baseFullHours = RESIN_BASE_FULL_HRS[selectedResinIndex];
        double adjustedFullHours = Math.max(8.0, baseFullHours / (tempSpeedFactor * 0.8 + 0.2));

        // Render Calculations
        if (roundedPotLifeMins >= 60) {
            int hrs = roundedPotLifeMins / 60;
            int mins = roundedPotLifeMins % 60;
            tvCalcPotLife.setText(String.format(Locale.US, "%d hr %d min", hrs, mins));
        } else {
            tvCalcPotLife.setText(String.format(Locale.US, "%d min", roundedPotLifeMins));
        }

        if (adjustedClampHours < 1.0) {
            tvCalcClampTime.setText(String.format(Locale.US, "%d min", (int) Math.round(adjustedClampHours * 60)));
        } else {
            tvCalcClampTime.setText(String.format(Locale.US, "%.1f hrs", adjustedClampHours));
        }

        tvCalcFullCure.setText(String.format(Locale.US, "%.0f hrs (%.1f days)", adjustedFullHours, adjustedFullHours / 24.0));

        // Exotherm Risk Evaluation
        evaluateExothermRisk(currentTemp, currentMass, pourDepthMm, totalAccelerationFactor);

        // If timer is not running, update timer starting target
        if (!isTimerRunning) {
            timerTotalMillis = roundedPotLifeMins * 60L * 1000L;
            timerRemainingMillis = timerTotalMillis;
            formatTimerDisplay(timerRemainingMillis);
        }
    }

    private void evaluateExothermRisk(int temp, int mass, int depthMm, double factor) {
        boolean highRisk = false;
        boolean moderateRisk = false;
        StringBuilder warningText = new StringBuilder();

        // Deep pour resin is designed for mass, fast cure is extremely exothermic in mass
        if (selectedResinIndex == 2 && (mass > 50 || depthMm > 10)) { // Fast Cure
            highRisk = true;
            warningText.append("CRITICAL: 5-Minute quick epoxy in high volume (>50g) will smoke, boil, and melt mixing containers rapidly!\n");
        } else if (selectedResinIndex == 1 && (mass > 400 || depthMm > 15 || temp > 28)) { // Tabletop
            highRisk = true;
            warningText.append("DANGER: Tabletop epoxy applied over 12mm thick or >400g bulk will trap runaway heat, cracking and yellowing.\n");
        } else if (selectedResinIndex == 0 && (depthMm > 75 || temp > 28)) { // Deep pour
            moderateRisk = true;
            warningText.append("CAUTION: Ambient temperature above 28°C or pours exceeding 75mm can induce thermal fracturing.\n");
        } else if (temp >= 32) {
            moderateRisk = true;
            warningText.append("Elevated ambient workshop temperature accelerates gel transition prematurely.\n");
        }

        if (highRisk) {
            cardExothermWarning.setVisibility(View.VISIBLE);
            tvExothermRiskBadge.setText("🚨 CRITICAL EXOTHERM DANGER");
            tvExothermRiskBadge.setTextColor(0xFFFF3333);
            warningText.append("Spread into shallow roller tray immediately. Do not leave unattended in mixing cup.");
            tvExothermWarningDetails.setText(warningText.toString());
        } else if (moderateRisk) {
            cardExothermWarning.setVisibility(View.VISIBLE);
            tvExothermRiskBadge.setText("⚠ MODERATE THERMAL RISK");
            tvExothermRiskBadge.setTextColor(0xFFFFB300);
            warningText.append("Monitor mixing vessel temperature and maintain good ventilation.");
            tvExothermWarningDetails.setText(warningText.toString());
        } else {
            cardExothermWarning.setVisibility(View.GONE);
        }
    }

    private void togglePotLifeTimer() {
        if (isTimerRunning) {
            // Pause Timer
            if (potLifeCountDown != null) potLifeCountDown.cancel();
            isTimerRunning = false;
            btnStartTimer.setText("Resume Sentinel Timer");
            tvTimerProgressStatus.setText("Timer Paused");
        } else {
            // Start Timer
            if (timerRemainingMillis <= 0) {
                recalculateSentinelMetrics();
            }
            startCountDown(timerRemainingMillis);
        }
    }

    private void startCountDown(long millis) {
        isTimerRunning = true;
        btnStartTimer.setText("Pause Sentinel Timer");
        tvTimerProgressStatus.setText("Working Pot Life In Progress...");

        potLifeCountDown = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                timerRemainingMillis = millisUntilFinished;
                formatTimerDisplay(millisUntilFinished);

                // Check 75% pot life elapsed alert
                long elapsed = timerTotalMillis - millisUntilFinished;
                if (swExothermAlert.isChecked() && timerTotalMillis > 0) {
                    double pct = (double) elapsed / timerTotalMillis;
                    if (pct >= 0.745 && pct <= 0.755) {
                        triggerWarningAlert("Sentinel: 75% Pot Life Expired! Resin is gelling!");
                    }
                }
            }

            @Override
            public void onFinish() {
                isTimerRunning = false;
                timerRemainingMillis = 0;
                formatTimerDisplay(0);
                btnStartTimer.setText("Start Sentinel Timer");
                tvTimerProgressStatus.setText("POT LIFE EXPIRED - GEL STAGE REACHED");
                triggerWarningAlert("POT LIFE COMPLETE: Resin has entered gelation phase!");
            }
        }.start();
    }

    private void resetPotLifeTimer() {
        if (potLifeCountDown != null) {
            potLifeCountDown.cancel();
        }
        isTimerRunning = false;
        recalculateSentinelMetrics();
        btnStartTimer.setText("Start Sentinel Timer");
        tvTimerProgressStatus.setText("Ready to monitor active pour batch");
    }

    private void formatTimerDisplay(long millis) {
        long seconds = (millis / 1000) % 60;
        long minutes = (millis / (1000 * 60)) % 60;
        long hours = (millis / (1000 * 60 * 60));
        tvTimerCountdown.setText(String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds));
    }

    private void triggerWarningAlert(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();

        if (vibrator != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 400, 200, 400}, -1));
            } else {
                vibrator.vibrate(800);
            }
        }

        if (toneGenerator != null) {
            try {
                toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 500);
            } catch (Exception ignored) {}
        }
    }

    private void saveCurrentCalculationToHistory() {
        int currentTemp = 10 + sbCurrentTemp.getProgress();
        int currentMass = 10 + (sbCurrentMass.getProgress() * 10);
        int pourDepthMm = 1 + sbDepthMm.getProgress();
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date());

        JSONObject entry = new JSONObject();
        try {
            entry.put("time", timestamp);
            entry.put("resin", RESIN_NAMES[selectedResinIndex]);
            entry.put("temp", currentTemp + "°C");
            entry.put("mass", currentMass + "g");
            entry.put("depth", pourDepthMm + "mm");
            entry.put("pot_life", tvCalcPotLife.getText().toString());
            entry.put("clamp_time", tvCalcClampTime.getText().toString());
            entry.put("full_cure", tvCalcFullCure.getText().toString());

            String existing = prefs.getString(KEY_HISTORY, "[]");
            JSONArray arr = new JSONArray(existing);
            // Prepend new entry, keep last 15
            JSONArray updated = new JSONArray();
            updated.put(entry);
            for (int i = 0; i < Math.min(arr.length(), 14); i++) {
                updated.put(arr.get(i));
            }

            prefs.edit().putString(KEY_HISTORY, updated.toString()).apply();
            renderHistoryView();
            Toast.makeText(this, "Batch session saved to local log.", Toast.LENGTH_SHORT).show();
        } catch (JSONException e) {
            Toast.makeText(this, "Error saving log entry", Toast.LENGTH_SHORT).show();
        }
    }

    private void renderHistoryView() {
        String existing = prefs.getString(KEY_HISTORY, "[]");
        try {
            JSONArray arr = new JSONArray(existing);
            if (arr.length() == 0) {
                tvHistoryLog.setText("No pour records saved yet.");
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                sb.append("• ").append(obj.getString("time")).append(" — ").append(obj.getString("resin")).append("\n")
                  .append("  Temp: ").append(obj.getString("temp"))
                  .append(" | Mass: ").append(obj.getString("mass"))
                  .append(" | Depth: ").append(obj.getString("depth")).append("\n")
                  .append("  Estimated Pot Life: ").append(obj.getString("pot_life"))
                  .append(" | Clamp: ").append(obj.getString("clamp_time"))
                  .append(" | Full Cure: ").append(obj.getString("full_cure")).append("\n\n");
            }
            tvHistoryLog.setText(sb.toString().trim());
        } catch (JSONException e) {
            tvHistoryLog.setText("Error reading history logs.");
        }
    }

    private String buildSummaryReport() {
        int currentTemp = 10 + sbCurrentTemp.getProgress();
        int currentMass = 10 + (sbCurrentMass.getProgress() * 10);
        int pourDepthMm = 1 + sbDepthMm.getProgress();

        return "=== PotLife: Epoxy & Resin Sentinel Report ===\n" +
                "Resin Type: " + RESIN_NAMES[selectedResinIndex] + "\n" +
                "Ambient Temperature: " + currentTemp + "°C (" + Math.round(currentTemp * 1.8f + 32) + "°F)\n" +
                "Batch Mixed Mass: " + currentMass + "g (" + String.format(Locale.US, "%.2f kg", currentMass / 1000f) + ")\n" +
                "Pour Thickness / Depth: " + pourDepthMm + " mm\n" +
                "-------------------------------------------\n" +
                "Effective Pot Life: " + tvCalcPotLife.getText().toString() + "\n" +
                "Estimated Demold / Clamp: " + tvCalcClampTime.getText().toString() + "\n" +
                "Full Chemical Cure: " + tvCalcFullCure.getText().toString() + "\n" +
                "Generated with PotLife: Epoxy & Resin Sentinel";
    }

    private void shareSentinelReport() {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "PotLife Resin Batch Telemetry");
        shareIntent.putExtra(Intent.EXTRA_TEXT, buildSummaryReport());
        startActivity(Intent.createChooser(shareIntent, "Share Epoxy Telemetry via"));
    }

    private void copySummaryToClipboard() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            ClipData clip = ClipData.newPlainText("Epoxy Telemetry", buildSummaryReport());
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Telemetry copied to clipboard!", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveCurrentInputsToPrefs() {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(KEY_RESIN_TYPE, selectedResinIndex);
        editor.putString(KEY_BASE_POT_LIFE, etBasePotLife.getText().toString());
        editor.putString(KEY_BASE_TEMP, etBaseTemp.getText().toString());
        editor.putString(KEY_BASE_MASS, etBaseMass.getText().toString());
        editor.putInt(KEY_CURRENT_TEMP, sbCurrentTemp.getProgress());
        editor.putInt(KEY_CURRENT_MASS, sbCurrentMass.getProgress());
        editor.putInt(KEY_DEPTH_MM, sbDepthMm.getProgress());
        editor.putBoolean(KEY_EXOTHERM_ALERT, swExothermAlert.isChecked());
        editor.apply();
    }

    private void loadSavedPreferences() {
        selectedResinIndex = prefs.getInt(KEY_RESIN_TYPE, 1);
        updateResinSelectionButtonsUI();

        etBasePotLife.setText(prefs.getString(KEY_BASE_POT_LIFE, String.valueOf(RESIN_BASE_POT_MINS[selectedResinIndex])));
        etBaseTemp.setText(prefs.getString(KEY_BASE_TEMP, String.valueOf(RESIN_BASE_TEMPS_C[selectedResinIndex])));
        etBaseMass.setText(prefs.getString(KEY_BASE_MASS, String.valueOf(RESIN_BASE_MASS_G[selectedResinIndex])));

        // Progress defaults
        // 23°C -> progress 13
        sbCurrentTemp.setProgress(prefs.getInt(KEY_CURRENT_TEMP, 13));
        int temp = 10 + sbCurrentTemp.getProgress();
        tvTempDisplay.setText(temp + " °C (" + Math.round(temp * 1.8f + 32) + " °F)");

        // 300g -> (300 - 10) / 10 = 29
        sbCurrentMass.setProgress(prefs.getInt(KEY_CURRENT_MASS, 29));
        int mass = 10 + (sbCurrentMass.getProgress() * 10);
        tvMassDisplay.setText(mass + " g / " + String.format(Locale.US, "%.2f kg", mass / 1000f));

        // 10mm -> progress 9
        sbDepthMm.setProgress(prefs.getInt(KEY_DEPTH_MM, 9));
        int depth = 1 + sbDepthMm.getProgress();
        tvDepthDisplay.setText(depth + " mm (" + String.format(Locale.US, "%.1f in", depth / 25.4f) + ")");

        swExothermAlert.setChecked(prefs.getBoolean(KEY_EXOTHERM_ALERT, true));

        renderHistoryView();
    }

    private double parseDoubleSafely(String val, double fallback) {
        if (val == null || val.trim().isEmpty()) return fallback;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            switch (keyCode) {
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    recalculateSentinelMetrics();
                    saveCurrentInputsToPrefs();
                    Toast.makeText(this, "Telemetry Recalculated & Saved", Toast.LENGTH_SHORT).show();
                    return true;
                case KeyEvent.KEYCODE_SPACE:
                    togglePotLifeTimer();
                    return true;
                case KeyEvent.KEYCODE_PLUS:
                case KeyEvent.KEYCODE_EQUALS:
                    sbCurrentTemp.setProgress(Math.min(sbCurrentTemp.getMax(), sbCurrentTemp.getProgress() + 1));
                    return true;
                case KeyEvent.KEYCODE_MINUS:
                    sbCurrentTemp.setProgress(Math.max(0, sbCurrentTemp.getProgress() - 1));
                    return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Live state preserved during window resizing in desktop / freeform mode
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveCurrentInputsToPrefs();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (potLifeCountDown != null) {
            potLifeCountDown.cancel();
        }
        if (toneGenerator != null) {
            toneGenerator.release();
        }
    }
}
package com.kimrosil.weldcool;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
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
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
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

    private static final String PREFS_NAME = "weldcool_prefs";
    private static final String KEY_THEME_MODE = "pref_theme_mode"; // 0=Auto, 1=Light, 2=Dark
    private static final String KEY_PASS_NUMBER = "key_pass_number";
    private static final String KEY_MATERIAL_INDEX = "key_material_index";
    private static final String KEY_THICKNESS = "key_thickness";
    private static final String KEY_CURRENT_TEMP = "key_current_temp";
    private static final String KEY_INTERPASS_MAX = "key_interpass_max";
    private static final String KEY_PREHEAT_MIN = "key_preheat_min";
    private static final String KEY_LOG_HISTORY = "key_log_history";
    private static final String KEY_UNIT_CELSIUS = "key_unit_celsius";
    private static final String KEY_AUDIO_ALERT = "key_audio_alert";
    private static final String KEY_HEAT_INPUT = "key_heat_input";

    // Standard structural materials & thermal profiles
    // Diffusivity constant factor approximate (mm^2/s)
    private static final String[] MATERIALS = {
            "Carbon Steel (A36 / 1018)",
            "High Strength Low Alloy (A514 / A572)",
            "Austenitic Stainless (304 / 316)",
            "Chrome-Moly Alloy (P11 / P22)",
            "Aluminum Alloy (6061 / 5083)",
            "Duplex Stainless Steel (2205)"
    };

    // Recommended default preheat min & interpass max in Celsius
    private static final int[][] DEFAULT_TEMPS_C = {
            {50, 250},   // Carbon Steel
            {100, 230},  // HSLA
            {15, 175},   // Stainless (low interpass to avoid sensitization)
            {150, 300},  // Cr-Mo
            {15, 120},   // Aluminum (low max interpass)
            {15, 150}    // Duplex
    };

    // Thermal cooling factor approximation constant
    private static final double[] THERMAL_DIFFUSIVITY_RATIO = {
            1.0,   // Carbon Steel
            0.92,  // HSLA
            0.35,  // Stainless (poor conductor, cools slower)
            0.85,  // Cr-Mo
            4.2,   // Aluminum (high conductor, cools rapidly)
            0.38   // Duplex
    };

    // UI elements
    private Button btnThemeToggle;
    private TextView tvAppTitle;
    private Spinner spMaterial;
    private EditText etThickness;
    private EditText etHeatInput;
    private EditText etCurrentTemp;
    private EditText etInterpassMax;
    private EditText etPreheatMin;
    private Switch swUnitSystem;
    private Switch swAudioAlert;

    private TextView tvThermalStatus;
    private TextView tvTargetGuidance;
    private TextView tvEstimatedCoolTime;
    private TextView tvTimerCountdown;
    private ProgressBar pbCoolProgress;

    private Button btnStartTimer;
    private Button btnResetTimer;
    private Button btnLogPass;
    private Button btnExportLogs;
    private Button btnClearLogs;

    private TextView tvPassCounter;
    private Button btnPassMinus;
    private Button btnPassPlus;

    private LinearLayout llLogHistoryContainer;
    private LinearLayout llAdContainer;
    private TextView tvAdNotice;

    // State variables
    private SharedPreferences prefs;
    private int currentPass = 1;
    private boolean isCelsius = true;
    private boolean isTimerRunning = false;
    private long timerTotalSeconds = 0;
    private long timerRemainingSeconds = 0;
    private CountDownTimer countDownTimer;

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
            int systemNight = 0;
            try {
                systemNight = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
            } catch (Exception ignored) {
            }
            nightMode = (systemNight == 2) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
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

        initViews();
        setupStatusBarTheme();
        setupMaterialSpinner();
        restoreSavedState();
        setupListeners();
        updateCalculationsAndGuidance();
        renderLogHistory();
        initMonetization();
    }

    private void initViews() {
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        tvAppTitle = findViewById(R.id.tvAppTitle);
        spMaterial = findViewById(R.id.spMaterial);
        etThickness = findViewById(R.id.etThickness);
        etHeatInput = findViewById(R.id.etHeatInput);
        etCurrentTemp = findViewById(R.id.etCurrentTemp);
        etInterpassMax = findViewById(R.id.etInterpassMax);
        etPreheatMin = findViewById(R.id.etPreheatMin);
        swUnitSystem = findViewById(R.id.swUnitSystem);
        swAudioAlert = findViewById(R.id.swAudioAlert);

        tvThermalStatus = findViewById(R.id.tvThermalStatus);
        tvTargetGuidance = findViewById(R.id.tvTargetGuidance);
        tvEstimatedCoolTime = findViewById(R.id.tvEstimatedCoolTime);
        tvTimerCountdown = findViewById(R.id.tvTimerCountdown);
        pbCoolProgress = findViewById(R.id.pbCoolProgress);

        btnStartTimer = findViewById(R.id.btnStartTimer);
        btnResetTimer = findViewById(R.id.btnResetTimer);
        btnLogPass = findViewById(R.id.btnLogPass);
        btnExportLogs = findViewById(R.id.btnExportLogs);
        btnClearLogs = findViewById(R.id.btnClearLogs);

        tvPassCounter = findViewById(R.id.tvPassCounter);
        btnPassMinus = findViewById(R.id.btnPassMinus);
        btnPassPlus = findViewById(R.id.btnPassPlus);

        llLogHistoryContainer = findViewById(R.id.llLogHistoryContainer);
        llAdContainer = findViewById(R.id.llAdContainer);
        tvAdNotice = findViewById(R.id.tvAdNotice);

        // Accessibility content descriptions
        tvAppTitle.setContentDescription("WeldCool Interpass and Preheat Clock Title");
        tvTimerCountdown.setContentDescription("Cooling countdown readout in minutes and seconds");
        tvThermalStatus.setContentDescription("Live Thermal status indicator");
        tvEstimatedCoolTime.setContentDescription("Calculated estimated cooling time");
    }

    private void setupStatusBarTheme() {
        int themeMode = prefs.getInt(KEY_THEME_MODE, 0);
        String label = "Auto Theme";
        if (themeMode == 1) {
            label = "Light Theme";
        } else if (themeMode == 2) {
            label = "Dark Theme";
        }
        btnThemeToggle.setText(label);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
                if (!isNight) {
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

    private void setupMaterialSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                MATERIALS
        );
        spMaterial.setAdapter(adapter);
    }

    private void restoreSavedState() {
        isCelsius = prefs.getBoolean(KEY_UNIT_CELSIUS, true);
        swUnitSystem.setChecked(!isCelsius); // checked = Fahrenheit
        swUnitSystem.setText(isCelsius ? "Metric (°C, mm)" : "Imperial (°F, in)");

        swAudioAlert.setChecked(prefs.getBoolean(KEY_AUDIO_ALERT, true));

        currentPass = prefs.getInt(KEY_PASS_NUMBER, 1);
        tvPassCounter.setText("Pass #" + currentPass);

        int matIdx = prefs.getInt(KEY_MATERIAL_INDEX, 0);
        if (matIdx >= 0 && matIdx < MATERIALS.length) {
            spMaterial.setSelection(matIdx);
        }

        String savedThick = prefs.getString(KEY_THICKNESS, isCelsius ? "12.0" : "0.5");
        etThickness.setText(savedThick);

        String savedHeat = prefs.getString(KEY_HEAT_INPUT, "1.4");
        etHeatInput.setText(savedHeat);

        int defPreheatC = DEFAULT_TEMPS_C[matIdx][0];
        int defInterpassC = DEFAULT_TEMPS_C[matIdx][1];

        int initPreheat = isCelsius ? defPreheatC : cToF(defPreheatC);
        int initInterpass = isCelsius ? defInterpassC : cToF(defInterpassC);

        etPreheatMin.setText(prefs.getString(KEY_PREHEAT_MIN, String.valueOf(initPreheat)));
        etInterpassMax.setText(prefs.getString(KEY_INTERPASS_MAX, String.valueOf(initInterpass)));

        int initialCurrent = initInterpass + 40; // Default hot bead temperature
        etCurrentTemp.setText(prefs.getString(KEY_CURRENT_TEMP, String.valueOf(initialCurrent)));
    }

    private void setupListeners() {
        btnThemeToggle.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            cycleThemeMode();
        });

        spMaterial.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                prefs.edit().putInt(KEY_MATERIAL_INDEX, position).apply();
                applyMaterialDefaults(position);
                updateCalculationsAndGuidance();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        TextWatcher calculationWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                persistInputs();
                updateCalculationsAndGuidance();
            }
        };

        etThickness.addTextChangedListener(calculationWatcher);
        etHeatInput.addTextChangedListener(calculationWatcher);
        etCurrentTemp.addTextChangedListener(calculationWatcher);
        etInterpassMax.addTextChangedListener(calculationWatcher);
        etPreheatMin.addTextChangedListener(calculationWatcher);

        swUnitSystem.setOnCheckedChangeListener((buttonView, isChecked) -> {
            buttonView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            toggleUnits(!isChecked);
        });

        swAudioAlert.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean(KEY_AUDIO_ALERT, isChecked).apply();
        });

        btnPassMinus.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (currentPass > 1) {
                currentPass--;
                savePassNumber();
            }
        });

        btnPassPlus.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            currentPass++;
            savePassNumber();
        });

        btnStartTimer.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            toggleCoolingTimer();
        });

        btnResetTimer.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            resetCoolingTimer();
        });

        btnLogPass.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            logCurrentPassData();
        });

        btnExportLogs.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            exportWeldLog();
        });

        btnClearLogs.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            clearPassLogs();
        });
    }

    private void savePassNumber() {
        tvPassCounter.setText("Pass #" + currentPass);
        prefs.edit().putInt(KEY_PASS_NUMBER, currentPass).apply();
    }

    private void applyMaterialDefaults(int matIdx) {
        int preheatC = DEFAULT_TEMPS_C[matIdx][0];
        int interpassC = DEFAULT_TEMPS_C[matIdx][1];
        int preheatVal = isCelsius ? preheatC : cToF(preheatC);
        int interpassVal = isCelsius ? interpassC : cToF(interpassC);

        etPreheatMin.setText(String.valueOf(preheatVal));
        etInterpassMax.setText(String.valueOf(interpassVal));
    }

    private void toggleUnits(boolean toCelsius) {
        if (this.isCelsius == toCelsius) return;

        double thick = parseDouble(etThickness.getText().toString(), isCelsius ? 12.0 : 0.5);
        double currTemp = parseDouble(etCurrentTemp.getText().toString(), 200.0);
        double maxTemp = parseDouble(etInterpassMax.getText().toString(), 250.0);
        double minTemp = parseDouble(etPreheatMin.getText().toString(), 100.0);

        if (toCelsius) {
            // from Imperial to Metric
            thick = thick * 25.4;
            currTemp = fToC((int) currTemp);
            maxTemp = fToC((int) maxTemp);
            minTemp = fToC((int) minTemp);
            swUnitSystem.setText("Metric (°C, mm)");
        } else {
            // from Metric to Imperial
            thick = thick / 25.4;
            currTemp = cToF((int) currTemp);
            maxTemp = cToF((int) maxTemp);
            minTemp = cToF((int) minTemp);
            swUnitSystem.setText("Imperial (°F, in)");
        }

        this.isCelsius = toCelsius;
        prefs.edit().putBoolean(KEY_UNIT_CELSIUS, isCelsius).apply();

        etThickness.setText(String.format(Locale.US, "%.1f", thick));
        etCurrentTemp.setText(String.valueOf((int) Math.round(currTemp)));
        etInterpassMax.setText(String.valueOf((int) Math.round(maxTemp)));
        etPreheatMin.setText(String.valueOf((int) Math.round(minTemp)));

        updateCalculationsAndGuidance();
    }

    private void persistInputs() {
        prefs.edit()
                .putString(KEY_THICKNESS, etThickness.getText().toString())
                .putString(KEY_HEAT_INPUT, etHeatInput.getText().toString())
                .putString(KEY_CURRENT_TEMP, etCurrentTemp.getText().toString())
                .putString(KEY_INTERPASS_MAX, etInterpassMax.getText().toString())
                .putString(KEY_PREHEAT_MIN, etPreheatMin.getText().toString())
                .apply();
    }

    private void updateCalculationsAndGuidance() {
        double currentT = parseDouble(etCurrentTemp.getText().toString(), 0);
        double interpassMax = parseDouble(etInterpassMax.getText().toString(), 0);
        double preheatMin = parseDouble(etPreheatMin.getText().toString(), 0);
        double thickness = parseDouble(etThickness.getText().toString(), isCelsius ? 10.0 : 0.4);
        double heatInput = parseDouble(etHeatInput.getText().toString(), 1.2);

        String unit = isCelsius ? "°C" : "°F";

        // Convert current temp to C for calculation
        double currentTC = isCelsius ? currentT : fToC((int) currentT);
        double interpassMaxC = isCelsius ? interpassMax : fToC((int) interpassMax);
        double preheatMinC = isCelsius ? preheatMin : fToC((int) preheatMin);
        double thicknessMm = isCelsius ? thickness : thickness * 25.4;

        int matIdx = spMaterial.getSelectedItemPosition();
        if (matIdx < 0 || matIdx >= THERMAL_DIFFUSIVITY_RATIO.length) matIdx = 0;
        double diffRatio = THERMAL_DIFFUSIVITY_RATIO[matIdx];

        // Status Determination
        if (currentTC > interpassMaxC) {
            double excess = currentT - interpassMax;
            tvThermalStatus.setText("🔴 OVER INTERPASS LIMIT (+" + (int) Math.round(excess) + unit + ")");
            tvTargetGuidance.setText("COOL DOWN REQUIRED: Do not deposit next bead. High risk of grain coarsening, burn-through, or loss of impact toughness.");

            // Calculate Cooling Duration using modified Rosenthal 2D/3D cooling decay approximation
            // t_cool ~ (HeatInput^1.2 * Thickness^0.8 * ln(ΔT_initial / ΔT_target)) / (thermal_diffusivity)
            double tempDiffRatio = Math.max(1.05, (currentTC - 20.0) / Math.max(1.0, (interpassMaxC - 20.0)));
            double calculatedCoolSeconds = (heatInput * 35.0 * Math.pow(Math.max(1.0, thicknessMm / 10.0), 0.75) * Math.log(tempDiffRatio)) / diffRatio;

            long calculatedSec = Math.max(15, Math.round(calculatedCoolSeconds));
            tvEstimatedCoolTime.setText(formatDuration(calculatedSec) + " estimated until " + (int) interpassMax + unit);

            if (!isTimerRunning && timerRemainingSeconds == 0) {
                timerTotalSeconds = calculatedSec;
                timerRemainingSeconds = calculatedSec;
                tvTimerCountdown.setText(formatDuration(timerRemainingSeconds));
                pbCoolProgress.setProgress(0);
            }
        } else if (currentTC < preheatMinC) {
            double deficit = preheatMin - currentT;
            tvThermalStatus.setText("❄️ BELOW PREHEAT MINIMUM (-" + (int) Math.round(deficit) + unit + ")");
            tvTargetGuidance.setText("PREHEAT REQUIRED: Apply torch/induction heaters before arc strike. Risk of hydrogen-induced cracking (HIC) & lack of fusion.");
            tvEstimatedCoolTime.setText("Target preheat: ≥ " + (int) preheatMin + unit);
            if (!isTimerRunning) {
                tvTimerCountdown.setText("00:00");
                pbCoolProgress.setProgress(100);
            }
        } else {
            tvThermalStatus.setText("🟢 READY TO WELD (OPTIMAL WINDOW)");
            tvTargetGuidance.setText("Within WPS specs (" + (int) preheatMin + " - " + (int) interpassMax + unit + "). Proceed with Pass #" + currentPass + ".");
            tvEstimatedCoolTime.setText("Thermal window validated");
            if (!isTimerRunning) {
                tvTimerCountdown.setText("READY");
                pbCoolProgress.setProgress(100);
            }
        }
    }

    private void toggleCoolingTimer() {
        if (isTimerRunning) {
            pauseCoolingTimer();
        } else {
            if (timerRemainingSeconds <= 0) {
                updateCalculationsAndGuidance();
                if (timerRemainingSeconds <= 0) {
                    timerRemainingSeconds = 60; // 1 min fallback
                    timerTotalSeconds = 60;
                }
            }
            startCoolingTimer(timerRemainingSeconds);
        }
    }

    private void startCoolingTimer(long seconds) {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }

        isTimerRunning = true;
        btnStartTimer.setText("Pause Timer");

        countDownTimer = new CountDownTimer(seconds * 1000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                timerRemainingSeconds = millisUntilFinished / 1000;
                tvTimerCountdown.setText(formatDuration(timerRemainingSeconds));

                if (timerTotalSeconds > 0) {
                    int percent = (int) (((timerTotalSeconds - timerRemainingSeconds) * 100) / timerTotalSeconds);
                    pbCoolProgress.setProgress(Math.min(100, Math.max(0, percent)));
                }
            }

            @Override
            public void onFinish() {
                isTimerRunning = false;
                timerRemainingSeconds = 0;
                tvTimerCountdown.setText("COOL TO SPEC!");
                pbCoolProgress.setProgress(100);
                btnStartTimer.setText("Start Clock");

                triggerAlert();
            }
        };

        countDownTimer.start();
    }

    private void pauseCoolingTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        isTimerRunning = false;
        btnStartTimer.setText("Resume Clock");
    }

    private void resetCoolingTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        isTimerRunning = false;
        timerRemainingSeconds = 0;
        timerTotalSeconds = 0;
        btnStartTimer.setText("Start Clock");
        pbCoolProgress.setProgress(0);
        updateCalculationsAndGuidance();
    }

    private void triggerAlert() {
        // Haptic pulse
        Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 200, 150, 200, 150, 400}, -1));
            } else {
                vibrator.vibrate(600);
            }
        }

        // Sound alert
        if (swAudioAlert.isChecked()) {
            try {
                Uri alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                Ringtone r = RingtoneManager.getRingtone(getApplicationContext(), alertUri);
                if (r != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        r.setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build());
                    }
                    r.play();
                }
            } catch (Exception ignored) {}
        }

        Toast.makeText(this, "Weld bead cooled to interpass specification!", Toast.LENGTH_LONG).show();
    }

    private void logCurrentPassData() {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        String material = (String) spMaterial.getSelectedItem();
        String temp = etCurrentTemp.getText().toString() + (isCelsius ? "°C" : "°F");
        String heatInput = etHeatInput.getText().toString() + " kJ/mm";
        String status = tvThermalStatus.getText().toString();

        JSONObject logEntry = new JSONObject();
        try {
            logEntry.put("pass", currentPass);
            logEntry.put("time", timestamp);
            logEntry.put("material", material);
            logEntry.put("temp", temp);
            logEntry.put("heat_input", heatInput);
            logEntry.put("status", status);

            JSONArray logs = getLogsArray();
            logs.put(logEntry);
            prefs.edit().putString(KEY_LOG_HISTORY, logs.toString()).apply();

            renderLogHistory();
            Toast.makeText(this, "Pass #" + currentPass + " recorded in QA Log", Toast.LENGTH_SHORT).show();

            // Auto-advance pass counter for next bead
            currentPass++;
            savePassNumber();
        } catch (JSONException e) {
            Toast.makeText(this, "Error saving pass entry", Toast.LENGTH_SHORT).show();
        }
    }

    private JSONArray getLogsArray() {
        String json = prefs.getString(KEY_LOG_HISTORY, "[]");
        try {
            return new JSONArray(json);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void renderLogHistory() {
        llLogHistoryContainer.removeAllViews();
        JSONArray logs = getLogsArray();

        if (logs.length() == 0) {
            TextView emptyView = new TextView(this);
            emptyView.setText("No weld passes recorded yet. Tap 'Log Pass Bead' after measurement.");
            emptyView.setPadding(16, 24, 16, 24);
            emptyView.setTextColor(getResources().getColor(android.R.color.tab_indicator_text, getTheme()));
            llLogHistoryContainer.addView(emptyView);
            return;
        }

        for (int i = logs.length() - 1; i >= 0; i--) {
            try {
                JSONObject obj = logs.getJSONObject(i);
                int passNum = obj.optInt("pass", 1);
                String time = obj.optString("time", "");
                String material = obj.optString("material", "");
                String temp = obj.optString("temp", "");
                String heat = obj.optString("heat_input", "");
                String status = obj.optString("status", "");

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(24, 20, 24, 20);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                lp.setMargins(0, 0, 0, 16);
                card.setLayoutParams(lp);
                card.setBackgroundColor(0x18777777); // Soft translucent card background

                TextView tvHead = new TextView(this);
                tvHead.setText("Pass #" + passNum + "  •  " + temp + "  [" + time + "]");
                tvHead.setTextSize(14f);
                tvHead.setTypeface(null, android.graphics.Typeface.BOLD);

                TextView tvDetails = new TextView(this);
                tvDetails.setText("Mat: " + material + " | Heat: " + heat + "\nStatus: " + status);
                tvDetails.setTextSize(12f);
                tvDetails.setPadding(0, 6, 0, 0);

                card.addView(tvHead);
                card.addView(tvDetails);
                llLogHistoryContainer.addView(card);
            } catch (JSONException ignored) {}
        }
    }

    private void exportWeldLog() {
        JSONArray logs = getLogsArray();
        if (logs.length() == 0) {
            Toast.makeText(this, "Log is empty, nothing to export.", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("=== WELDCool QA/QC Interpass Inspection Report ===\n");
        sb.append("Generated: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())).append("\n\n");

        for (int i = 0; i < logs.length(); i++) {
            try {
                JSONObject obj = logs.getJSONObject(i);
                sb.append("Pass #").append(obj.optInt("pass")).append(" | ")
                        .append(obj.optString("time")).append("\n")
                        .append("  Material: ").append(obj.optString("material")).append("\n")
                        .append("  Temp: ").append(obj.optString("temp")).append(" | Heat Input: ").append(obj.optString("heat_input")).append("\n")
                        .append("  Verdict: ").append(obj.optString("status")).append("\n\n");
            } catch (JSONException ignored) {}
        }

        // Copy to Clipboard
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("WeldCool Log", sb.toString());
        if (clipboard != null) {
            clipboard.setPrimaryClip(clip);
        }

        // Open Share Chooser
        Intent sendIntent = new Intent();
        sendIntent.setAction(Intent.ACTION_SEND);
        sendIntent.putExtra(Intent.EXTRA_TEXT, sb.toString());
        sendIntent.putExtra(Intent.EXTRA_TITLE, "WeldCool Interpass Inspection Log");
        sendIntent.setType("text/plain");

        Intent shareIntent = Intent.createChooser(sendIntent, "Export Inspection Logs");
        startActivity(shareIntent);
    }

    private void clearPassLogs() {
        prefs.edit().remove(KEY_LOG_HISTORY).apply();
        renderLogHistory();
        Toast.makeText(this, "All pass records cleared.", Toast.LENGTH_SHORT).show();
    }

    private void initMonetization() {
        boolean isProUser = prefs.getBoolean("is_pro_user", false);
        if (isProUser) {
            llAdContainer.setVisibility(View.GONE);
        } else {
            llAdContainer.setVisibility(View.VISIBLE);
            tvAdNotice.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://apps.kimrosil.com"));
                startActivity(browserIntent);
            });
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            switch (keyCode) {
                case KeyEvent.KEYCODE_SPACE:
                    toggleCoolingTimer();
                    return true;
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    logCurrentPassData();
                    return true;
                case KeyEvent.KEYCODE_PLUS:
                case KeyEvent.KEYCODE_NUMPAD_ADD:
                    currentPass++;
                    savePassNumber();
                    return true;
                case KeyEvent.KEYCODE_MINUS:
                case KeyEvent.KEYCODE_NUMPAD_SUBTRACT:
                    if (currentPass > 1) {
                        currentPass--;
                        savePassNumber();
                    }
                    return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Preserves active timer and dynamic UI uninterrupted during desktop window resizes
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
    }

    private String formatDuration(long seconds) {
        long mins = seconds / 60;
        long secs = seconds % 60;
        return String.format(Locale.US, "%02d:%02d", mins, secs);
    }

    private double parseDouble(String str, double defVal) {
        try {
            return Double.parseDouble(str.trim());
        } catch (Exception e) {
            return defVal;
        }
    }

    private int cToF(int c) {
        return (int) Math.round((c * 9.0 / 5.0) + 32.0);
    }

    private int fToC(int f) {
        return (int) Math.round((f - 32.0) * 5.0 / 9.0);
    }
}
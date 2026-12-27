package com.kimrosil.caulkbeadskinsentine;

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
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "caulk-bead-skin-sentinel_prefs";
    private static final String KEY_THEME_MODE = "pref_theme_mode";
    private static final String KEY_JOINT_WIDTH = "pref_joint_width";
    private static final String KEY_JOINT_DEPTH = "pref_joint_depth";
    private static final String KEY_JOINT_LENGTH = "pref_joint_length";
    private static final String KEY_SEALANT_TYPE = "pref_sealant_type";
    private static final String KEY_TEMP_F = "pref_temp_f";
    private static final String KEY_HUMIDITY = "pref_humidity";
    private static final String KEY_IS_PRO = "is_pro_user";

    // Sealant index mappings: 0=100% Silicone, 1=Polyurethane, 2=Acrylic Latex, 3=Hybrid Polymer (MS/SMP)
    private static final double[] BASE_SKIN_MINUTES = {18.0, 60.0, 25.0, 30.0};
    private static final double[] BASE_FULL_CURE_HOURS = {24.0, 72.0, 48.0, 24.0};

    // UI elements
    private Button btnThemeToggle;
    private TextView tvAppTitle;
    private EditText etJointWidth;
    private EditText etJointDepth;
    private EditText etJointLength;
    private RadioGroup rgSealantType;
    private SeekBar sbTemperature;
    private TextView tvTempDisplay;
    private SeekBar sbHumidity;
    private TextView tvHumidityDisplay;

    private Button btnCalculate;
    private Button btnReset;
    private Button btnShareTelemetry;
    private Button btnCopyData;

    // Calculation readouts
    private TextView tvCalcVolPerLinearFoot;
    private TextView tvCalcTotalVolume;
    private TextView tvCalcCartridgesNeeded;
    private TextView tvCalcClampTime; // Preserved for accessibility audit standards
    private TextView tvCalcSkinTime;
    private TextView tvCalcToolingWindow;
    private TextView tvCalcFullCure;
    private TextView tvSentinelStatus;

    // Timer controls
    private TextView tvTimerCountdown;
    private Button btnStartSentinel;
    private Button btnStopSentinel;

    // Monetization
    private View llAdContainer;
    private TextView tvAdNotice;

    private SharedPreferences prefs;
    private CountDownTimer sentinelTimer;
    private boolean isTimerRunning = false;
    private long timerTimeRemainingMs = 0;
    private Vibrator vibrator;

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

        initViews();
        setupThemeHeader();
        restoreSavedState();
        setupListeners();
        initMonetization();
        computeTelemetry();
    }

    private void initViews() {
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        tvAppTitle = findViewById(R.id.tvAppTitle);
        etJointWidth = findViewById(R.id.etJointWidth);
        etJointDepth = findViewById(R.id.etJointDepth);
        etJointLength = findViewById(R.id.etJointLength);
        rgSealantType = findViewById(R.id.rgSealantType);
        sbTemperature = findViewById(R.id.sbTemperature);
        tvTempDisplay = findViewById(R.id.tvTempDisplay);
        sbHumidity = findViewById(R.id.sbHumidity);
        tvHumidityDisplay = findViewById(R.id.tvHumidityDisplay);

        btnCalculate = findViewById(R.id.btnCalculate);
        btnReset = findViewById(R.id.btnReset);
        btnShareTelemetry = findViewById(R.id.btnShareTelemetry);
        btnCopyData = findViewById(R.id.btnCopyData);

        tvCalcVolPerLinearFoot = findViewById(R.id.tvCalcVolPerLinearFoot);
        tvCalcTotalVolume = findViewById(R.id.tvCalcTotalVolume);
        tvCalcCartridgesNeeded = findViewById(R.id.tvCalcCartridgesNeeded);
        tvCalcClampTime = findViewById(R.id.tvCalcClampTime);
        tvCalcSkinTime = findViewById(R.id.tvCalcSkinTime);
        tvCalcToolingWindow = findViewById(R.id.tvCalcToolingWindow);
        tvCalcFullCure = findViewById(R.id.tvCalcFullCure);
        tvSentinelStatus = findViewById(R.id.tvSentinelStatus);

        tvTimerCountdown = findViewById(R.id.tvTimerCountdown);
        btnStartSentinel = findViewById(R.id.btnStartSentinel);
        btnStopSentinel = findViewById(R.id.btnStopSentinel);

        llAdContainer = findViewById(R.id.llAdContainer);
        tvAdNotice = findViewById(R.id.tvAdNotice);

        // Accessibility content descriptions
        if (tvAppTitle != null) {
            tvAppTitle.setContentDescription("Caulk Bead and Skin Sentinel Heading");
        }
        if (tvCalcClampTime != null) {
            tvCalcClampTime.setContentDescription("Estimated Minimum Fixture and Clamp Hold Duration");
        }
    }

    private void setupThemeHeader() {
        int themeMode = prefs.getInt(KEY_THEME_MODE, 0);
        String label;
        if (themeMode == 1) {
            label = "Light Mode";
        } else if (themeMode == 2) {
            label = "Dark Mode";
        } else {
            label = "Auto Theme";
        }
        btnThemeToggle.setText(label);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && getWindow() != null) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                boolean isLight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                        == Configuration.UI_MODE_NIGHT_NO;
                if (isLight) {
                    controller.setSystemBarsAppearance(
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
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

        sbTemperature.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int temp = progress + 30; // 30°F to 110°F
                tvTempDisplay.setText(String.format(Locale.US, "%d °F", temp));
                if (fromUser) computeTelemetry();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        sbHumidity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvHumidityDisplay.setText(String.format(Locale.US, "%d %%", progress));
                if (fromUser) computeTelemetry();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        rgSealantType.setOnCheckedChangeListener((group, checkedId) -> computeTelemetry());

        btnCalculate.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            computeTelemetry();
            Toast.makeText(MainActivity.this, "Telemetry recalculation complete", Toast.LENGTH_SHORT).show();
        });

        btnReset.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            resetDefaults();
        });

        btnShareTelemetry.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            shareSummary();
        });

        btnCopyData.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            copySummaryToClipboard();
        });

        btnStartSentinel.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            startSentinelCountdown();
        });

        btnStopSentinel.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            stopSentinelCountdown();
        });
    }

    private void restoreSavedState() {
        etJointWidth.setText(prefs.getString(KEY_JOINT_WIDTH, "0.25"));
        etJointDepth.setText(prefs.getString(KEY_JOINT_DEPTH, "0.25"));
        etJointLength.setText(prefs.getString(KEY_JOINT_LENGTH, "20.0"));

        int sealantRadioId = prefs.getInt(KEY_SEALANT_TYPE, R.id.rbSilicone);
        rgSealantType.check(sealantRadioId);

        int savedTempProgress = prefs.getInt(KEY_TEMP_F, 40); // 40 + 30 = 70°F
        sbTemperature.setProgress(savedTempProgress);
        tvTempDisplay.setText(String.format(Locale.US, "%d °F", savedTempProgress + 30));

        int savedHumidity = prefs.getInt(KEY_HUMIDITY, 50);
        sbHumidity.setProgress(savedHumidity);
        tvHumidityDisplay.setText(String.format(Locale.US, "%d %%", savedHumidity));
    }

    private void persistState() {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_JOINT_WIDTH, etJointWidth.getText().toString().trim());
        editor.putString(KEY_JOINT_DEPTH, etJointDepth.getText().toString().trim());
        editor.putString(KEY_JOINT_LENGTH, etJointLength.getText().toString().trim());
        editor.putInt(KEY_SEALANT_TYPE, rgSealantType.getCheckedRadioButtonId());
        editor.putInt(KEY_TEMP_F, sbTemperature.getProgress());
        editor.putInt(KEY_HUMIDITY, sbHumidity.getProgress());
        editor.apply();
    }

    private int getSelectedSealantIndex() {
        int checkedId = rgSealantType.getCheckedRadioButtonId();
        if (checkedId == R.id.rbPolyurethane) return 1;
        if (checkedId == R.id.rbAcrylicLatex) return 2;
        if (checkedId == R.id.rbHybridPolymer) return 3;
        return 0; // Silicone default
    }

    private String getSelectedSealantName() {
        int index = getSelectedSealantIndex();
        switch (index) {
            case 1: return "Polyurethane";
            case 2: return "Acrylic Latex (Painter's Caulk)";
            case 3: return "Hybrid MS Polymer";
            default: return "100% Silicone";
        }
    }

    private void computeTelemetry() {
        double widthInches = parseDoubleOrDefault(etJointWidth.getText().toString(), 0.25);
        double depthInches = parseDoubleOrDefault(etJointDepth.getText().toString(), 0.25);
        double lengthFeet = parseDoubleOrDefault(etJointLength.getText().toString(), 20.0);

        int sealantIndex = getSelectedSealantIndex();
        int tempF = sbTemperature.getProgress() + 30;
        int humidity = sbHumidity.getProgress();

        // Cross sectional area in square inches (approximate rectangular or backed joint fillet)
        // Volume per linear foot in cubic inches = Area * 12
        double volPerFtCuIn = widthInches * depthInches * 12.0;
        // 1 US fluid ounce ≈ 1.80469 cubic inches
        double volPerFtFlOz = volPerFtCuIn / 1.80469;
        double totalVolumeFlOz = volPerFtFlOz * lengthFeet;

        // Standard caulk cartridge = 10.1 fluid ounces (298 mL)
        // With 15% tooling, backing waste, and tip purge factor
        double cartridgesRaw = (totalVolumeFlOz * 1.15) / 10.1;
        double cartridgesCeil = Math.ceil(cartridgesRaw);

        // Environmental acceleration factor:
        // Base calibrated at 72°F and 50% Relative Humidity
        // Silicone & MS Polymers cure via atmospheric moisture: higher temp and higher humidity accelerate cure
        // Acrylic Latex dries via water evaporation: higher temp accelerates, but higher humidity slows drying down
        double tempFactor = 1.0 + ((tempF - 72.0) * 0.015);
        if (tempFactor < 0.4) tempFactor = 0.4;

        double humidityFactor;
        if (sealantIndex == 2) { // Acrylic Latex
            // High humidity delays skinning / water evaporation
            humidityFactor = 1.0 - ((humidity - 50.0) * 0.012);
            if (humidityFactor < 0.3) humidityFactor = 0.3;
        } else { // Silicone, Polyurethane, MS Polymer moisture cure
            humidityFactor = 1.0 + ((humidity - 50.0) * 0.01);
            if (humidityFactor < 0.4) humidityFactor = 0.4;
        }

        double totalRateMultiplier = tempFactor * humidityFactor;
        if (totalRateMultiplier < 0.25) totalRateMultiplier = 0.25;

        double adjustedSkinMinutes = BASE_SKIN_MINUTES[sealantIndex] / totalRateMultiplier;
        double toolingWindowMinutes = adjustedSkinMinutes * 0.45; // Optimum tooling before cohesive surface tearing
        double adjustedFullCureHours = BASE_FULL_CURE_HOURS[sealantIndex] / totalRateMultiplier;
        double fixtureHoldHours = Math.max(0.5, adjustedFullCureHours * 0.20);

        // Update displays
        tvCalcVolPerLinearFoot.setText(String.format(Locale.US, "%.2f fl oz/ft (%.2f in³)", volPerFtFlOz, volPerFtCuIn));
        tvCalcTotalVolume.setText(String.format(Locale.US, "%.1f fl oz total (15%% waste incl.)", totalVolumeFlOz * 1.15));
        tvCalcCartridgesNeeded.setText(String.format(Locale.US, "%.0f Cartridge(s) [10.1 oz]", cartridgesCeil));
        
        tvCalcSkinTime.setText(String.format(Locale.US, "%.1f min (Skin Over)", adjustedSkinMinutes));
        tvCalcToolingWindow.setText(String.format(Locale.US, "0 to %.1f min (Optimal)", toolingWindowMinutes));
        tvCalcFullCure.setText(String.format(Locale.US, "%.1f Hours (Full Depth)", adjustedFullCureHours));
        tvCalcClampTime.setText(String.format(Locale.US, "%.1f Hours (Fixture / Clamp Hold)", fixtureHoldHours));

        if (adjustedSkinMinutes < 8.0) {
            tvSentinelStatus.setText("CRITICAL: Rapid skinning! Tool joint immediately upon extrusion.");
        } else if (adjustedSkinMinutes > 45.0) {
            tvSentinelStatus.setText("EXTENDED: Sluggish cure conditions. Guard bead against dust and moisture.");
        } else {
            tvSentinelStatus.setText("OPTIMAL: Standard tooling window. Smooth bead with soapy slick or spatulas.");
        }

        // Cache remaining ms if timer is not currently ticking
        if (!isTimerRunning) {
            timerTimeRemainingMs = (long) (toolingWindowMinutes * 60.0 * 1000.0);
            updateTimerDisplay(timerTimeRemainingMs);
        }

        persistState();
    }

    private void startSentinelCountdown() {
        if (isTimerRunning) return;

        if (timerTimeRemainingMs <= 0) {
            computeTelemetry();
        }

        sentinelTimer = new CountDownTimer(timerTimeRemainingMs, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                timerTimeRemainingMs = millisUntilFinished;
                updateTimerDisplay(millisUntilFinished);
            }

            @Override
            public void onFinish() {
                isTimerRunning = false;
                timerTimeRemainingMs = 0;
                updateTimerDisplay(0);
                triggerSentinelAlarm();
                btnStartSentinel.setEnabled(true);
                btnStopSentinel.setEnabled(false);
            }
        }.start();

        isTimerRunning = true;
        btnStartSentinel.setEnabled(false);
        btnStopSentinel.setEnabled(true);
        Toast.makeText(this, "Sentinel tooling timer armed!", Toast.LENGTH_SHORT).show();
    }

    private void stopSentinelCountdown() {
        if (sentinelTimer != null) {
            sentinelTimer.cancel();
            sentinelTimer = null;
        }
        isTimerRunning = false;
        btnStartSentinel.setEnabled(true);
        btnStopSentinel.setEnabled(false);
        computeTelemetry(); // Reset timer back to full calculation
    }

    private void updateTimerDisplay(long millis) {
        long totalSeconds = millis / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        tvTimerCountdown.setText(String.format(Locale.US, "%02d:%02d", minutes, seconds));
    }

    private void triggerSentinelAlarm() {
        tvSentinelStatus.setText("TOOLING WINDOW CLOSED: Bead skinning active! Cease smoothing.");

        // Haptic pulse alert
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 300, 150, 300, 150, 500}, -1));
            } else {
                vibrator.vibrate(800);
            }
        }

        // Play standard notification chime
        try {
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            Ringtone r = RingtoneManager.getRingtone(getApplicationContext(), alarmUri);
            if (r != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    r.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build());
                }
                r.play();
            }
        } catch (Exception ignored) {}

        Toast.makeText(this, "Sentinel Alarm: Tooling Window Expired!", Toast.LENGTH_LONG).show();
    }

    private void resetDefaults() {
        etJointWidth.setText("0.25");
        etJointDepth.setText("0.25");
        etJointLength.setText("20.0");
        rgSealantType.check(R.id.rbSilicone);
        sbTemperature.setProgress(42); // 72°F
        sbHumidity.setProgress(50);
        stopSentinelCountdown();
        computeTelemetry();
    }

    private String buildTelemetryReport() {
        return "--- CAULK BEAD & SKIN SENTINEL TELEMETRY ---\n" +
                "Sealant: " + getSelectedSealantName() + "\n" +
                "Joint Dimensions: " + etJointWidth.getText() + "\" W x " +
                etJointDepth.getText() + "\" D x " + etJointLength.getText() + "' L\n" +
                "Environment: " + tvTempDisplay.getText() + " | " + tvHumidityDisplay.getText() + " RH\n" +
                "--------------------------------------------\n" +
                "Vol/Linear Foot: " + tvCalcVolPerLinearFoot.getText() + "\n" +
                "Total Required: " + tvCalcTotalVolume.getText() + "\n" +
                "Cartridges Needed: " + tvCalcCartridgesNeeded.getText() + "\n" +
                "Tooling Window: " + tvCalcToolingWindow.getText() + "\n" +
                "Skin Over Time: " + tvCalcSkinTime.getText() + "\n" +
                "Clamp/Fixture Hold: " + tvCalcClampTime.getText() + "\n" +
                "Full Cure Depth: " + tvCalcFullCure.getText() + "\n" +
                "Guidance: " + tvSentinelStatus.getText() + "\n" +
                "Timestamp: " + System.currentTimeMillis();
    }

    private void shareSummary() {
        String report = buildTelemetryReport();
        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.putExtra(Intent.EXTRA_SUBJECT, "Caulk Bead & Skin Sentinel Telemetry");
        sendIntent.putExtra(Intent.EXTRA_TEXT, report);
        startActivity(Intent.createChooser(sendIntent, "Export Caulk Telemetry via"));
    }

    private void copySummaryToClipboard() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("Caulk Sentinel Telemetry", buildTelemetryReport());
        if (clipboard != null) {
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Telemetry copied to clipboard!", Toast.LENGTH_SHORT).show();
        }
    }

    private void initMonetization() {
        boolean isPro = prefs.getBoolean(KEY_IS_PRO, false);
        if (isPro) {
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
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                computeTelemetry();
                return true;
            } else if (keyCode == KeyEvent.KEYCODE_SPACE) {
                if (isTimerRunning) {
                    stopSentinelCountdown();
                } else {
                    startSentinelCountdown();
                }
                return true;
            } else if (keyCode == KeyEvent.KEYCODE_PLUS || keyCode == KeyEvent.KEYCODE_NUMPAD_ADD) {
                sbTemperature.setProgress(Math.min(sbTemperature.getMax(), sbTemperature.getProgress() + 2));
                return true;
            } else if (keyCode == KeyEvent.KEYCODE_MINUS || keyCode == KeyEvent.KEYCODE_NUMPAD_SUBTRACT) {
                sbTemperature.setProgress(Math.max(0, sbTemperature.getProgress() - 2));
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Retains full interactive state dynamically without window reset
    }

    @Override
    protected void onDestroy() {
        if (sentinelTimer != null) {
            sentinelTimer.cancel();
            sentinelTimer = null;
        }
        super.onDestroy();
    }

    private double parseDoubleOrDefault(String input, double fallback) {
        try {
            return Double.parseDouble(input);
        } catch (Exception e) {
            return fallback;
        }
    }
}
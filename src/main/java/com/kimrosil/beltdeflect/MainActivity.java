package com.kimrosil.beltdeflect;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "belt-deflect_prefs";
    private static final String KEY_THEME_MODE = "pref_theme_mode"; // 0=Auto, 1=Light, 2=Dark
    private static final int RECORD_AUDIO_REQ = 101;

    // Belt Profiles
    public static final int PROFILE_CLASSICAL_A = 0;
    public static final int PROFILE_CLASSICAL_B = 1;
    public static final int PROFILE_CLASSICAL_C = 2;
    public static final int PROFILE_WEDGE_3V = 3;
    public static final int PROFILE_WEDGE_5V = 4;
    public static final int PROFILE_MICRO_V_PK = 5;

    // State Variables
    private int selectedProfile = PROFILE_CLASSICAL_B;
    private double spanMm = 450.0;
    private double smallDiaMm = 90.0;
    private double largeDiaMm = 180.0;
    private boolean isListening = false;
    private boolean isTargetLocked = false;
    private float targetFrequencyHz = 52.0f;
    private float currentFrequencyHz = 0.0f;

    // Computed Output Cache
    private double calculatedDeflectionMm = 0.0;
    private double forceNewMinN = 0.0;
    private double forceNewMaxN = 0.0;
    private double forceRunInMinN = 0.0;
    private double forceRunInMaxN = 0.0;
    private double wrapAngleDeg = 180.0;

    // Audio & FFT Worker
    private AudioRecord audioRecord;
    private Thread audioThread;
    private boolean audioRunning = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private DatabaseHelper databaseHelper;

    // Views
    private ImageButton btnThemeToggle;
    private ImageButton btnQuickPresets;
    private Button btnProfileA, btnProfileB, btnProfileC, btnProfile3V, btnProfile5V, btnProfilePK;
    private EditText etSpanLength, etSmallPulley, etLargePulley;
    private Button btnSpanMinus, btnSpanPlus;
    private Button btnSmallMinus, btnSmallPlus;
    private Button btnLargeMinus, btnLargePlus;
    private Button btnCalculate;
    private Button btnToggleAudio;
    private Button btnAcousticMode;
    private Button btnSheaveCatalog;
    private Button btnResetDefaults;
    private Button btnShareReport;

    private BeltResonanceGaugeView gaugeView;
    private BeltDeflectionDiagramView diagramView;

    // Telemetry text views
    private TextView tvDeflectionMm, tvDeflectionIn;
    private TextView tvForceNewN, tvForceNewLbf;
    private TextView tvForceRunInN, tvForceRunInLbf;
    private TextView tvTargetResonanceHz, tvWrapAngleDeg;
    private TextView tvDominantHz, tvAudioLockBadge;
    private LinearLayout llEmptyState, llActiveState, llResultCards;
    private ScrollView mainScrollView;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int themeMode = prefs.getInt(KEY_THEME_MODE, 0); // 0=Auto, 1=Light, 2=Dark
        int targetNightMode = Configuration.UI_MODE_NIGHT_UNDEFINED;

        if (themeMode == 1) {
            targetNightMode = Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            targetNightMode = Configuration.UI_MODE_NIGHT_YES;
        } else {
            try {
                int systemUiMode = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
                if (systemUiMode == 2) {
                    targetNightMode = Configuration.UI_MODE_NIGHT_YES;
                } else if (systemUiMode == 1) {
                    targetNightMode = Configuration.UI_MODE_NIGHT_NO;
                }
            } catch (Exception ignored) {
            }
        }

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        if (targetNightMode != Configuration.UI_MODE_NIGHT_UNDEFINED) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | targetNightMode;
        }
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        databaseHelper = new DatabaseHelper(this);
        initViews();
        setupListeners();
        loadSavedPreferences();
        updateThemeButtonLabel();
        updateProfileChipsUI();
        recalculateAll(false);
    }

    private void initViews() {
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        btnQuickPresets = findViewById(R.id.btnQuickPresets);

        gaugeView = findViewById(R.id.gaugeView);
        diagramView = findViewById(R.id.diagramView);

        btnProfileA = findViewById(R.id.btnProfileA);
        btnProfileB = findViewById(R.id.btnProfileB);
        btnProfileC = findViewById(R.id.btnProfileC);
        btnProfile3V = findViewById(R.id.btnProfile3V);
        btnProfile5V = findViewById(R.id.btnProfile5V);
        btnProfilePK = findViewById(R.id.btnProfilePK);

        etSpanLength = findViewById(R.id.etSpanLength);
        etSmallPulley = findViewById(R.id.etSmallPulley);
        etLargePulley = findViewById(R.id.etLargePulley);

        btnSpanMinus = findViewById(R.id.btnSpanMinus);
        btnSpanPlus = findViewById(R.id.btnSpanPlus);
        btnSmallMinus = findViewById(R.id.btnSmallMinus);
        btnSmallPlus = findViewById(R.id.btnSmallPlus);
        btnLargeMinus = findViewById(R.id.btnLargeMinus);
        btnLargePlus = findViewById(R.id.btnLargePlus);

        btnCalculate = findViewById(R.id.btnCalculate);
        btnToggleAudio = findViewById(R.id.btnToggleAudio);
        btnAcousticMode = findViewById(R.id.btnAcousticMode);
        btnSheaveCatalog = findViewById(R.id.btnSheaveCatalog);
        btnResetDefaults = findViewById(R.id.btnResetDefaults);
        btnShareReport = findViewById(R.id.btnShareReport);

        tvDeflectionMm = findViewById(R.id.tvDeflectionMm);
        tvDeflectionIn = findViewById(R.id.tvDeflectionIn);
        tvForceNewN = findViewById(R.id.tvForceNewN);
        tvForceNewLbf = findViewById(R.id.tvForceNewLbf);
        tvForceRunInN = findViewById(R.id.tvForceRunInN);
        tvForceRunInLbf = findViewById(R.id.tvForceRunInLbf);
        tvTargetResonanceHz = findViewById(R.id.tvTargetResonanceHz);
        tvWrapAngleDeg = findViewById(R.id.tvWrapAngleDeg);
        tvDominantHz = findViewById(R.id.tvDominantHz);
        tvAudioLockBadge = findViewById(R.id.tvAudioLockBadge);

        llEmptyState = findViewById(R.id.llEmptyState);
        llActiveState = findViewById(R.id.llActiveState);
        llResultCards = findViewById(R.id.llResultCards);
        mainScrollView = findViewById(R.id.mainScrollView);

        if (gaugeView != null) {
            gaugeView.setContentDescription("Dominant vibration frequency gauge displaying Hz and target lock");
            gaugeView.setOnTargetFrequencyChangedListener(new BeltResonanceGaugeView.OnTargetFrequencyChangedListener() {
                @Override
                public void onTargetChanged(float newHz) {
                    targetFrequencyHz = newHz;
                    if (tvTargetResonanceHz != null) {
                        tvTargetResonanceHz.setText(String.format(Locale.US, "%.1f Hz", targetFrequencyHz));
                    }
                }
            });
        }
        if (btnToggleAudio != null) {
            btnToggleAudio.setContentDescription("Start acoustic pluck frequency capture");
        }
    }

    private void setupListeners() {
        btnThemeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                cycleThemeMode();
            }
        });

        btnQuickPresets.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                openQuickTileDialog();
            }
        });

        View.OnClickListener profileClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                int id = v.getId();
                if (id == R.id.btnProfileA) selectedProfile = PROFILE_CLASSICAL_A;
                else if (id == R.id.btnProfileB) selectedProfile = PROFILE_CLASSICAL_B;
                else if (id == R.id.btnProfileC) selectedProfile = PROFILE_CLASSICAL_C;
                else if (id == R.id.btnProfile3V) selectedProfile = PROFILE_WEDGE_3V;
                else if (id == R.id.btnProfile5V) selectedProfile = PROFILE_WEDGE_5V;
                else if (id == R.id.btnProfilePK) selectedProfile = PROFILE_MICRO_V_PK;

                applyProfileDefaults(selectedProfile);
                updateProfileChipsUI();
                recalculateAll(true);
            }
        };

        btnProfileA.setOnClickListener(profileClickListener);
        btnProfileB.setOnClickListener(profileClickListener);
        btnProfileC.setOnClickListener(profileClickListener);
        btnProfile3V.setOnClickListener(profileClickListener);
        btnProfile5V.setOnClickListener(profileClickListener);
        btnProfilePK.setOnClickListener(profileClickListener);

        setupStepper(btnSpanMinus, btnSpanPlus, etSpanLength, -10.0, 10.0, 50.0, 3500.0);
        setupStepper(btnSmallMinus, btnSmallPlus, etSmallPulley, -5.0, 5.0, 30.0, 1200.0);
        setupStepper(btnLargeMinus, btnLargePlus, etLargePulley, -5.0, 5.0, 30.0, 2000.0);

        setupDefensiveTextWatcher(etSpanLength);
        setupDefensiveTextWatcher(etSmallPulley);
        setupDefensiveTextWatcher(etLargePulley);

        btnCalculate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                dismissKeyboard(v);
                recalculateAll(true);
                Toast.makeText(MainActivity.this, "Drive specs calculated and saved", Toast.LENGTH_SHORT).show();
            }
        });

        btnToggleAudio.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                toggleAudioCapture();
            }
        });

        btnAcousticMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                Intent intent = new Intent(MainActivity.this, AcousticPluckActivity.class);
                intent.putExtra("EXTRA_TARGET_HZ", targetFrequencyHz);
                intent.putExtra("EXTRA_SPAN_MM", spanMm);
                intent.putExtra("EXTRA_DEFLECTION_MM", calculatedDeflectionMm);
                startActivity(intent);
            }
        });

        btnSheaveCatalog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                openSheaveCatalogDialog();
            }
        });

        btnResetDefaults.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                applyProfileDefaults(selectedProfile);
                recalculateAll(true);
            }
        });

        btnShareReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                shareCalculationReport();
            }
        });
    }

    private void setupStepper(Button btnMinus, Button btnPlus, final EditText et, final double deltaMinus, final double deltaPlus, final double minVal, final double maxVal) {
        attachAutoRepeat(btnMinus, et, deltaMinus, minVal, maxVal);
        attachAutoRepeat(btnPlus, et, deltaPlus, minVal, maxVal);
    }

    private void attachAutoRepeat(final View btn, final EditText et, final double delta, final double minVal, final double maxVal) {
        btn.setOnTouchListener(new View.OnTouchListener() {
            private final Handler repeatHandler = new Handler(Looper.getMainLooper());
            private int repeatInterval = 120;
            private final Runnable repeatRunnable = new Runnable() {
                @Override
                public void run() {
                    btn.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    adjustNumericField(et, delta, minVal, maxVal);
                    if (repeatInterval > 40) {
                        repeatInterval -= 15;
                    }
                    repeatHandler.postDelayed(this, repeatInterval);
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        adjustNumericField(et, delta, minVal, maxVal);
                        repeatInterval = 120;
                        repeatHandler.postDelayed(repeatRunnable, 350);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        repeatHandler.removeCallbacks(repeatRunnable);
                        return true;
                }
                return false;
            }
        });
    }

    private void adjustNumericField(EditText et, double delta, double min, double max) {
        String s = et.getText().toString().trim();
        double val = min;
        try {
            if (!TextUtils.isEmpty(s)) {
                val = Double.parseDouble(s);
            }
        } catch (NumberFormatException ignored) {
        }
        val += delta;
        if (val < min) val = min;
        if (val > max) val = max;
        et.setText(String.format(Locale.US, "%.1f", val));
        recalculateAll(false);
    }

    private void setupDefensiveTextWatcher(final EditText et) {
        et.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                recalculateAll(false);
            }
        });
        et.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                    dismissKeyboard(v);
                    recalculateAll(true);
                    return true;
                }
                return false;
            }
        });
    }

    private void dismissKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && v != null) {
            imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        }
    }

    private void applyProfileDefaults(int profile) {
        TensionCalculatorEngine.BeltProfileData data = TensionCalculatorEngine.getProfileDefaults(profile);
        spanMm = data.defaultSpanMm;
        smallDiaMm = data.defaultSmallPulleyMm;
        largeDiaMm = data.defaultLargePulleyMm;

        etSpanLength.setText(String.format(Locale.US, "%.1f", spanMm));
        etSmallPulley.setText(String.format(Locale.US, "%.1f", smallDiaMm));
        etLargePulley.setText(String.format(Locale.US, "%.1f", largeDiaMm));
    }

    private void updateProfileChipsUI() {
        Button[] chips = {btnProfileA, btnProfileB, btnProfileC, btnProfile3V, btnProfile5V, btnProfilePK};
        for (int i = 0; i < chips.length; i++) {
            if (chips[i] != null) {
                if (i == selectedProfile) {
                    chips[i].setBackgroundResource(R.drawable.chip_active);
                    chips[i].setTextColor(Color.WHITE);
                } else {
                    chips[i].setBackgroundResource(R.drawable.chip_inactive);
                    chips[i].setTextColor(Color.parseColor("#94A3B8"));
                }
            }
        }
    }

    private void recalculateAll(boolean persist) {
        String spanStr = etSpanLength.getText().toString().trim();
        String smallStr = etSmallPulley.getText().toString().trim();
        String largeStr = etLargePulley.getText().toString().trim();

        if (TextUtils.isEmpty(spanStr) || TextUtils.isEmpty(smallStr) || TextUtils.isEmpty(largeStr)) {
            showEmptyState(true);
            return;
        }

        try {
            spanMm = Double.parseDouble(spanStr);
            smallDiaMm = Double.parseDouble(smallStr);
            largeDiaMm = Double.parseDouble(largeStr);
        } catch (NumberFormatException e) {
            showEmptyState(true);
            return;
        }

        // Clamp safeguards
        if (spanMm < 50.0) spanMm = 50.0;
        if (spanMm > 3500.0) spanMm = 3500.0;
        if (smallDiaMm < 25.0) smallDiaMm = 25.0;
        if (largeDiaMm < smallDiaMm) largeDiaMm = smallDiaMm;

        showEmptyState(false);

        TensionCalculatorEngine.DeflectionResult res = TensionCalculatorEngine.calculateDeflection(
                selectedProfile, spanMm, smallDiaMm, largeDiaMm);

        calculatedDeflectionMm = res.deflectionDistanceMm;
        forceNewMinN = res.forceNewMinN;
        forceNewMaxN = res.forceNewMaxN;
        forceRunInMinN = res.forceRunInMinN;
        forceRunInMaxN = res.forceRunInMaxN;
        targetFrequencyHz = (float) res.resonanceFrequencyHz;
        wrapAngleDeg = res.wrapAngleDeg;

        // Populate Telemetry Stacked Displays
        double deflectionIn = calculatedDeflectionMm / 25.4;
        tvDeflectionMm.setText(String.format(Locale.US, "%.2f mm", calculatedDeflectionMm));
        tvDeflectionIn.setText(String.format(Locale.US, "(Span/64 = %.3f in)", deflectionIn));

        double forceNewMinLbf = forceNewMinN * 0.224809;
        double forceNewMaxLbf = forceNewMaxN * 0.224809;
        tvForceNewN.setText(String.format(Locale.US, "%.1f - %.1f N", forceNewMinN, forceNewMaxN));
        tvForceNewLbf.setText(String.format(Locale.US, "%.1f - %.1f lbf (New)", forceNewMinLbf, forceNewMaxLbf));

        double forceRunMinLbf = forceRunInMinN * 0.224809;
        double forceRunMaxLbf = forceRunInMaxN * 0.224809;
        tvForceRunInN.setText(String.format(Locale.US, "%.1f - %.1f N", forceRunInMinN, forceRunInMaxN));
        tvForceRunInLbf.setText(String.format(Locale.US, "%.1f - %.1f lbf (Run-In)", forceRunMinLbf, forceRunMaxLbf));

        tvTargetResonanceHz.setText(String.format(Locale.US, "%.1f Hz", targetFrequencyHz));
        tvWrapAngleDeg.setText(String.format(Locale.US, "Wrap: %.0f°", wrapAngleDeg));

        if (gaugeView != null) {
            gaugeView.setTargetFrequency(targetFrequencyHz);
        }
        if (diagramView != null) {
            diagramView.updateDriveGeometry(spanMm, smallDiaMm, largeDiaMm, calculatedDeflectionMm);
        }

        savePreferences();

        if (persist && databaseHelper != null) {
            databaseHelper.saveCalculation(
                    TensionCalculatorEngine.getProfileName(selectedProfile),
                    spanMm, smallDiaMm, largeDiaMm,
                    calculatedDeflectionMm, forceNewMinN, forceNewMaxN,
                    targetFrequencyHz);
        }
    }

    private void showEmptyState(boolean empty) {
        if (llEmptyState != null && llActiveState != null && llResultCards != null) {
            if (empty) {
                llEmptyState.setVisibility(View.VISIBLE);
                llActiveState.setVisibility(View.GONE);
                llResultCards.setVisibility(View.GONE);
            } else {
                llEmptyState.setVisibility(View.GONE);
                llActiveState.setVisibility(View.VISIBLE);
                llResultCards.setVisibility(View.VISIBLE);
            }
        }
    }

    private void toggleAudioCapture() {
        if (isListening) {
            stopAudioCapture();
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, RECORD_AUDIO_REQ);
                    return;
                }
            }
            startAudioCapture();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == RECORD_AUDIO_REQ) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startAudioCapture();
            } else {
                Toast.makeText(this, "Microphone access is needed for acoustic pluck measurement", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void startAudioCapture() {
        int sampleRate = 44100;
        int bufferSize = AudioRecord.getMinBufferSize(sampleRate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);

        if (bufferSize <= 0) bufferSize = 4096;
        int fftSize = 4096; // 44100 / 4096 gives ~10.7 Hz resolution, refined via interpolation

        try {
            audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
                    sampleRate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(bufferSize, fftSize * 2));

            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                Toast.makeText(this, "Audio input not initialized", Toast.LENGTH_SHORT).show();
                return;
            }

            audioRecord.startRecording();
            audioRunning = true;
            isListening = true;
            btnToggleAudio.setText("STOP ACOUSTIC LISTENER");
            btnToggleAudio.setBackgroundResource(R.drawable.btn_m3_outlined);

            audioThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    short[] audioBuffer = new short[fftSize];
                    double[] real = new double[fftSize];
                    double[] imag = new double[fftSize];

                    while (audioRunning) {
                        int read = audioRecord.read(audioBuffer, 0, fftSize);
                        if (read > 0) {
                            for (int i = 0; i < read; i++) {
                                // Hanning Window
                                double window = 0.5 * (1.0 - Math.cos((2.0 * Math.PI * i) / (read - 1)));
                                real[i] = (audioBuffer[i] / 32768.0) * window;
                                imag[i] = 0.0;
                            }
                            for (int i = read; i < fftSize; i++) {
                                real[i] = 0.0;
                                imag[i] = 0.0;
                            }

                            AcousticFftProcessor.fft(real, imag);

                            final float peakHz = AcousticFftProcessor.findDominantFrequency(real, imag, sampleRate, 10.0f, 400.0f);
                            final float[] magnitudes = AcousticFftProcessor.calculateSpectrumMagnitudes(real, imag, 12);

                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    onFrequencyDetected(peakHz, magnitudes);
                                }
                            });
                        }
                        try {
                            Thread.sleep(60);
                        } catch (InterruptedException e) {
                            break;
                        }
                    }
                }
            });
            audioThread.start();
        } catch (SecurityException se) {
            Toast.makeText(this, "Audio permission denied", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not start audio listener: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void stopAudioCapture() {
        audioRunning = false;
        isListening = false;
        if (audioThread != null) {
            audioThread.interrupt();
            audioThread = null;
        }
        if (audioRecord != null) {
            try {
                if (audioRecord.getState() == AudioRecord.STATE_INITIALIZED) {
                    audioRecord.stop();
                }
                audioRecord.release();
            } catch (Exception ignored) {}
            audioRecord = null;
        }
        btnToggleAudio.setText("START ACOUSTIC PLUCK GAUGE");
        btnToggleAudio.setBackgroundResource(R.drawable.btn_m3_primary);
        if (tvAudioLockBadge != null) {
            tvAudioLockBadge.setText("IDLE");
            tvAudioLockBadge.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    private void onFrequencyDetected(float hz, float[] spectrum) {
        currentFrequencyHz = hz;
        if (tvDominantHz != null) {
            if (hz > 5.0f) {
                tvDominantHz.setText(String.format(Locale.US, "%.1f Hz", hz));
            } else {
                tvDominantHz.setText("-- Hz");
            }
        }

        if (gaugeView != null) {
            gaugeView.setCurrentFrequency(hz);
            gaugeView.setSpectrumLevels(spectrum);
        }

        // Blind haptic feedback threshold match (+/- 1.5 Hz)
        if (hz >= 10.0f && Math.abs(hz - targetFrequencyHz) <= 1.5f) {
            if (!isTargetLocked) {
                isTargetLocked = true;
                if (tvAudioLockBadge != null) {
                    tvAudioLockBadge.setText(String.format(Locale.US, "TARGET MATCH (%.1f Hz)", hz));
                    tvAudioLockBadge.setTextColor(Color.parseColor("#10B981"));
                }
                vibrateLockPulse();
            }
        } else {
            isTargetLocked = false;
            if (tvAudioLockBadge != null) {
                if (hz > 10.0f) {
                    float diff = hz - targetFrequencyHz;
                    String sign = diff > 0 ? "+" : "";
                    tvAudioLockBadge.setText(String.format(Locale.US, "MEASURING (%s%.1f Hz)", sign, diff));
                    tvAudioLockBadge.setTextColor(Color.parseColor("#38BDF8"));
                } else {
                    tvAudioLockBadge.setText("IDLE (PLUCK BELT)");
                    tvAudioLockBadge.setTextColor(Color.parseColor("#94A3B8"));
                }
            }
        }
    }

    private void vibrateLockPulse() {
        if (gaugeView != null) {
            gaugeView.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        }
        try {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pattern = {0, 100, 60, 140};
                vibrator.vibrate(pattern, -1);
            }
        } catch (Exception ignored) {
        }
    }

    private void cycleThemeMode() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int current = prefs.getInt(KEY_THEME_MODE, 0);
        int next = (current + 1) % 3;
        prefs.edit().putInt(KEY_THEME_MODE, next).apply();
        recreate();
    }

    private void updateThemeButtonLabel() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int current = prefs.getInt(KEY_THEME_MODE, 0);
        String label = "Auto Theme";
        if (current == 1) label = "Light Theme";
        else if (current == 2) label = "Dark Theme";
        btnThemeToggle.setContentDescription(label);
    }

    private void openQuickTileDialog() {
        Intent intent = new Intent(this, QuickTileDialogActivity.class);
        intent.putExtra("EXTRA_TARGET_HZ", targetFrequencyHz);
        intent.putExtra("EXTRA_DEFLECT_FORCE", String.format(Locale.US, "%.1f - %.1f N", forceRunInMinN, forceRunInMaxN));
        startActivity(intent);
    }

    private void openSheaveCatalogDialog() {
        SheaveCatalogDialog dialog = new SheaveCatalogDialog(this, databaseHelper, new SheaveCatalogDialog.OnSheaveSelectedListener() {
            @Override
            public void onSheaveSelected(double pitchDiaMm, String profile) {
                etSmallPulley.setText(String.format(Locale.US, "%.1f", pitchDiaMm));
                recalculateAll(true);
            }
        });
        dialog.show();
    }

    private void shareCalculationReport() {
        String report = String.format(Locale.US,
                "BeltDeflect Field Report\n" +
                "Profile: %s\n" +
                "Center Span: %.1f mm\n" +
                "Sheaves: %.1f mm / %.1f mm (Wrap: %.0f°)\n" +
                "Deflection Target: %.2f mm (Span/64)\n" +
                "Deflection Force (Run-In): %.1f - %.1f N (%.1f - %.1f lbf)\n" +
                "Deflection Force (New): %.1f - %.1f N (%.1f - %.1f lbf)\n" +
                "Target Pluck Resonance: %.1f Hz\n" +
                "Generated by BeltDeflect Offline HUD",
                TensionCalculatorEngine.getProfileName(selectedProfile),
                spanMm, smallDiaMm, largeDiaMm, wrapAngleDeg,
                calculatedDeflectionMm,
                forceRunInMinN, forceRunInMaxN, forceRunInMinN * 0.224809, forceRunInMaxN * 0.224809,
                forceNewMinN, forceNewMaxN, forceNewMinN * 0.224809, forceNewMaxN * 0.224809,
                targetFrequencyHz);

        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_SUBJECT, "BeltDeflect Service Specification");
        share.putExtra(Intent.EXTRA_TEXT, report);
        startActivity(Intent.createChooser(share, "Share BeltDeflect Report"));
    }

    private void loadSavedPreferences() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        selectedProfile = prefs.getInt("key_profile", PROFILE_CLASSICAL_B);
        spanMm = Double.longBitsToDouble(prefs.getLong("key_span", Double.doubleToLongBits(450.0)));
        smallDiaMm = Double.longBitsToDouble(prefs.getLong("key_small_dia", Double.doubleToLongBits(90.0)));
        largeDiaMm = Double.longBitsToDouble(prefs.getLong("key_large_dia", Double.doubleToLongBits(180.0)));

        etSpanLength.setText(String.format(Locale.US, "%.1f", spanMm));
        etSmallPulley.setText(String.format(Locale.US, "%.1f", smallDiaMm));
        etLargePulley.setText(String.format(Locale.US, "%.1f", largeDiaMm));
    }

    private void savePreferences() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit()
                .putInt("key_profile", selectedProfile)
                .putLong("key_span", Double.doubleToLongBits(spanMm))
                .putLong("key_small_dia", Double.doubleToLongBits(smallDiaMm))
                .putLong("key_large_dia", Double.doubleToLongBits(largeDiaMm))
                .putFloat("key_last_target_hz", targetFrequencyHz)
                .putString("key_last_force", String.format(Locale.US, "%.1f - %.1f N", forceRunInMinN, forceRunInMaxN))
                .apply();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                recalculateAll(true);
                return true;
            } else if (code == KeyEvent.KEYCODE_SPACE) {
                toggleAudioCapture();
                return true;
            } else if (code == KeyEvent.KEYCODE_ESCAPE) {
                applyProfileDefaults(selectedProfile);
                recalculateAll(true);
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Retain view tree without tearing down audio recording thread
        if (diagramView != null) {
            diagramView.invalidate();
        }
        if (gaugeView != null) {
            gaugeView.invalidate();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (isListening) {
            stopAudioCapture();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopAudioCapture();
        if (databaseHelper != null) {
            databaseHelper.close();
        }
    }
}
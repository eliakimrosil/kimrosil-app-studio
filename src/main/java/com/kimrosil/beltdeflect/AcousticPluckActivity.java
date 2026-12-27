package com.kimrosil.beltdeflect;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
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
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class AcousticPluckActivity extends Activity {

    private static final String PREFS_NAME = "belt-deflect_prefs";
    private static final String KEY_THEME_MODE = "pref_theme_mode";
    private static final int RECORD_AUDIO_REQ = 201;

    private BeltResonanceGaugeView gaugeView;
    private Button btnListenToggle;
    private Button btnLockTarget;
    private ImageButton btnBack;
    private TextView tvCurrentHz;
    private TextView tvTargetHz;
    private TextView tvToleranceBadge;

    private float targetFrequencyHz = 52.0f;
    private float currentFrequencyHz = 0.0f;
    private boolean isListening = false;
    private boolean isTargetLocked = false;

    private AudioRecord audioRecord;
    private Thread audioThread;
    private boolean audioRunning = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int themeMode = prefs.getInt(KEY_THEME_MODE, 0);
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
        setContentView(R.layout.activity_acoustic_pluck);

        targetFrequencyHz = getIntent().getFloatExtra("EXTRA_TARGET_HZ", 52.0f);

        gaugeView = findViewById(R.id.gaugeView);
        btnListenToggle = findViewById(R.id.btnListenToggle);
        btnLockTarget = findViewById(R.id.btnLockTarget);
        btnBack = findViewById(R.id.btnBack);
        tvCurrentHz = findViewById(R.id.tvCurrentHz);
        tvTargetHz = findViewById(R.id.tvTargetHz);
        tvToleranceBadge = findViewById(R.id.tvToleranceBadge);

        tvTargetHz.setText(String.format(Locale.US, "%.1f Hz", targetFrequencyHz));
        if (gaugeView != null) {
            gaugeView.setTargetFrequency(targetFrequencyHz);
            gaugeView.setOnTargetFrequencyChangedListener(new BeltResonanceGaugeView.OnTargetFrequencyChangedListener() {
                @Override
                public void onTargetChanged(float newHz) {
                    targetFrequencyHz = newHz;
                    tvTargetHz.setText(String.format(Locale.US, "%.1f Hz", targetFrequencyHz));
                }
            });
        }

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                finish();
            }
        });

        btnListenToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                toggleAudio();
            }
        });

        btnLockTarget.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                if (currentFrequencyHz > 10.0f) {
                    targetFrequencyHz = currentFrequencyHz;
                    tvTargetHz.setText(String.format(Locale.US, "%.1f Hz", targetFrequencyHz));
                    if (gaugeView != null) {
                        gaugeView.setTargetFrequency(targetFrequencyHz);
                    }
                    Toast.makeText(AcousticPluckActivity.this, "Target locked to " + String.format(Locale.US, "%.1f Hz", targetFrequencyHz), Toast.LENGTH_SHORT).show();
                }
            }
        });

        // Start listening only if permission is already granted, otherwise let user initiate via button
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startAudio();
        } else {
            btnListenToggle.setText("START LISTENER");
        }
    }

    private void toggleAudio() {
        if (isListening) {
            stopAudio();
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, RECORD_AUDIO_REQ);
                    return;
                }
            }
            startAudio();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == RECORD_AUDIO_REQ && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startAudio();
        }
    }

    private void startAudio() {
        int sampleRate = 44100;
        int bufferSize = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (bufferSize <= 0) bufferSize = 4096;
        int fftSize = 4096;

        try {
            audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
                    sampleRate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(bufferSize, fftSize * 2));

            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                return;
            }

            audioRecord.startRecording();
            audioRunning = true;
            isListening = true;
            btnListenToggle.setText("STOP LISTENER");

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
                                    handleDetectedFrequency(peakHz, magnitudes);
                                }
                            });
                        }
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException e) {
                            break;
                        }
                    }
                }
            });
            audioThread.start();
        } catch (Exception e) {
            Toast.makeText(this, "Audio error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void stopAudio() {
        audioRunning = false;
        isListening = false;
        if (audioThread != null) {
            audioThread.interrupt();
            audioThread = null;
        }
        if (audioRecord != null) {
            try {
                if (audioRecord.getState() == AudioRecord.STATE_INITIALIZED) audioRecord.stop();
                audioRecord.release();
            } catch (Exception ignored) {}
            audioRecord = null;
        }
        btnListenToggle.setText("START LISTENER");
    }

    private void handleDetectedFrequency(float hz, float[] spectrum) {
        currentFrequencyHz = hz;
        if (hz > 5.0f) {
            tvCurrentHz.setText(String.format(Locale.US, "%.1f Hz", hz));
        } else {
            tvCurrentHz.setText("-- Hz");
        }

        if (gaugeView != null) {
            gaugeView.setCurrentFrequency(hz);
            gaugeView.setSpectrumLevels(spectrum);
        }

        if (hz >= 10.0f && Math.abs(hz - targetFrequencyHz) <= 1.5f) {
            if (!isTargetLocked) {
                isTargetLocked = true;
                tvToleranceBadge.setText("PERFECT TENSION MATCH");
                tvToleranceBadge.setTextColor(Color.parseColor("#10B981"));
                vibrateBlindConfirm();
            }
        } else {
            isTargetLocked = false;
            float diff = hz - targetFrequencyHz;
            if (hz < 10.0f) {
                tvToleranceBadge.setText("PLUCK BELT TO MEASURE");
                tvToleranceBadge.setTextColor(Color.parseColor("#94A3B8"));
            } else if (diff < -1.5f) {
                tvToleranceBadge.setText(String.format(Locale.US, "TOO LOOSE (%.1f Hz LOW)", Math.abs(diff)));
                tvToleranceBadge.setTextColor(Color.parseColor("#F59E0B"));
            } else {
                tvToleranceBadge.setText(String.format(Locale.US, "TOO TIGHT (%.1f Hz HIGH)", diff));
                tvToleranceBadge.setTextColor(Color.parseColor("#EF4444"));
            }
        }
    }

    private void vibrateBlindConfirm() {
        if (gaugeView != null) {
            gaugeView.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        }
        try {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pattern = {0, 100, 60, 150};
                vibrator.vibrate(pattern, -1);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getKeyCode() == KeyEvent.KEYCODE_SPACE) {
            toggleAudio();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopAudio();
    }
}
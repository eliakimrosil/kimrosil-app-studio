package com.kimrosil.beltdeflect;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.util.Locale;

public class QuickTileDialogActivity extends Activity {

    private static final String PREFS_NAME = "belt-deflect_prefs";

    private TextView tvTileTargetHz;
    private TextView tvTileDeflectForce;
    private Button btnDismissTile;
    private BeltResonanceGaugeView miniGaugeView;

    private float targetHz = 52.0f;
    private String deflectForce = "21.0 - 32.0 N";
    private boolean isListening = false;
    private AudioRecord audioRecord;
    private Thread audioThread;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quick_tile_dialog);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        targetHz = prefs.getFloat("key_last_target_hz", 52.0f);
        deflectForce = prefs.getString("key_last_force", "21.0 - 32.0 N");

        tvTileTargetHz = findViewById(R.id.tvTileTargetHz);
        tvTileDeflectForce = findViewById(R.id.tvTileDeflectForce);
        btnDismissTile = findViewById(R.id.btnDismissTile);
        miniGaugeView = findViewById(R.id.miniGaugeView);

        tvTileTargetHz.setText(String.format(Locale.US, "%.1f Hz", targetHz));
        tvTileDeflectForce.setText(deflectForce);

        if (miniGaugeView != null) {
            miniGaugeView.setTargetFrequency(targetHz);
        }

        btnDismissTile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                finish();
            }
        });

        startListeningQuick();
    }

    private void startListeningQuick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        int sampleRate = 44100;
        int fftSize = 4096;
        try {
            audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
                    sampleRate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, fftSize * 2);

            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) return;
            audioRecord.startRecording();
            isListening = true;

            audioThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    short[] buf = new short[fftSize];
                    double[] real = new double[fftSize];
                    double[] imag = new double[fftSize];
                    while (isListening) {
                        int read = audioRecord.read(buf, 0, fftSize);
                        if (read > 0) {
                            for (int i = 0; i < read; i++) {
                                double w = 0.5 * (1.0 - Math.cos((2.0 * Math.PI * i) / (read - 1)));
                                real[i] = (buf[i] / 32768.0) * w;
                                imag[i] = 0.0;
                            }
                            for (int i = read; i < fftSize; i++) {
                                real[i] = 0; imag[i] = 0;
                            }
                            AcousticFftProcessor.fft(real, imag);
                            final float peak = AcousticFftProcessor.findDominantFrequency(real, imag, sampleRate, 10.0f, 400.0f);
                            final float[] mags = AcousticFftProcessor.calculateSpectrumMagnitudes(real, imag, 8);
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (miniGaugeView != null) {
                                        miniGaugeView.setCurrentFrequency(peak);
                                        miniGaugeView.setSpectrumLevels(mags);
                                    }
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
        } catch (Exception ignored) {}
    }

    @Override
    protected void onPause() {
        super.onPause();
        isListening = false;
        if (audioThread != null) audioThread.interrupt();
        if (audioRecord != null) {
            try {
                if (audioRecord.getState() == AudioRecord.STATE_INITIALIZED) audioRecord.stop();
                audioRecord.release();
            } catch (Exception ignored) {}
            audioRecord = null;
        }
    }
}
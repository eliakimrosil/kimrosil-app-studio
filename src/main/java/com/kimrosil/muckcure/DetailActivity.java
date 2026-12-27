package com.kimrosil.muckcure;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DetailActivity extends Activity {

    private static final String PREFS_NAME = "muck-cure_prefs";
    private static final String PREF_THEME_MODE = "pref_theme_mode";

    private DatabaseHelper dbHelper;
    private PresetManager presetManager;
    private long sessionId = -1;
    private DatabaseHelper.CureSession session;

    private TextView tvDetailHeader;
    private TextView tvDetailMaterial;
    private TextView tvDetailMicroclimate;
    private TextView tvDetailPotLife;
    private TextView tvDetailInitialSet;
    private TextView tvDetailTooling;
    private TextView tvDetailTimestamp;
    private EditText etDetailNotes;
    private EditText etDetailStatus;
    private Button btnSaveDetail;
    private Button btnExportLog;
    private Button btnDeleteDetail;
    private Button btnBack;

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
        setContentView(R.layout.activity_detail);

        dbHelper = new DatabaseHelper(this);
        presetManager = new PresetManager(this);

        sessionId = getIntent().getLongExtra("EXTRA_ID", -1);
        if (sessionId == -1) {
            Toast.makeText(this, "Invalid Batch Log Identifier", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupLightStatusBar();
        loadSessionData();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvDetailHeader = findViewById(R.id.tvDetailHeader);
        tvDetailMaterial = findViewById(R.id.tvDetailMaterial);
        tvDetailMicroclimate = findViewById(R.id.tvDetailMicroclimate);
        tvDetailPotLife = findViewById(R.id.tvDetailPotLife);
        tvDetailInitialSet = findViewById(R.id.tvDetailInitialSet);
        tvDetailTooling = findViewById(R.id.tvDetailTooling);
        tvDetailTimestamp = findViewById(R.id.tvDetailTimestamp);
        etDetailNotes = findViewById(R.id.etDetailNotes);
        etDetailStatus = findViewById(R.id.etDetailStatus);
        btnSaveDetail = findViewById(R.id.btnSaveDetail);
        btnExportLog = findViewById(R.id.btnExportLog);
        btnDeleteDetail = findViewById(R.id.btnDeleteDetail);

        btnBack.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            finish();
        });

        btnSaveDetail.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            saveChanges();
        });

        btnExportLog.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            exportComplianceLog();
        });

        btnDeleteDetail.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            dbHelper.deleteSession(sessionId);
            Toast.makeText(this, "Batch record deleted.", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void setupLightStatusBar() {
        SharedPreferences sp = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int themeMode = sp.getInt(PREF_THEME_MODE, 0);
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

    private void loadSessionData() {
        session = dbHelper.getSessionById(sessionId);
        if (session == null) {
            Toast.makeText(this, "Record not found.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

        tvDetailHeader.setText(String.format(Locale.US, "Batch QA Log #%d", session.id));
        tvDetailMaterial.setText(String.format(Locale.US, "Material: %s (Mix: %s)", session.materialType, session.mixRatio));
        tvDetailMicroclimate.setText(String.format(Locale.US, "Microclimate: %.1f°F | %.1f%% RH | Mod: %s",
                session.tempF, session.humidityPct, session.additiveMode));
        tvDetailPotLife.setText(String.format(Locale.US, "Allowable Pot Life: %d min", session.potLifeMin));
        tvDetailInitialSet.setText(String.format(Locale.US, "Initial Set Duration: %d min", session.initialSetMin));
        tvDetailTooling.setText(String.format(Locale.US, "Joint Tooling Window: %d min", session.toolingWindowMin));
        tvDetailTimestamp.setText(String.format(Locale.US, "Mixed At: %s", sdf.format(new Date(session.startTimestamp))));

        etDetailStatus.setText(session.status);
        etDetailNotes.setText(session.notes);
    }

    private void saveChanges() {
        String newStatus = etDetailStatus.getText() != null ? etDetailStatus.getText().toString().trim() : "COMPLIANT";
        String newNotes = etDetailNotes.getText() != null ? etDetailNotes.getText().toString().trim() : "";

        if (TextUtils.isEmpty(newStatus)) {
            newStatus = "COMPLIANT";
        }

        boolean updated = dbHelper.updateSessionNotes(sessionId, newNotes, newStatus);
        if (updated) {
            Toast.makeText(this, "Inspection parameters saved.", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Toast.makeText(this, "Failed to update record.", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportComplianceLog() {
        if (!presetManager.isProUser()) {
            Toast.makeText(this, "Batch PDF/CSV export is a Pro feature. Upgrade on main screen.", Toast.LENGTH_LONG).show();
            return;
        }

        if (session == null) return;

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        String report = "=== MUCKCURE ASTM COMPLIANCE INSPECTION LOG ===\n"
                + "Batch ID: #" + session.id + "\n"
                + "Timestamp: " + sdf.format(new Date(session.startTimestamp)) + "\n"
                + "Specification Material: " + session.materialType + "\n"
                + "Mix Ratio: " + session.mixRatio + "\n"
                + "Ambient Microclimate: " + session.tempF + "°F, " + session.humidityPct + "% RH\n"
                + "Chemical Additive: " + session.additiveMode + "\n"
                + "Allowed Pot Life: " + session.potLifeMin + " minutes\n"
                + "Initial Set Time: " + session.initialSetMin + " minutes\n"
                + "Tooling/Strike Window: " + session.toolingWindowMin + " minutes\n"
                + "Compliance Status: " + session.status + "\n"
                + "Inspector Notes: " + session.notes + "\n"
                + "Verified via MuckCure Native Telemetry System.\n";

        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.putExtra(Intent.EXTRA_SUBJECT, "MuckCure Masonry Compliance Log #" + session.id);
        sendIntent.putExtra(Intent.EXTRA_TEXT, report);
        sendIntent.setType("text/plain");

        startActivity(Intent.createChooser(sendIntent, "Export Compliance QA Report"));
    }

    @Override
    protected void onDestroy() {
        if (dbHelper != null) {
            dbHelper.close();
        }
        super.onDestroy();
    }
}
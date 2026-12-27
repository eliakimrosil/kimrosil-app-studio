package com.kimrosil.spurmesh;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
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
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private int mThemeMode = 0; // 0=Auto, 1=Light, 2=Dark
    private boolean isMetricModule = true; // true = Module (mm), false = Diametral Pitch (in)
    private double currentStandardStandard = 1.0; // Module or DP value

    private EditText etTeethPinion;
    private EditText etTeethGear;
    private EditText etPitchParam;
    private Button btnUnitModule;
    private Button btnUnitDP;
    private Button btnThemeToggle;
    private Button btnCompute;
    private Button btnSave;
    private Button btnShare;
    private Button btnReset;

    private LinearLayout llEmptyState;
    private LinearLayout llResultDeck;
    private LinearLayout llHistoryContainer;

    private TextView tvRatioPrimary;
    private TextView tvRatioSecondary;
    private TextView tvCenterDistPrimary;
    private TextView tvCenterDistSecondary;
    private TextView tvPitchDiaPinion;
    private TextView tvPitchDiaGear;
    private TextView tvTipDiaPinion;
    private TextView tvTipDiaGear;
    private TextView tvRootDiaPinion;
    private TextView tvRootDiaGear;
    private TextView tvPitchInputLabel;

    private DatabaseHelper dbHelper;
    private String lastComputedTelemetry = "";

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences("spur-mesh_prefs", MODE_PRIVATE);
        int themeMode = prefs.getInt("pref_theme_mode", 0);
        int nightMode;
        if (themeMode == 1) {
            nightMode = Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            nightMode = Configuration.UI_MODE_NIGHT_YES;
        } else {
            int systemNight = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
            nightMode = (systemNight == 2) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        }
        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightMode;
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SharedPreferences prefs = getSharedPreferences("spur-mesh_prefs", MODE_PRIVATE);
        mThemeMode = prefs.getInt("pref_theme_mode", 0);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);
        setupViews();
        setupThemingAndInsets();
        setupListeners();
        loadHistoryCards();
    }

    private void setupViews() {
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        btnUnitModule = findViewById(R.id.btnUnitModule);
        btnUnitDP = findViewById(R.id.btnUnitDP);
        btnCompute = findViewById(R.id.btnCompute);
        btnSave = findViewById(R.id.btnSave);
        btnShare = findViewById(R.id.btnShare);
        btnReset = findViewById(R.id.btnReset);

        etTeethPinion = findViewById(R.id.etTeethPinion);
        etTeethGear = findViewById(R.id.etTeethGear);
        etPitchParam = findViewById(R.id.etPitchParam);
        tvPitchInputLabel = findViewById(R.id.tvPitchInputLabel);

        llEmptyState = findViewById(R.id.llEmptyState);
        llResultDeck = findViewById(R.id.llResultDeck);
        llHistoryContainer = findViewById(R.id.llHistoryContainer);

        tvRatioPrimary = findViewById(R.id.tvRatioPrimary);
        tvRatioSecondary = findViewById(R.id.tvRatioSecondary);
        tvCenterDistPrimary = findViewById(R.id.tvCenterDistPrimary);
        tvCenterDistSecondary = findViewById(R.id.tvCenterDistSecondary);
        tvPitchDiaPinion = findViewById(R.id.tvPitchDiaPinion);
        tvPitchDiaGear = findViewById(R.id.tvPitchDiaGear);
        tvTipDiaPinion = findViewById(R.id.tvTipDiaPinion);
        tvTipDiaGear = findViewById(R.id.tvTipDiaGear);
        tvRootDiaPinion = findViewById(R.id.tvRootDiaPinion);
        tvRootDiaGear = findViewById(R.id.tvRootDiaGear);

        etPitchParam.setText("1.0");
        etTeethPinion.setText("16");
        etTeethGear.setText("48");
    }

    private void setupThemingAndInsets() {
        if (mThemeMode == 1) {
            btnThemeToggle.setText("LIGHT");
        } else if (mThemeMode == 2) {
            btnThemeToggle.setText("DARK");
        } else {
            btnThemeToggle.setText("AUTO");
        }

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

    private void setupListeners() {
        btnThemeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                mThemeMode = (mThemeMode + 1) % 3;
                getSharedPreferences("spur-mesh_prefs", MODE_PRIVATE)
                        .edit().putInt("pref_theme_mode", mThemeMode).apply();
                recreate();
            }
        });

        btnUnitModule.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                setStandard(true);
            }
        });

        btnUnitDP.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                setStandard(false);
            }
        });

        btnCompute.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                performCalculation();
            }
        });

        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                resetFields();
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                saveCurrentSession();
            }
        });

        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                exportShareTarget();
            }
        });

        etPitchParam.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    dismissKeyboard(v);
                    performCalculation();
                    return true;
                }
                return false;
            }
        });
    }

    private void setStandard(boolean metric) {
        isMetricModule = metric;
        if (isMetricModule) {
            btnUnitModule.setBackgroundResource(R.drawable.chip_active);
            btnUnitDP.setBackgroundResource(R.drawable.chip_inactive);
            tvPitchInputLabel.setText("MODULE (m)");
            etPitchParam.setHint("e.g. 1.0, 1.5, 2.0");
            if (TextUtils.equals(etPitchParam.getText().toString(), "20.0")) {
                etPitchParam.setText("1.0");
            }
        } else {
            btnUnitDP.setBackgroundResource(R.drawable.chip_active);
            btnUnitModule.setBackgroundResource(R.drawable.chip_inactive);
            tvPitchInputLabel.setText("DIAMETRAL PITCH (DP)");
            etPitchParam.setHint("e.g. 20, 24, 32");
            if (TextUtils.equals(etPitchParam.getText().toString(), "1.0")) {
                etPitchParam.setText("20.0");
            }
        }
        performCalculation();
    }

    private void performCalculation() {
        String strPinion = etTeethPinion.getText().toString().trim();
        String strGear = etTeethGear.getText().toString().trim();
        String strPitch = etPitchParam.getText().toString().trim();

        if (TextUtils.isEmpty(strPinion) || TextUtils.isEmpty(strGear) || TextUtils.isEmpty(strPitch)) {
            Toast.makeText(this, "Ensure all tooth & pitch parameters are filled", Toast.LENGTH_SHORT).show();
            return;
        }

        int tPinion;
        int tGear;
        double pitchVal;

        try {
            tPinion = Integer.parseInt(strPinion);
            tGear = Integer.parseInt(strGear);
            pitchVal = Double.parseDouble(strPitch);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Invalid numeric input values", Toast.LENGTH_SHORT).show();
            return;
        }

        if (tPinion <= 0 || tGear <= 0 || pitchVal <= 0.0) {
            Toast.makeText(this, "Values must be greater than zero", Toast.LENGTH_SHORT).show();
            return;
        }

        // Geometry Engine Computations
        double ratio = (double) tGear / (double) tPinion;
        double pitchDiaP, pitchDiaG;
        double tipDiaP, tipDiaG;
        double rootDiaP, rootDiaG;
        double centerDistance;

        if (isMetricModule) {
            // Module (m) in millimeters
            pitchDiaP = tPinion * pitchVal;
            pitchDiaG = tGear * pitchVal;
            tipDiaP = (tPinion + 2.0) * pitchVal;
            tipDiaG = (tGear + 2.0) * pitchVal;
            rootDiaP = (tPinion - 2.5) * pitchVal;
            rootDiaG = (tGear - 2.5) * pitchVal;
            centerDistance = (pitchDiaP + pitchDiaG) / 2.0;

            double cdInches = centerDistance / 25.4;
            tvCenterDistPrimary.setText(String.format(Locale.US, "%.3f mm", centerDistance));
            tvCenterDistSecondary.setText(String.format(Locale.US, "%.4f in", cdInches));

            tvPitchDiaPinion.setText(String.format(Locale.US, "%.3f mm", pitchDiaP));
            tvPitchDiaGear.setText(String.format(Locale.US, "%.3f mm", pitchDiaG));
            tvTipDiaPinion.setText(String.format(Locale.US, "%.3f mm", tipDiaP));
            tvTipDiaGear.setText(String.format(Locale.US, "%.3f mm", tipDiaG));
            tvRootDiaPinion.setText(String.format(Locale.US, "%.3f mm", rootDiaP));
            tvRootDiaGear.setText(String.format(Locale.US, "%.3f mm", rootDiaG));
        } else {
            // Diametral Pitch (P) in inches
            pitchDiaP = (double) tPinion / pitchVal;
            pitchDiaG = (double) tGear / pitchVal;
            tipDiaP = (double) (tPinion + 2) / pitchVal;
            tipDiaG = (double) (tGear + 2) / pitchVal;
            rootDiaP = (double) (tPinion - 2.5) / pitchVal;
            rootDiaG = (double) (tGear - 2.5) / pitchVal;
            centerDistance = (pitchDiaP + pitchDiaG) / 2.0;

            double cdMm = centerDistance * 25.4;
            tvCenterDistPrimary.setText(String.format(Locale.US, "%.4f in", centerDistance));
            tvCenterDistSecondary.setText(String.format(Locale.US, "%.3f mm", cdMm));

            tvPitchDiaPinion.setText(String.format(Locale.US, "%.4f in", pitchDiaP));
            tvPitchDiaGear.setText(String.format(Locale.US, "%.4f in", pitchDiaG));
            tvTipDiaPinion.setText(String.format(Locale.US, "%.4f in", tipDiaP));
            tvTipDiaGear.setText(String.format(Locale.US, "%.4f in", tipDiaG));
            tvRootDiaPinion.setText(String.format(Locale.US, "%.4f in", rootDiaP));
            tvRootDiaGear.setText(String.format(Locale.US, "%.4f in", rootDiaG));
        }

        tvRatioPrimary.setText(String.format(Locale.US, "%.3f:1", ratio));
        tvRatioSecondary.setText(String.format(Locale.US, "Reduction (%d / %d T)", tGear, tPinion));

        llEmptyState.setVisibility(View.GONE);
        llResultDeck.setVisibility(View.VISIBLE);

        lastComputedTelemetry = String.format(Locale.US,
                "SpurMesh Spec:\nType: %s (%.2f)\nTeeth: %d T / %d T\nRatio: %.3f:1\nCenter Dist: %s\nPinion Pitch Dia: %s\nGear Pitch Dia: %s",
                isMetricModule ? "Metric Module" : "Diametral Pitch",
                pitchVal, tPinion, tGear, ratio,
                tvCenterDistPrimary.getText(),
                tvPitchDiaPinion.getText(),
                tvPitchDiaGear.getText()
        );
    }

    private void saveCurrentSession() {
        if (TextUtils.isEmpty(lastComputedTelemetry)) {
            Toast.makeText(this, "Run calculation before saving", Toast.LENGTH_SHORT).show();
            return;
        }
        int p = Integer.parseInt(etTeethPinion.getText().toString().trim());
        int g = Integer.parseInt(etTeethGear.getText().toString().trim());
        double pitch = Double.parseDouble(etPitchParam.getText().toString().trim());
        String mode = isMetricModule ? "MOD" : "DP";
        String cd = tvCenterDistPrimary.getText().toString();

        dbHelper.insertRecord(p, g, mode, pitch, cd);
        Toast.makeText(this, "Telemetry record saved to local SQLite", Toast.LENGTH_SHORT).show();
        loadHistoryCards();
    }

    private void loadHistoryCards() {
        llHistoryContainer.removeAllViews();
        List<DatabaseHelper.GearRecord> records = dbHelper.getRecentRecords(5);
        if (records.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("No saved gear pairings in local registry.");
            tvEmpty.setTextSize(13);
            tvEmpty.setTextColor(getColor(R.color.m3_on_surface_variant));
            llHistoryContainer.addView(tvEmpty);
            return;
        }

        for (final DatabaseHelper.GearRecord record : records) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setPadding(24, 20, 24, 20);
            item.setBackgroundResource(R.drawable.card_m3);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, 16);
            item.setLayoutParams(lp);

            LinearLayout leftCol = new LinearLayout(this);
            leftCol.setOrientation(LinearLayout.VERTICAL);
            leftCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));

            TextView title = new TextView(this);
            title.setText(String.format(Locale.US, "%d T  /  %d T  (%s %.2f)", record.pinionTeeth, record.gearTeeth, record.standardMode, record.pitchValue));
            title.setTextSize(14);
            title.setTextColor(getColor(R.color.m3_on_surface));
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView sub = new TextView(this);
            sub.setText(String.format(Locale.US, "Center Dist: %s", record.centerDist));
            sub.setTextSize(12);
            sub.setTextColor(getColor(R.color.m3_on_surface_variant));

            leftCol.addView(title);
            leftCol.addView(sub);

            Button btnLoad = new Button(this);
            btnLoad.setText("LOAD");
            btnLoad.setTextSize(12);
            btnLoad.setBackgroundResource(R.drawable.btn_m3_outlined);
            btnLoad.setTextColor(getColor(R.color.m3_primary));
            btnLoad.setPadding(24, 0, 24, 0);
            btnLoad.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    etTeethPinion.setText(String.valueOf(record.pinionTeeth));
                    etTeethGear.setText(String.valueOf(record.gearTeeth));
                    etPitchParam.setText(String.valueOf(record.pitchValue));
                    setStandard(record.standardMode.equals("MOD"));
                }
            });

            item.addView(leftCol);
            item.addView(btnLoad);
            llHistoryContainer.addView(item);
        }
    }

    private void exportShareTarget() {
        if (TextUtils.isEmpty(lastComputedTelemetry)) {
            Toast.makeText(this, "Perform calculation before sharing", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Spur Gear Mesh Specifications");
        shareIntent.putExtra(Intent.EXTRA_TEXT, lastComputedTelemetry);
        startActivity(Intent.createChooser(shareIntent, "Export Mesh Telemetry"));
    }

    private void resetFields() {
        etTeethPinion.setText("16");
        etTeethGear.setText("48");
        etPitchParam.setText(isMetricModule ? "1.0" : "20.0");
        llResultDeck.setVisibility(View.GONE);
        llEmptyState.setVisibility(View.VISIBLE);
        lastComputedTelemetry = "";
        Toast.makeText(this, "Input parameters reset", Toast.LENGTH_SHORT).show();
    }

    private void dismissKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && v != null) {
            imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                performCalculation();
                return true;
            } else if (code == KeyEvent.KEYCODE_ESCAPE) {
                resetFields();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
}
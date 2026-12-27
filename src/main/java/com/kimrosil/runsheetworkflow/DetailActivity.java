package com.kimrosil.runsheetworkflow;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Toolbar;

import java.util.List;

public class DetailActivity extends Activity {

    private static final String PREF_NAME = "run-sheet-workflow_prefs";
    private static final String KEY_THEME_MODE = "pref_theme_mode";

    private DatabaseHelper mDb;
    private long mStageId = -1;
    private DatabaseHelper.StageItem mStage;

    private Toolbar toolbarDetail;
    private EditText etStageName;
    private EditText etTargetDurationMinutes;
    private Button btnDurationMinus;
    private Button btnDurationPlus;

    private RadioGroup rgStageStatus;
    private RadioButton rbReady;
    private RadioButton rbInProgress;
    private RadioButton rbHold;
    private RadioButton rbBlocked;
    private RadioButton rbCompleted;

    private EditText etBlockerNotes;
    private LinearLayout llSubtaskList;
    private EditText etNewSubtask;
    private Button btnAddSubtask;
    private Button btnSaveStage;
    private Button btnDeleteStage;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        int themeMode = sp.getInt(KEY_THEME_MODE, 0);
        int targetNightMode;

        if (themeMode == 1) {
            targetNightMode = Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            targetNightMode = Configuration.UI_MODE_NIGHT_YES;
        } else {
            int sysUiNight = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
            targetNightMode = (sysUiNight == 2) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        }

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | targetNightMode;
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        mDb = DatabaseHelper.getInstance(this);
        mStageId = getIntent().getLongExtra("EXTRA_STAGE_ID", -1);

        initViews();
        configureStatusBarAppearance();
        loadStageData();
        setupListeners();
    }

    private void initViews() {
        toolbarDetail = findViewById(R.id.toolbarDetail);
        setActionBar(toolbarDetail);
        if (getActionBar() != null) {
            getActionBar().setDisplayHomeAsUpEnabled(true);
            getActionBar().setTitle("Stage Gate Inspector");
        }

        etStageName = findViewById(R.id.etStageName);
        etTargetDurationMinutes = findViewById(R.id.etTargetDurationMinutes);
        btnDurationMinus = findViewById(R.id.btnDurationMinus);
        btnDurationPlus = findViewById(R.id.btnDurationPlus);

        rgStageStatus = findViewById(R.id.rgStageStatus);
        rbReady = findViewById(R.id.rbReady);
        rbInProgress = findViewById(R.id.rbInProgress);
        rbHold = findViewById(R.id.rbHold);
        rbBlocked = findViewById(R.id.rbBlocked);
        rbCompleted = findViewById(R.id.rbCompleted);

        etBlockerNotes = findViewById(R.id.etBlockerNotes);
        llSubtaskList = findViewById(R.id.llSubtaskList);
        etNewSubtask = findViewById(R.id.etNewSubtask);
        btnAddSubtask = findViewById(R.id.btnAddSubtask);
        btnSaveStage = findViewById(R.id.btnSaveStage);
        btnDeleteStage = findViewById(R.id.btnDeleteStage);
    }

    private void configureStatusBarAppearance() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            boolean isNight = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                if (!isNight) {
                    controller.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                } else {
                    controller.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                }
            }
        }
    }

    private void loadStageData() {
        if (mStageId == -1) {
            finish();
            return;
        }

        mStage = mDb.getStageById(mStageId);
        if (mStage == null) {
            finish();
            return;
        }

        etStageName.setText(mStage.name);
        etTargetDurationMinutes.setText(String.valueOf(mStage.targetMinutes));

        if ("READY".equals(mStage.status)) rbReady.setChecked(true);
        else if ("IN_PROGRESS".equals(mStage.status)) rbInProgress.setChecked(true);
        else if ("HOLD".equals(mStage.status)) rbHold.setChecked(true);
        else if ("BLOCKED".equals(mStage.status)) rbBlocked.setChecked(true);
        else if ("COMPLETED".equals(mStage.status)) rbCompleted.setChecked(true);

        etBlockerNotes.setText(mStage.blockerNotes != null ? mStage.blockerNotes : "");

        renderSubtasks();
    }

    private void renderSubtasks() {
        llSubtaskList.removeAllViews();
        List<DatabaseHelper.SubtaskItem> subtasks = mDb.getSubtasks(mStageId);
        LayoutInflater inflater = LayoutInflater.from(this);

        for (final DatabaseHelper.SubtaskItem item : subtasks) {
            View v = inflater.inflate(R.layout.item_subtask_checklist, llSubtaskList, false);
            CheckBox cb = v.findViewById(R.id.cbSubtask);
            ImageButton btnDelete = v.findViewById(R.id.btnDeleteSubtask);

            cb.setText(item.title);
            cb.setChecked(item.isCompleted);

            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    HapticFeedbackManager.tactileClick(buttonView);
                    mDb.setSubtaskCompleted(item.id, isChecked);
                }
            });

            btnDelete.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    HapticFeedbackManager.tactileClick(view);
                    mDb.deleteSubtask(item.id);
                    renderSubtasks();
                }
            });

            llSubtaskList.addView(v);
        }
    }

    private void setupListeners() {
        btnDurationMinus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                adjustDuration(-1);
            }
        });

        btnDurationPlus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                adjustDuration(1);
            }
        });

        btnAddSubtask.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                String title = etNewSubtask.getText().toString().trim();
                if (!TextUtils.isEmpty(title)) {
                    mDb.insertSubtask(mStageId, title);
                    etNewSubtask.setText("");
                    renderSubtasks();
                } else {
                    Toast.makeText(DetailActivity.this, "Enter checklist item text", Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnSaveStage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                saveStageModifications();
            }
        });

        btnDeleteStage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                confirmDeleteStage();
            }
        });
    }

    private void adjustDuration(int delta) {
        int current = 15;
        try {
            current = Integer.parseInt(etTargetDurationMinutes.getText().toString().trim());
        } catch (NumberFormatException ignored) {}
        current = Math.max(1, Math.min(1440, current + delta));
        etTargetDurationMinutes.setText(String.valueOf(current));
    }

    private void saveStageModifications() {
        String name = etStageName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            Toast.makeText(this, "Stage name required", Toast.LENGTH_SHORT).show();
            return;
        }

        int targetMins = 15;
        try {
            targetMins = Integer.parseInt(etTargetDurationMinutes.getText().toString().trim());
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Invalid duration format, set to 15m", Toast.LENGTH_SHORT).show();
        }
        targetMins = Math.max(1, Math.min(1440, targetMins));

        String status = "READY";
        int checkedId = rgStageStatus.getCheckedRadioButtonId();
        if (checkedId == R.id.rbReady) status = "READY";
        else if (checkedId == R.id.rbInProgress) status = "IN_PROGRESS";
        else if (checkedId == R.id.rbHold) status = "HOLD";
        else if (checkedId == R.id.rbBlocked) status = "BLOCKED";
        else if (checkedId == R.id.rbCompleted) status = "COMPLETED";

        String blockers = etBlockerNotes.getText().toString().trim();

        mDb.updateStageDetails(mStageId, name, targetMins, status, blockers);
        mDb.logTelemetry(mStage.workflowId, "Inspector commit on Stage #" + mStage.orderIndex + " (" + status + ")");
        Toast.makeText(this, "Stage gate saved", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDeleteStage() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Stage Gate?")
                .setMessage("Remove this stage permanently from sequence?")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        mDb.deleteStage(mStageId);
                        mDb.logTelemetry(mStage.workflowId, "Stage #" + mStage.orderIndex + " deleted");
                        Toast.makeText(DetailActivity.this, "Stage removed", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_PLUS || event.getKeyCode() == KeyEvent.KEYCODE_EQUALS) {
                adjustDuration(1);
                return true;
            } else if (event.getKeyCode() == KeyEvent.KEYCODE_MINUS) {
                adjustDuration(-1);
                return true;
            } else if (event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE) {
                finish();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
}
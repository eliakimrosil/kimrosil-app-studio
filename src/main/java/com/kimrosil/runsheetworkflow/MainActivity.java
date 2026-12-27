package com.kimrosil.runsheetworkflow;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final String PREF_NAME = "run-sheet-workflow_prefs";
    private static final String KEY_THEME_MODE = "pref_theme_mode"; // 0=Auto, 1=Light, 2=Dark
    private static final String KEY_ACTIVE_WF_ID = "pref_active_wf_id";

    private DatabaseHelper mDb;
    private StageChronometerController mChronometerController;

    private Spinner spnWorkflows;
    private Button btnNewWorkflow;
    private Button btnPresets;
    private Button btnThemeToggle;

    private View cardActiveStage;
    private TextView tvActiveStageName;
    private TextView tvActiveStageOrder;
    private TextView tvActiveStageStatus;
    private TextView tvChronometer;
    private TextView tvTargetTelemetry;
    private ProgressBar pbStageElapsed;
    private Button btnAdvanceStage;
    private Button btnHoldStage;

    private Button btnAddStage;
    private Button btnResetRun;
    private Button btnExportRun;

    private TextView tvTotalElapsedMetric;
    private TextView tvCompletedCountMetric;
    private TextView tvScheduleDeltaMetric;
    private TextView tvNextCueMetric;

    private LinearLayout llPipelineContainer;
    private LinearLayout llEmptyState;
    private Button btnLoadPresetBroadcast;
    private Button btnLoadPresetSprint;
    private Button btnLoadPresetAudit;

    private LinearLayout llAdContainer;
    private TextView tvAdNotice;

    private List<DatabaseHelper.WorkflowItem> mWorkflowList = new ArrayList<>();
    private long mCurrentWorkflowId = -1;
    private List<DatabaseHelper.StageItem> mCurrentStages = new ArrayList<>();
    private DatabaseHelper.StageItem mActiveStage = null;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        int themeMode = sp.getInt(KEY_THEME_MODE, 0); // 0=Auto, 1=Light, 2=Dark
        int targetNightMode;

        if (themeMode == 1) {
            targetNightMode = Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            targetNightMode = Configuration.UI_MODE_NIGHT_YES;
        } else {
            // Auto: inspect system secure setting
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
        setContentView(R.layout.activity_main);

        mDb = DatabaseHelper.getInstance(this);
        mChronometerController = new StageChronometerController();

        initViews();
        setupChronometerCallback();
        setupListeners();
        updateThemeButtonLabel();
        configureStatusBarAppearance();

        // Seed default template if first launch ever
        List<DatabaseHelper.WorkflowItem> existing = mDb.getAllWorkflows();
        if (existing.isEmpty()) {
            PresetManager.seedPreset(this, "Live Broadcast Run");
        }

        loadWorkflowSelector();
        initMonetization();
    }

    private void initViews() {
        spnWorkflows = findViewById(R.id.spnWorkflows);
        btnNewWorkflow = findViewById(R.id.btnNewWorkflow);
        btnPresets = findViewById(R.id.btnPresets);
        btnThemeToggle = findViewById(R.id.btnThemeToggle);

        cardActiveStage = findViewById(R.id.cardActiveStage);
        tvActiveStageName = findViewById(R.id.tvActiveStageName);
        tvActiveStageOrder = findViewById(R.id.tvActiveStageOrder);
        tvActiveStageStatus = findViewById(R.id.tvActiveStageStatus);
        tvChronometer = findViewById(R.id.tvChronometer);
        tvTargetTelemetry = findViewById(R.id.tvTargetTelemetry);
        pbStageElapsed = findViewById(R.id.pbStageElapsed);
        btnAdvanceStage = findViewById(R.id.btnAdvanceStage);
        btnHoldStage = findViewById(R.id.btnHoldStage);

        btnAddStage = findViewById(R.id.btnAddStage);
        btnResetRun = findViewById(R.id.btnResetRun);
        btnExportRun = findViewById(R.id.btnExportRun);

        tvTotalElapsedMetric = findViewById(R.id.tvTotalElapsedMetric);
        tvCompletedCountMetric = findViewById(R.id.tvCompletedCountMetric);
        tvScheduleDeltaMetric = findViewById(R.id.tvScheduleDeltaMetric);
        tvNextCueMetric = findViewById(R.id.tvNextCueMetric);

        llPipelineContainer = findViewById(R.id.llPipelineContainer);
        llEmptyState = findViewById(R.id.llEmptyState);
        btnLoadPresetBroadcast = findViewById(R.id.btnLoadPresetBroadcast);
        btnLoadPresetSprint = findViewById(R.id.btnLoadPresetSprint);
        btnLoadPresetAudit = findViewById(R.id.btnLoadPresetAudit);

        llAdContainer = findViewById(R.id.llAdContainer);
        tvAdNotice = findViewById(R.id.tvAdNotice);
    }

    private void setupChronometerCallback() {
        mChronometerController.setCallback(new StageChronometerController.ChronometerCallback() {
            @Override
            public void onTick(long elapsedMillis, int targetMinutes, boolean isOverage) {
                if (tvChronometer != null) {
                    tvChronometer.setText(StageChronometerController.formatDuration(elapsedMillis));
                    if (isOverage) {
                        tvChronometer.setTextColor(0xFFFF4444); // Alert Red
                    } else {
                        tvChronometer.setTextColor(0xFF00E676); // Tactical Emerald
                    }
                }

                if (pbStageElapsed != null) {
                    long targetMillis = targetMinutes * 60L * 1000L;
                    int progress = (int) Math.min(100, (elapsedMillis * 100) / (targetMillis == 0 ? 1 : targetMillis));
                    pbStageElapsed.setProgress(progress);
                }

                if (mActiveStage != null) {
                    mActiveStage.elapsedMillis = elapsedMillis;
                }
            }
        });
    }

    private void setupListeners() {
        btnThemeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                cycleThemeMode();
            }
        });

        btnNewWorkflow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                promptCreateWorkflow();
            }
        });

        btnPresets.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                showPresetPicker();
            }
        });

        btnAdvanceStage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                advanceCurrentStage();
            }
        });

        btnHoldStage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                toggleHoldStage();
            }
        });

        btnAddStage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                promptAddStage();
            }
        });

        btnResetRun.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                confirmResetWorkflow();
            }
        });

        btnExportRun.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticFeedbackManager.tactileClick(v);
                exportTelemetryData();
            }
        });

        btnLoadPresetBroadcast.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PresetManager.seedPreset(MainActivity.this, "Live Broadcast Run");
                loadWorkflowSelector();
            }
        });

        btnLoadPresetSprint.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PresetManager.seedPreset(MainActivity.this, "Sprint Release Dispatch");
                loadWorkflowSelector();
            }
        });

        btnLoadPresetAudit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PresetManager.seedPreset(MainActivity.this, "Field Safety Audit");
                loadWorkflowSelector();
            }
        });

        spnWorkflows.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < mWorkflowList.size()) {
                    DatabaseHelper.WorkflowItem selected = mWorkflowList.get(position);
                    if (selected.id != mCurrentWorkflowId) {
                        saveActiveStageElapsed();
                        mCurrentWorkflowId = selected.id;
                        getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().putLong(KEY_ACTIVE_WF_ID, mCurrentWorkflowId).apply();
                        refreshWorkflowData();
                    }
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void updateThemeButtonLabel() {
        int themeMode = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getInt(KEY_THEME_MODE, 0);
        if (themeMode == 1) {
            btnThemeToggle.setText("Theme: Light");
        } else if (themeMode == 2) {
            btnThemeToggle.setText("Theme: Dark");
        } else {
            btnThemeToggle.setText("Theme: Auto");
        }
    }

    private void cycleThemeMode() {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        int current = sp.getInt(KEY_THEME_MODE, 0);
        int next = (current + 1) % 3; // 0 (Auto) -> 1 (Light) -> 2 (Dark) -> 0
        sp.edit().putInt(KEY_THEME_MODE, next).apply();
        recreate();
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

    private void loadWorkflowSelector() {
        mWorkflowList = mDb.getAllWorkflows();
        if (mWorkflowList.isEmpty()) {
            llEmptyState.setVisibility(View.VISIBLE);
            cardActiveStage.setVisibility(View.GONE);
            llPipelineContainer.removeAllViews();
            return;
        }

        llEmptyState.setVisibility(View.GONE);
        ArrayAdapter<DatabaseHelper.WorkflowItem> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, mWorkflowList);
        spnWorkflows.setAdapter(adapter);

        long lastWfId = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getLong(KEY_ACTIVE_WF_ID, -1);
        int selectIndex = 0;
        if (lastWfId != -1) {
            for (int i = 0; i < mWorkflowList.size(); i++) {
                if (mWorkflowList.get(i).id == lastWfId) {
                    selectIndex = i;
                    break;
                }
            }
        }

        spnWorkflows.setSelection(selectIndex);
        mCurrentWorkflowId = mWorkflowList.get(selectIndex).id;
        refreshWorkflowData();
    }

    private void refreshWorkflowData() {
        if (mCurrentWorkflowId == -1) return;

        mCurrentStages = mDb.getStagesForWorkflow(mCurrentWorkflowId);

        // Find active stage
        mActiveStage = null;
        for (DatabaseHelper.StageItem stage : mCurrentStages) {
            if ("IN_PROGRESS".equals(stage.status) || "HOLD".equals(stage.status)) {
                mActiveStage = stage;
                break;
            }
        }

        // If none is IN_PROGRESS, find first READY
        if (mActiveStage == null) {
            for (DatabaseHelper.StageItem stage : mCurrentStages) {
                if ("READY".equals(stage.status)) {
                    mActiveStage = stage;
                    break;
                }
            }
        }

        renderHeroCard();
        renderPipeline();
        renderAuxiliaryMetrics();
    }

    private void renderHeroCard() {
        if (mActiveStage == null) {
            // Check if all completed
            boolean allCompleted = !mCurrentStages.isEmpty();
            for (DatabaseHelper.StageItem s : mCurrentStages) {
                if (!"COMPLETED".equals(s.status)) {
                    allCompleted = false;
                    break;
                }
            }

            if (allCompleted) {
                cardActiveStage.setVisibility(View.VISIBLE);
                tvActiveStageName.setText("SEQUENCE COMPLETE - ALL GATES CLEARED");
                tvActiveStageOrder.setText("END");
                tvActiveStageStatus.setText("COMPLETED");
                tvActiveStageStatus.setBackgroundColor(0xFF2E7D32);
                tvChronometer.setText("FINISHED");
                tvChronometer.setTextColor(0xFF00E676);
                tvTargetTelemetry.setText("All stages locked. Review telemetry logs.");
                pbStageElapsed.setProgress(100);
                btnAdvanceStage.setEnabled(false);
                btnHoldStage.setEnabled(false);
            } else {
                cardActiveStage.setVisibility(View.GONE);
            }
            mChronometerController.stop();
            return;
        }

        cardActiveStage.setVisibility(View.VISIBLE);
        tvActiveStageName.setText(mActiveStage.name);
        tvActiveStageOrder.setText("STAGE 0" + mActiveStage.orderIndex);
        tvActiveStageStatus.setText(mActiveStage.status);

        if ("HOLD".equals(mActiveStage.status)) {
            tvActiveStageStatus.setBackgroundColor(0xFFFF9100); // Amber
            btnHoldStage.setText("RESUME");
            mChronometerController.hold();
        } else if ("IN_PROGRESS".equals(mActiveStage.status)) {
            tvActiveStageStatus.setBackgroundColor(0xFF00C853); // Emerald
            btnHoldStage.setText("HOLD");
            if (!mChronometerController.isRunning()) {
                mChronometerController.start(mActiveStage.elapsedMillis, mActiveStage.targetMinutes);
            }
        } else {
            tvActiveStageStatus.setBackgroundColor(0xFF37474F); // Slate
            btnHoldStage.setText("START");
            mChronometerController.stop();
            tvChronometer.setText(StageChronometerController.formatDuration(mActiveStage.elapsedMillis));
            pbStageElapsed.setProgress(0);
        }

        tvTargetTelemetry.setText("TARGET: " + mActiveStage.targetMinutes + " MIN | GATE #" + mActiveStage.orderIndex);
        btnAdvanceStage.setEnabled(true);
        btnHoldStage.setEnabled(true);
    }

    private void renderPipeline() {
        llPipelineContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < mCurrentStages.size(); i++) {
            final DatabaseHelper.StageItem stage = mCurrentStages.get(i);
            View row = inflater.inflate(R.layout.item_pipeline_stage, llPipelineContainer, false);

            TextView tvOrder = row.findViewById(R.id.tvPipelineOrder);
            TextView tvTitle = row.findViewById(R.id.tvPipelineTitle);
            TextView tvBadge = row.findViewById(R.id.tvPipelineBadge);
            TextView tvTelemetry = row.findViewById(R.id.tvPipelineTelemetry);
            TextView tvBlockerWarning = row.findViewById(R.id.tvPipelineBlocker);
            Button btnInspect = row.findViewById(R.id.btnInspectStage);

            tvOrder.setText("#" + stage.orderIndex);
            tvTitle.setText(stage.name);
            tvBadge.setText(stage.status);

            // Badge styling
            if ("COMPLETED".equals(stage.status)) {
                tvBadge.setTextColor(0xFF00E676);
            } else if ("IN_PROGRESS".equals(stage.status)) {
                tvBadge.setTextColor(0xFFFFAB00);
            } else if ("BLOCKED".equals(stage.status)) {
                tvBadge.setTextColor(0xFFFF3D00);
            } else {
                tvBadge.setTextColor(0xFF90A4AE);
            }

            String elapsedFmt = StageChronometerController.formatDuration(stage.elapsedMillis);
            tvTelemetry.setText("Target: " + stage.targetMinutes + "m | Time: " + elapsedFmt);

            if (!TextUtils.isEmpty(stage.blockerNotes)) {
                tvBlockerWarning.setVisibility(View.VISIBLE);
                tvBlockerWarning.setText("BLOCKER: " + stage.blockerNotes);
            } else {
                tvBlockerWarning.setVisibility(View.GONE);
            }

            btnInspect.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HapticFeedbackManager.tactileClick(v);
                    openStageDetail(stage.id);
                }
            });

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openStageDetail(stage.id);
                }
            });

            llPipelineContainer.addView(row);
        }
    }

    private void renderAuxiliaryMetrics() {
        long totalElapsed = 0;
        int completed = 0;
        long targetTotalMillis = 0;
        String nextCue = "NONE (FINAL GATE)";

        for (int i = 0; i < mCurrentStages.size(); i++) {
            DatabaseHelper.StageItem s = mCurrentStages.get(i);
            totalElapsed += s.elapsedMillis;
            targetTotalMillis += (s.targetMinutes * 60L * 1000L);
            if ("COMPLETED".equals(s.status)) {
                completed++;
            } else if (mActiveStage != null && s.orderIndex == mActiveStage.orderIndex + 1) {
                nextCue = s.name;
            }
        }

        tvTotalElapsedMetric.setText(StageChronometerController.formatDuration(totalElapsed));
        tvCompletedCountMetric.setText(completed + " / " + mCurrentStages.size());

        long deltaMillis = totalElapsed - targetTotalMillis;
        long deltaSec = deltaMillis / 1000;
        if (deltaSec > 0) {
            tvScheduleDeltaMetric.setText("+" + deltaSec + "s (BEHIND)");
            tvScheduleDeltaMetric.setTextColor(0xFFFF5252);
        } else {
            tvScheduleDeltaMetric.setText(deltaSec + "s (AHEAD)");
            tvScheduleDeltaMetric.setTextColor(0xFF00E676);
        }

        tvNextCueMetric.setText(nextCue);
    }

    private void toggleHoldStage() {
        if (mActiveStage == null) return;

        if ("IN_PROGRESS".equals(mActiveStage.status)) {
            mChronometerController.hold();
            mActiveStage.elapsedMillis = mChronometerController.getElapsedMillis();
            mActiveStage.status = "HOLD";
            mDb.updateStageStatus(mActiveStage.id, "HOLD");
            mDb.updateStageElapsed(mActiveStage.id, mActiveStage.elapsedMillis);
            mDb.logTelemetry(mCurrentWorkflowId, "Stage #" + mActiveStage.orderIndex + " placed on HOLD");
            HapticFeedbackManager.triggerHoldOrBlocker(this);
            Toast.makeText(this, "Stage on HOLD", Toast.LENGTH_SHORT).show();
        } else {
            // READY or HOLD -> IN_PROGRESS
            mActiveStage.status = "IN_PROGRESS";
            mDb.updateStageStatus(mActiveStage.id, "IN_PROGRESS");
            mDb.logTelemetry(mCurrentWorkflowId, "Stage #" + mActiveStage.orderIndex + " RESUMED / STARTED");
            mChronometerController.start(mActiveStage.elapsedMillis, mActiveStage.targetMinutes);
            HapticFeedbackManager.triggerStageAdvanced(this);
            Toast.makeText(this, "Stage Running", Toast.LENGTH_SHORT).show();
        }
        renderHeroCard();
        renderPipeline();
    }

    private void advanceCurrentStage() {
        if (mActiveStage == null) return;

        // Check if there are unresolved subtasks
        List<DatabaseHelper.SubtaskItem> subtasks = mDb.getSubtasks(mActiveStage.id);
        int pending = 0;
        for (DatabaseHelper.SubtaskItem st : subtasks) {
            if (!st.isCompleted) pending++;
        }

        if (pending > 0 || !TextUtils.isEmpty(mActiveStage.blockerNotes)) {
            String warning = (pending > 0 ? pending + " incomplete subtasks exist. " : "") +
                    (!TextUtils.isEmpty(mActiveStage.blockerNotes) ? "Active blocker logged: " + mActiveStage.blockerNotes : "");
            new AlertDialog.Builder(this)
                    .setTitle("Stage Clearance Warning")
                    .setMessage(warning + "\n\nDo you confirm advancing this stage gate anyway?")
                    .setPositiveButton("Force Advance", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            commitStageAdvancement();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            commitStageAdvancement();
        }
    }

    private void commitStageAdvancement() {
        if (mActiveStage == null) return;

        mChronometerController.stop();
        mActiveStage.elapsedMillis = mChronometerController.getElapsedMillis();
        mActiveStage.status = "COMPLETED";

        mDb.updateStageStatus(mActiveStage.id, "COMPLETED");
        mDb.updateStageElapsed(mActiveStage.id, mActiveStage.elapsedMillis);
        mDb.logTelemetry(mCurrentWorkflowId, "Stage #" + mActiveStage.orderIndex + " marked COMPLETED (Elapsed: " +
                (mActiveStage.elapsedMillis / 1000) + "s)");

        // Find next stage
        DatabaseHelper.StageItem next = null;
        for (DatabaseHelper.StageItem s : mCurrentStages) {
            if (s.orderIndex > mActiveStage.orderIndex && !"COMPLETED".equals(s.status)) {
                next = s;
                break;
            }
        }

        if (next != null) {
            next.status = "IN_PROGRESS";
            mDb.updateStageStatus(next.id, "IN_PROGRESS");
            mDb.logTelemetry(mCurrentWorkflowId, "Advancing to Stage #" + next.orderIndex + ": " + next.name);
            HapticFeedbackManager.triggerStageAdvanced(this);
            Toast.makeText(this, "Gate Advanced: " + next.name, Toast.LENGTH_SHORT).show();
        } else {
            HapticFeedbackManager.triggerSequenceComplete(this);
            mDb.logTelemetry(mCurrentWorkflowId, "ALL STAGE GATES CLEARED - Sequence Finished");
            Toast.makeText(this, "Production Run Completed!", Toast.LENGTH_LONG).show();
        }

        refreshWorkflowData();
    }

    private void openStageDetail(long stageId) {
        saveActiveStageElapsed();
        Intent intent = new Intent(this, DetailActivity.class);
        intent.putExtra("EXTRA_STAGE_ID", stageId);
        startActivity(intent);
    }

    private void saveActiveStageElapsed() {
        if (mActiveStage != null && mChronometerController.isRunning()) {
            mActiveStage.elapsedMillis = mChronometerController.getElapsedMillis();
            mDb.updateStageElapsed(mActiveStage.id, mActiveStage.elapsedMillis);
        }
    }

    private void promptCreateWorkflow() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Create Custom Run Sheet");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);

        final EditText etTitle = new EditText(this);
        etTitle.setHint("Run Sheet Title (e.g. Stage Event A)");
        layout.addView(etTitle);

        final EditText etCategory = new EditText(this);
        etCategory.setHint("Category (e.g. Broadcast, Staging)");
        layout.addView(etCategory);

        builder.setView(layout);
        builder.setPositiveButton("Create", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String title = etTitle.getText().toString().trim();
                String category = etCategory.getText().toString().trim();
                if (TextUtils.isEmpty(title)) {
                    Toast.makeText(MainActivity.this, "Title cannot be empty", Toast.LENGTH_SHORT).show();
                    return;
                }
                long wfId = mDb.insertWorkflow(title, category);
                // Seed at least one starter stage
                mDb.insertStage(wfId, "Initial Setup & Verification", 1, 10);
                mDb.logTelemetry(wfId, "Created new custom workflow: " + title);
                loadWorkflowSelector();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void promptAddStage() {
        if (mCurrentWorkflowId == -1) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Stage to Pipeline");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);

        final EditText etName = new EditText(this);
        etName.setHint("Stage Name (max 80 chars)");
        layout.addView(etName);

        final EditText etTarget = new EditText(this);
        etTarget.setHint("Target Minutes (1 - 1440)");
        etTarget.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        layout.addView(etTarget);

        builder.setView(layout);
        builder.setPositiveButton("Add Stage", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String name = etName.getText().toString().trim();
                if (TextUtils.isEmpty(name)) {
                    Toast.makeText(MainActivity.this, "Stage name required", Toast.LENGTH_SHORT).show();
                    return;
                }
                int targetMins = 15;
                try {
                    targetMins = Integer.parseInt(etTarget.getText().toString().trim());
                } catch (NumberFormatException e) {
                    Toast.makeText(MainActivity.this, "Invalid minutes, defaulting to 15m", Toast.LENGTH_SHORT).show();
                }
                targetMins = Math.max(1, Math.min(1440, targetMins));

                int nextOrder = mCurrentStages.size() + 1;
                mDb.insertStage(mCurrentWorkflowId, name, nextOrder, targetMins);
                mDb.logTelemetry(mCurrentWorkflowId, "Added stage #" + nextOrder + ": " + name);
                refreshWorkflowData();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showPresetPicker() {
        final String[] presets = {"Live Broadcast Run", "Sprint Release Dispatch", "Field Safety Audit"};
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Load Production Template");
        builder.setItems(presets, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                PresetManager.seedPreset(MainActivity.this, presets[which]);
                loadWorkflowSelector();
                Toast.makeText(MainActivity.this, "Loaded " + presets[which], Toast.LENGTH_SHORT).show();
            }
        });
        builder.show();
    }

    private void confirmResetWorkflow() {
        if (mCurrentWorkflowId == -1) return;

        new AlertDialog.Builder(this)
                .setTitle("Reset Run Sheet?")
                .setMessage("All stage elapsed timers will reset to zero and gates will revert to READY state. This action is logged.")
                .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        mChronometerController.stop();
                        mDb.resetWorkflowStages(mCurrentWorkflowId);
                        mDb.logTelemetry(mCurrentWorkflowId, "Run Sheet manually reset by operator");
                        refreshWorkflowData();
                        Toast.makeText(MainActivity.this, "Run Sheet Reset", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void exportTelemetryData() {
        if (mCurrentWorkflowId == -1) return;
        saveActiveStageElapsed();
        String report = mDb.exportTelemetryLog(mCurrentWorkflowId);

        Intent sendIntent = new Intent();
        sendIntent.setAction(Intent.ACTION_SEND);
        sendIntent.putExtra(Intent.EXTRA_TEXT, report);
        sendIntent.putExtra(Intent.EXTRA_TITLE, "RunSheet_Telemetry_Report.txt");
        sendIntent.setType("text/plain");

        Intent shareIntent = Intent.createChooser(sendIntent, "Export Telemetry Log");
        startActivity(shareIntent);
    }

    private void initMonetization() {
        boolean isProUser = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getBoolean("is_pro_user", false);
        if (isProUser) {
            llAdContainer.setVisibility(View.GONE);
        } else {
            llAdContainer.setVisibility(View.VISIBLE);
            tvAdNotice.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://apps.kimrosil.com"));
                        startActivity(intent);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Commercial deck: RunSheet Executive", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_SPACE:
                    // Space: Advance stage if running or toggle hold
                    if (mActiveStage != null) {
                        if ("IN_PROGRESS".equals(mActiveStage.status)) {
                            advanceCurrentStage();
                        } else {
                            toggleHoldStage();
                        }
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    promptAddStage();
                    return true;
                case KeyEvent.KEYCODE_ESCAPE:
                    // Stop or dismiss
                    if (mActiveStage != null && "IN_PROGRESS".equals(mActiveStage.status)) {
                        toggleHoldStage();
                        return true;
                    }
                    break;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshWorkflowData();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveActiveStageElapsed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mChronometerController.stop();
    }
}
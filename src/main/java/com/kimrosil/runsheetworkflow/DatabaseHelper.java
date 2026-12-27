package com.kimrosil.runsheetworkflow;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "runsheet_workflow.db";
    private static final int DATABASE_VERSION = 1;

    // Table: workflows
    public static final String TABLE_WORKFLOWS = "workflows";
    public static final String COL_WF_ID = "id";
    public static final String COL_WF_TITLE = "title";
    public static final String COL_WF_CATEGORY = "category";
    public static final String COL_WF_CREATED_AT = "created_at";

    // Table: stages
    public static final String TABLE_STAGES = "stages";
    public static final String COL_STAGE_ID = "id";
    public static final String COL_STAGE_WF_ID = "workflow_id";
    public static final String COL_STAGE_NAME = "name";
    public static final String COL_STAGE_ORDER = "order_index";
    public static final String COL_STAGE_TARGET_MINUTES = "target_minutes";
    public static final String COL_STAGE_ELAPSED_MILLIS = "elapsed_millis";
    public static final String COL_STAGE_STATUS = "status"; // READY, IN_PROGRESS, HOLD, BLOCKED, COMPLETED
    public static final String COL_STAGE_BLOCKER = "blocker_notes";

    // Table: stage_subtasks
    public static final String TABLE_SUBTASKS = "stage_subtasks";
    public static final String COL_SUB_ID = "id";
    public static final String COL_SUB_STAGE_ID = "stage_id";
    public static final String COL_SUB_TITLE = "title";
    public static final String COL_SUB_COMPLETED = "is_completed";

    // Table: telemetry_logs
    public static final String TABLE_TELEMETRY = "telemetry_logs";
    public static final String COL_LOG_ID = "id";
    public static final String COL_LOG_WF_ID = "workflow_id";
    public static final String COL_LOG_TIMESTAMP = "timestamp";
    public static final String COL_LOG_EVENT = "event_message";

    private static DatabaseHelper sInstance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new DatabaseHelper(context.getApplicationContext());
        }
        return sInstance;
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_WORKFLOWS + " (" +
                COL_WF_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_WF_TITLE + " TEXT NOT NULL, " +
                COL_WF_CATEGORY + " TEXT, " +
                COL_WF_CREATED_AT + " INTEGER);");

        db.execSQL("CREATE TABLE " + TABLE_STAGES + " (" +
                COL_STAGE_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_STAGE_WF_ID + " INTEGER, " +
                COL_STAGE_NAME + " TEXT NOT NULL, " +
                COL_STAGE_ORDER + " INTEGER, " +
                COL_STAGE_TARGET_MINUTES + " INTEGER DEFAULT 15, " +
                COL_STAGE_ELAPSED_MILLIS + " INTEGER DEFAULT 0, " +
                COL_STAGE_STATUS + " TEXT DEFAULT 'READY', " +
                COL_STAGE_BLOCKER + " TEXT, " +
                "FOREIGN KEY(" + COL_STAGE_WF_ID + ") REFERENCES " + TABLE_WORKFLOWS + "(" + COL_WF_ID + ") ON DELETE CASCADE);");

        db.execSQL("CREATE TABLE " + TABLE_SUBTASKS + " (" +
                COL_SUB_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_SUB_STAGE_ID + " INTEGER, " +
                COL_SUB_TITLE + " TEXT NOT NULL, " +
                COL_SUB_COMPLETED + " INTEGER DEFAULT 0, " +
                "FOREIGN KEY(" + COL_SUB_STAGE_ID + ") REFERENCES " + TABLE_STAGES + "(" + COL_STAGE_ID + ") ON DELETE CASCADE);");

        db.execSQL("CREATE TABLE " + TABLE_TELEMETRY + " (" +
                COL_LOG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_LOG_WF_ID + " INTEGER, " +
                COL_LOG_TIMESTAMP + " INTEGER, " +
                COL_LOG_EVENT + " TEXT);");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SUBTASKS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_STAGES);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_TELEMETRY);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_WORKFLOWS);
        onCreate(db);
    }

    // --- Workflows ---

    public long insertWorkflow(String title, String category) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_WF_TITLE, title);
        cv.put(COL_WF_CATEGORY, category);
        cv.put(COL_WF_CREATED_AT, System.currentTimeMillis());
        return db.insert(TABLE_WORKFLOWS, null, cv);
    }

    public List<WorkflowItem> getAllWorkflows() {
        List<WorkflowItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_WORKFLOWS, null, null, null, null, null, COL_WF_ID + " ASC");
        if (cursor != null && cursor.moveToFirst()) {
            do {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_WF_ID));
                String title = cursor.getString(cursor.getColumnIndexOrThrow(COL_WF_TITLE));
                String cat = cursor.getString(cursor.getColumnIndexOrThrow(COL_WF_CATEGORY));
                list.add(new WorkflowItem(id, title, cat));
            } while (cursor.moveToNext());
            cursor.close();
        }
        return list;
    }

    public void deleteWorkflow(long wfId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_SUBTASKS, COL_SUB_STAGE_ID + " IN (SELECT " + COL_STAGE_ID + " FROM " + TABLE_STAGES + " WHERE " + COL_STAGE_WF_ID + "=?)", new String[]{String.valueOf(wfId)});
        db.delete(TABLE_STAGES, COL_STAGE_WF_ID + "=?", new String[]{String.valueOf(wfId)});
        db.delete(TABLE_TELEMETRY, COL_LOG_WF_ID + "=?", new String[]{String.valueOf(wfId)});
        db.delete(TABLE_WORKFLOWS, COL_WF_ID + "=?", new String[]{String.valueOf(wfId)});
    }

    // --- Stages ---

    public long insertStage(long wfId, String name, int orderIndex, int targetMinutes) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_STAGE_WF_ID, wfId);
        cv.put(COL_STAGE_NAME, name);
        cv.put(COL_STAGE_ORDER, orderIndex);
        cv.put(COL_STAGE_TARGET_MINUTES, targetMinutes);
        cv.put(COL_STAGE_ELAPSED_MILLIS, 0);
        cv.put(COL_STAGE_STATUS, "READY");
        cv.put(COL_STAGE_BLOCKER, "");
        return db.insert(TABLE_STAGES, null, cv);
    }

    public List<StageItem> getStagesForWorkflow(long wfId) {
        List<StageItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_STAGES, null, COL_STAGE_WF_ID + "=?", new String[]{String.valueOf(wfId)}, null, null, COL_STAGE_ORDER + " ASC");
        if (cursor != null && cursor.moveToFirst()) {
            do {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_STAGE_ID));
                String name = cursor.getString(cursor.getColumnIndexOrThrow(COL_STAGE_NAME));
                int order = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STAGE_ORDER));
                int targetMins = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STAGE_TARGET_MINUTES));
                long elapsed = cursor.getLong(cursor.getColumnIndexOrThrow(COL_STAGE_ELAPSED_MILLIS));
                String status = cursor.getString(cursor.getColumnIndexOrThrow(COL_STAGE_STATUS));
                String blocker = cursor.getString(cursor.getColumnIndexOrThrow(COL_STAGE_BLOCKER));
                list.add(new StageItem(id, wfId, name, order, targetMins, elapsed, status, blocker));
            } while (cursor.moveToNext());
            cursor.close();
        }
        return list;
    }

    public StageItem getStageById(long stageId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_STAGES, null, COL_STAGE_ID + "=?", new String[]{String.valueOf(stageId)}, null, null, null);
        StageItem item = null;
        if (cursor != null && cursor.moveToFirst()) {
            long wfId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_STAGE_WF_ID));
            String name = cursor.getString(cursor.getColumnIndexOrThrow(COL_STAGE_NAME));
            int order = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STAGE_ORDER));
            int targetMins = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STAGE_TARGET_MINUTES));
            long elapsed = cursor.getLong(cursor.getColumnIndexOrThrow(COL_STAGE_ELAPSED_MILLIS));
            String status = cursor.getString(cursor.getColumnIndexOrThrow(COL_STAGE_STATUS));
            String blocker = cursor.getString(cursor.getColumnIndexOrThrow(COL_STAGE_BLOCKER));
            item = new StageItem(stageId, wfId, name, order, targetMins, elapsed, status, blocker);
            cursor.close();
        }
        return item;
    }

    public void updateStageStatus(long stageId, String status) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_STAGE_STATUS, status);
        db.update(TABLE_STAGES, cv, COL_STAGE_ID + "=?", new String[]{String.valueOf(stageId)});
    }

    public void updateStageElapsed(long stageId, long elapsedMillis) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_STAGE_ELAPSED_MILLIS, elapsedMillis);
        db.update(TABLE_STAGES, cv, COL_STAGE_ID + "=?", new String[]{String.valueOf(stageId)});
    }

    public void updateStageDetails(long stageId, String name, int targetMins, String status, String blockerNotes) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_STAGE_NAME, name);
        cv.put(COL_STAGE_TARGET_MINUTES, targetMins);
        cv.put(COL_STAGE_STATUS, status);
        cv.put(COL_STAGE_BLOCKER, blockerNotes);
        db.update(TABLE_STAGES, cv, COL_STAGE_ID + "=?", new String[]{String.valueOf(stageId)});
    }

    public void deleteStage(long stageId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_SUBTASKS, COL_SUB_STAGE_ID + "=?", new String[]{String.valueOf(stageId)});
        db.delete(TABLE_STAGES, COL_STAGE_ID + "=?", new String[]{String.valueOf(stageId)});
    }

    public void resetWorkflowStages(long wfId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_STAGE_ELAPSED_MILLIS, 0);
        cv.put(COL_STAGE_STATUS, "READY");
        db.update(TABLE_STAGES, cv, COL_STAGE_WF_ID + "=?", new String[]{String.valueOf(wfId)});
    }

    // --- Subtasks ---

    public long insertSubtask(long stageId, String title) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SUB_STAGE_ID, stageId);
        cv.put(COL_SUB_TITLE, title);
        cv.put(COL_SUB_COMPLETED, 0);
        return db.insert(TABLE_SUBTASKS, null, cv);
    }

    public List<SubtaskItem> getSubtasks(long stageId) {
        List<SubtaskItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_SUBTASKS, null, COL_SUB_STAGE_ID + "=?", new String[]{String.valueOf(stageId)}, null, null, COL_SUB_ID + " ASC");
        if (cursor != null && cursor.moveToFirst()) {
            do {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_SUB_ID));
                String title = cursor.getString(cursor.getColumnIndexOrThrow(COL_SUB_TITLE));
                int completed = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SUB_COMPLETED));
                list.add(new SubtaskItem(id, stageId, title, completed == 1));
            } while (cursor.moveToNext());
            cursor.close();
        }
        return list;
    }

    public void setSubtaskCompleted(long subtaskId, boolean completed) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SUB_COMPLETED, completed ? 1 : 0);
        db.update(TABLE_SUBTASKS, cv, COL_SUB_ID + "=?", new String[]{String.valueOf(subtaskId)});
    }

    public void deleteSubtask(long subtaskId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_SUBTASKS, COL_SUB_ID + "=?", new String[]{String.valueOf(subtaskId)});
    }

    // --- Telemetry Log ---

    public void logTelemetry(long wfId, String message) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_LOG_WF_ID, wfId);
        cv.put(COL_LOG_TIMESTAMP, System.currentTimeMillis());
        cv.put(COL_LOG_EVENT, message);
        db.insert(TABLE_TELEMETRY, null, cv);
    }

    public String exportTelemetryLog(long wfId) {
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder sb = new StringBuilder();
        sb.append("RUNSHEET TELEMETRY REPORT\n");
        sb.append("Workflow ID: ").append(wfId).append("\n");
        sb.append("Generated At: ").append(new java.util.Date()).append("\n\n");
        sb.append("--- EVENT LOGS ---\n");

        Cursor cursor = db.query(TABLE_TELEMETRY, null, COL_LOG_WF_ID + "=?", new String[]{String.valueOf(wfId)}, null, null, COL_LOG_TIMESTAMP + " ASC");
        if (cursor != null && cursor.moveToFirst()) {
            do {
                long ts = cursor.getLong(cursor.getColumnIndexOrThrow(COL_LOG_TIMESTAMP));
                String event = cursor.getString(cursor.getColumnIndexOrThrow(COL_LOG_EVENT));
                sb.append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date(ts)))
                  .append(" | ").append(event).append("\n");
            } while (cursor.moveToNext());
            cursor.close();
        } else {
            sb.append("No recorded event logs for this workflow.\n");
        }

        sb.append("\n--- STAGE SUMMARY ---\n");
        List<StageItem> stages = getStagesForWorkflow(wfId);
        for (StageItem s : stages) {
            sb.append(String.format(java.util.Locale.US, "#%d [%s] Status: %s | Target: %dm | Elapsed: %ds | Delta: %ds\n",
                    s.orderIndex, s.name, s.status, s.targetMinutes, s.elapsedMillis / 1000, (s.elapsedMillis / 1000) - (s.targetMinutes * 60)));
        }

        return sb.toString();
    }

    // Data models
    public static class WorkflowItem {
        public final long id;
        public final String title;
        public final String category;

        public WorkflowItem(long id, String title, String category) {
            this.id = id;
            this.title = title;
            this.category = category;
        }

        @Override
        public String toString() {
            return title + (category != null && !category.isEmpty() ? " [" + category + "]" : "");
        }
    }

    public static class StageItem {
        public final long id;
        public final long workflowId;
        public String name;
        public int orderIndex;
        public int targetMinutes;
        public long elapsedMillis;
        public String status;
        public String blockerNotes;

        public StageItem(long id, long workflowId, String name, int orderIndex, int targetMinutes, long elapsedMillis, String status, String blockerNotes) {
            this.id = id;
            this.workflowId = workflowId;
            this.name = name;
            this.orderIndex = orderIndex;
            this.targetMinutes = targetMinutes;
            this.elapsedMillis = elapsedMillis;
            this.status = status;
            this.blockerNotes = blockerNotes;
        }
    }

    public static class SubtaskItem {
        public final long id;
        public final long stageId;
        public final String title;
        public boolean isCompleted;

        public SubtaskItem(long id, long stageId, String title, boolean isCompleted) {
            this.id = id;
            this.stageId = stageId;
            this.title = title;
            this.isCompleted = isCompleted;
        }
    }
}
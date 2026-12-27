package com.kimrosil.muckcure;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "muckcure.db";
    private static final int DATABASE_VERSION = 1;

    public static final String TABLE_SESSIONS = "sessions";
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_MATERIAL_TYPE = "material_type";
    public static final String COLUMN_MIX_RATIO = "mix_ratio";
    public static final String COLUMN_TEMP_F = "temp_f";
    public static final String COLUMN_HUMIDITY_PCT = "humidity_pct";
    public static final String COLUMN_ADDITIVE_MODE = "additive_mode";
    public static final String COLUMN_POT_LIFE_MIN = "pot_life_min";
    public static final String COLUMN_INITIAL_SET_MIN = "initial_set_min";
    public static final String COLUMN_TOOLING_WINDOW_MIN = "tooling_window_min";
    public static final String COLUMN_START_TIMESTAMP = "start_timestamp";
    public static final String COLUMN_STATUS = "status";
    public static final String COLUMN_NOTES = "notes";

    public static final String TABLE_PRESETS = "presets";
    public static final String COLUMN_PRESET_NAME = "preset_name";
    public static final String COLUMN_BASE_MIN = "base_min";

    public static class CureSession {
        public long id;
        public String materialType;
        public String mixRatio;
        public double tempF;
        public double humidityPct;
        public String additiveMode;
        public int potLifeMin;
        public int initialSetMin;
        public int toolingWindowMin;
        public long startTimestamp;
        public String status;
        public String notes;

        public CureSession() {}
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createSessions = "CREATE TABLE " + TABLE_SESSIONS + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_MATERIAL_TYPE + " TEXT, "
                + COLUMN_MIX_RATIO + " TEXT, "
                + COLUMN_TEMP_F + " REAL, "
                + COLUMN_HUMIDITY_PCT + " REAL, "
                + COLUMN_ADDITIVE_MODE + " TEXT, "
                + COLUMN_POT_LIFE_MIN + " INTEGER, "
                + COLUMN_INITIAL_SET_MIN + " INTEGER, "
                + COLUMN_TOOLING_WINDOW_MIN + " INTEGER, "
                + COLUMN_START_TIMESTAMP + " INTEGER, "
                + COLUMN_STATUS + " TEXT, "
                + COLUMN_NOTES + " TEXT)";
        db.execSQL(createSessions);

        String createPresets = "CREATE TABLE " + TABLE_PRESETS + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_PRESET_NAME + " TEXT UNIQUE, "
                + COLUMN_BASE_MIN + " INTEGER)";
        db.execSQL(createPresets);

        // Seed initial standard masonry ASTM / ANSI benchmarks
        db.execSQL("INSERT INTO " + TABLE_PRESETS + " (" + COLUMN_PRESET_NAME + ", " + COLUMN_BASE_MIN + ") VALUES ('Type S Structural Mortar', 120)");
        db.execSQL("INSERT INTO " + TABLE_PRESETS + " (" + COLUMN_PRESET_NAME + ", " + COLUMN_BASE_MIN + ") VALUES ('Type N Veneer/Joint Mortar', 150)");
        db.execSQL("INSERT INTO " + TABLE_PRESETS + " (" + COLUMN_PRESET_NAME + ", " + COLUMN_BASE_MIN + ") VALUES ('Type M Foundation Mortar', 90)");
        db.execSQL("INSERT INTO " + TABLE_PRESETS + " (" + COLUMN_PRESET_NAME + ", " + COLUMN_BASE_MIN + ") VALUES ('Cementitious Tile Grout (Sanded)', 60)");
        db.execSQL("INSERT INTO " + TABLE_PRESETS + " (" + COLUMN_PRESET_NAME + ", " + COLUMN_BASE_MIN + ") VALUES ('Epoxy High-Performance Grout', 45)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SESSIONS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PRESETS);
        onCreate(db);
    }

    public long insertSession(CureSession session) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COLUMN_MATERIAL_TYPE, session.materialType);
        cv.put(COLUMN_MIX_RATIO, session.mixRatio);
        cv.put(COLUMN_TEMP_F, session.tempF);
        cv.put(COLUMN_HUMIDITY_PCT, session.humidityPct);
        cv.put(COLUMN_ADDITIVE_MODE, session.additiveMode);
        cv.put(COLUMN_POT_LIFE_MIN, session.potLifeMin);
        cv.put(COLUMN_INITIAL_SET_MIN, session.initialSetMin);
        cv.put(COLUMN_TOOLING_WINDOW_MIN, session.toolingWindowMin);
        cv.put(COLUMN_START_TIMESTAMP, session.startTimestamp);
        cv.put(COLUMN_STATUS, session.status);
        cv.put(COLUMN_NOTES, session.notes);
        return db.insert(TABLE_SESSIONS, null, cv);
    }

    public List<CureSession> getAllSessions() {
        List<CureSession> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.query(TABLE_SESSIONS, null, null, null, null, null, COLUMN_ID + " DESC");
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    CureSession s = new CureSession();
                    s.id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID));
                    s.materialType = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MATERIAL_TYPE));
                    s.mixRatio = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MIX_RATIO));
                    s.tempF = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_TEMP_F));
                    s.humidityPct = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_HUMIDITY_PCT));
                    s.additiveMode = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ADDITIVE_MODE));
                    s.potLifeMin = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_POT_LIFE_MIN));
                    s.initialSetMin = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_INITIAL_SET_MIN));
                    s.toolingWindowMin = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_TOOLING_WINDOW_MIN));
                    s.startTimestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_START_TIMESTAMP));
                    s.status = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_STATUS));
                    s.notes = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NOTES));
                    list.add(s);
                } while (cursor.moveToNext());
            }
        } finally {
            if (cursor != null) cursor.close();
        }
        return list;
    }

    public CureSession getSessionById(long id) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.query(TABLE_SESSIONS, null, COLUMN_ID + " = ?", new String[]{String.valueOf(id)}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                CureSession s = new CureSession();
                s.id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID));
                s.materialType = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MATERIAL_TYPE));
                s.mixRatio = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MIX_RATIO));
                s.tempF = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_TEMP_F));
                s.humidityPct = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_HUMIDITY_PCT));
                s.additiveMode = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ADDITIVE_MODE));
                s.potLifeMin = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_POT_LIFE_MIN));
                s.initialSetMin = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_INITIAL_SET_MIN));
                s.toolingWindowMin = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_TOOLING_WINDOW_MIN));
                s.startTimestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_START_TIMESTAMP));
                s.status = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_STATUS));
                s.notes = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NOTES));
                return s;
            }
        } finally {
            if (cursor != null) cursor.close();
        }
        return null;
    }

    public boolean updateSessionNotes(long id, String notes, String status) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COLUMN_NOTES, notes);
        cv.put(COLUMN_STATUS, status);
        int rows = db.update(TABLE_SESSIONS, cv, COLUMN_ID + " = ?", new String[]{String.valueOf(id)});
        return rows > 0;
    }

    public boolean deleteSession(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(TABLE_SESSIONS, COLUMN_ID + " = ?", new String[]{String.valueOf(id)});
        return rows > 0;
    }

    public void clearAllSessions() {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_SESSIONS, null, null);
    }
}
package com.kimrosil.spurmesh;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "spurmesh.db";
    private static final int DATABASE_VERSION = 1;

    public static final String TABLE_SESSIONS = "sessions";
    public static final String COL_ID = "_id";
    public static final String COL_PINION_TEETH = "pinion_teeth";
    public static final String COL_GEAR_TEETH = "gear_teeth";
    public static final String COL_MODE = "standard_mode";
    public static final String COL_PITCH_VAL = "pitch_val";
    public static final String COL_CENTER_DIST = "center_distance";
    public static final String COL_TIMESTAMP = "timestamp";

    public static class GearRecord {
        public long id;
        public int pinionTeeth;
        public int gearTeeth;
        public String standardMode;
        public double pitchValue;
        public String centerDist;

        public GearRecord(long id, int pinionTeeth, int gearTeeth, String standardMode, double pitchValue, String centerDist) {
            this.id = id;
            this.pinionTeeth = pinionTeeth;
            this.gearTeeth = gearTeeth;
            this.standardMode = standardMode;
            this.pitchValue = pitchValue;
            this.centerDist = centerDist;
        }
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTable = "CREATE TABLE " + TABLE_SESSIONS + " (" +
                COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_PINION_TEETH + " INTEGER, " +
                COL_GEAR_TEETH + " INTEGER, " +
                COL_MODE + " TEXT, " +
                COL_PITCH_VAL + " REAL, " +
                COL_CENTER_DIST + " TEXT, " +
                COL_TIMESTAMP + " INTEGER" +
                ");";
        db.execSQL(createTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SESSIONS);
        onCreate(db);
    }

    public long insertRecord(int pinion, int gear, String mode, double pitchVal, String centerDist) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_PINION_TEETH, pinion);
        cv.put(COL_GEAR_TEETH, gear);
        cv.put(COL_MODE, mode);
        cv.put(COL_PITCH_VAL, pitchVal);
        cv.put(COL_CENTER_DIST, centerDist);
        cv.put(COL_TIMESTAMP, System.currentTimeMillis());
        return db.insert(TABLE_SESSIONS, null, cv);
    }

    public List<GearRecord> getRecentRecords(int limit) {
        List<GearRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.query(
                    TABLE_SESSIONS,
                    new String[]{COL_ID, COL_PINION_TEETH, COL_GEAR_TEETH, COL_MODE, COL_PITCH_VAL, COL_CENTER_DIST},
                    null,
                    null,
                    null,
                    null,
                    COL_ID + " DESC",
                    String.valueOf(limit)
            );

            if (cursor != null && cursor.moveToFirst()) {
                do {
                    long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID));
                    int p = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PINION_TEETH));
                    int g = cursor.getInt(cursor.getColumnIndexOrThrow(COL_GEAR_TEETH));
                    String mode = cursor.getString(cursor.getColumnIndexOrThrow(COL_MODE));
                    double pitch = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_PITCH_VAL));
                    String cd = cursor.getString(cursor.getColumnIndexOrThrow(COL_CENTER_DIST));
                    list.add(new GearRecord(id, p, g, mode, pitch, cd));
                } while (cursor.moveToNext());
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return list;
    }
}
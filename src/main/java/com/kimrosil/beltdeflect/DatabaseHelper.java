package com.kimrosil.beltdeflect;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "beltdeflect.db";
    private static final int DATABASE_VERSION = 1;

    public static final String TABLE_CALCULATIONS = "belt_calculations";
    public static final String TABLE_SHEAVES = "sheave_catalog";
    public static final String TABLE_PRESETS = "drive_presets";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_CALCULATIONS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "profile_name TEXT, " +
                "span_mm REAL, " +
                "small_dia_mm REAL, " +
                "large_dia_mm REAL, " +
                "deflection_mm REAL, " +
                "force_min_n REAL, " +
                "force_max_n REAL, " +
                "resonance_hz REAL, " +
                "created_at INTEGER);");

        db.execSQL("CREATE TABLE " + TABLE_SHEAVES + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "standard_code TEXT, " +
                "profile_type TEXT, " +
                "pitch_dia_mm REAL, " +
                "outside_dia_mm REAL, " +
                "min_wrap_deg REAL);");

        db.execSQL("CREATE TABLE " + TABLE_PRESETS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "preset_name TEXT, " +
                "application TEXT, " +
                "profile_type TEXT, " +
                "span_mm REAL, " +
                "small_dia_mm REAL, " +
                "large_dia_mm REAL);");

        seedInitialSheaveCatalog(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CALCULATIONS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SHEAVES);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PRESETS);
        onCreate(db);
    }

    private void seedInitialSheaveCatalog(SQLiteDatabase db) {
        insertSheave(db, "AK30", "Classical A", 71.1, 76.2, 120.0);
        insertSheave(db, "AK34", "Classical A", 81.3, 86.4, 120.0);
        insertSheave(db, "AK41", "Classical A", 99.1, 104.1, 120.0);
        insertSheave(db, "BK34", "Classical B", 76.2, 86.4, 120.0);
        insertSheave(db, "BK40", "Classical B", 91.4, 101.6, 120.0);
        insertSheave(db, "BK50", "Classical B", 116.8, 127.0, 120.0);
        insertSheave(db, "BK70", "Classical B", 167.6, 177.8, 120.0);
        insertSheave(db, "3V265", "Wedge 3V", 67.3, 67.3, 120.0);
        insertSheave(db, "3V300", "Wedge 3V", 76.2, 76.2, 120.0);
        insertSheave(db, "3V475", "Wedge 3V", 120.7, 120.7, 120.0);
        insertSheave(db, "5V710", "Wedge 5V", 180.3, 180.3, 120.0);
        insertSheave(db, "PK060", "Micro-V PK", 60.0, 60.0, 120.0);
        insertSheave(db, "PK090", "Micro-V PK", 90.0, 90.0, 120.0);
        insertSheave(db, "PK130", "Micro-V PK", 130.0, 130.0, 120.0);
    }

    private void insertSheave(SQLiteDatabase db, String code, String profile, double pitch, double od, double wrap) {
        ContentValues cv = new ContentValues();
        cv.put("standard_code", code);
        cv.put("profile_type", profile);
        cv.put("pitch_dia_mm", pitch);
        cv.put("outside_dia_mm", od);
        cv.put("min_wrap_deg", wrap);
        db.insert(TABLE_SHEAVES, null, cv);
    }

    public void saveCalculation(String profile, double span, double smallDia, double largeDia,
                                double deflection, double fMin, double fMax, double hz) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("profile_name", profile);
        cv.put("span_mm", span);
        cv.put("small_dia_mm", smallDia);
        cv.put("large_dia_mm", largeDia);
        cv.put("deflection_mm", deflection);
        cv.put("force_min_n", fMin);
        cv.put("force_max_n", fMax);
        cv.put("resonance_hz", hz);
        cv.put("created_at", System.currentTimeMillis());
        db.insert(TABLE_CALCULATIONS, null, cv);
    }

    public List<SheaveRecord> getSheaveCatalog() {
        List<SheaveRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT standard_code, profile_type, pitch_dia_mm FROM " + TABLE_SHEAVES + " ORDER BY pitch_dia_mm ASC", null);
        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(new SheaveRecord(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getDouble(2)
                ));
            }
            cursor.close();
        }
        return list;
    }

    public static class SheaveRecord {
        public String code;
        public String profile;
        public double pitchMm;

        public SheaveRecord(String code, String profile, double pitch) {
            this.code = code;
            this.profile = profile;
            this.pitchMm = pitch;
        }
    }
}
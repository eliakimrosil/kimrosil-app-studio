package com.kimrosil.cadencehabitledger;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.text.TextUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "cadence_ledger.db";
    private static final int DATABASE_VERSION = 1;

    // Table habits
    public static final String TABLE_HABITS = "habits";
    public static final String COL_HABIT_ID = "id";
    public static final String COL_HABIT_TITLE = "title";
    public static final String COL_HABIT_CATEGORY = "category";
    public static final String COL_HABIT_CREATED_AT = "created_at";

    // Table habit_logs
    public static final String TABLE_HABIT_LOGS = "habit_logs";
    public static final String COL_LOG_ID = "id";
    public static final String COL_LOG_HABIT_ID = "habit_id";
    public static final String COL_LOG_DATE = "log_date"; // YYYY-MM-DD
    public static final String COL_LOG_COMPLETED = "completed"; // 1 or 0

    public static class HabitItem {
        public long id;
        public String title;
        public String category;
        public String createdAt;
        public boolean isCompletedToday;
        public int currentStreak;
        public int longestStreak;
        public int totalCompletions;
        public boolean[] thirtyDayHistory = new boolean[30]; // Index 0 = 29 days ago, Index 29 = today
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_HABITS + " ("
                + COL_HABIT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_HABIT_TITLE + " TEXT NOT NULL, "
                + COL_HABIT_CATEGORY + " TEXT NOT NULL, "
                + COL_HABIT_CREATED_AT + " TEXT NOT NULL);");

        db.execSQL("CREATE TABLE " + TABLE_HABIT_LOGS + " ("
                + COL_LOG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_LOG_HABIT_ID + " INTEGER NOT NULL, "
                + COL_LOG_DATE + " TEXT NOT NULL, "
                + COL_LOG_COMPLETED + " INTEGER DEFAULT 1, "
                + "UNIQUE (" + COL_LOG_HABIT_ID + ", " + COL_LOG_DATE + ") ON CONFLICT REPLACE, "
                + "FOREIGN KEY(" + COL_LOG_HABIT_ID + ") REFERENCES " + TABLE_HABITS + "(" + COL_HABIT_ID + ") ON DELETE CASCADE);");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_HABIT_LOGS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_HABITS);
        onCreate(db);
    }

    public static String getTodayIsoDate() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public long insertHabit(String title, String category) {
        if (TextUtils.isEmpty(title)) return -1;
        SQLiteDatabase db = this.getWritableDatabase();

        // Prevent duplicate habit names within the same category
        Cursor cursor = db.query(TABLE_HABITS, new String[]{COL_HABIT_ID},
                "LOWER(" + COL_HABIT_TITLE + ") = ? AND " + COL_HABIT_CATEGORY + " = ?",
                new String[]{title.trim().toLowerCase(Locale.US), category},
                null, null, null);
        if (cursor != null) {
            boolean exists = cursor.moveToFirst();
            cursor.close();
            if (exists) return -2; // Duplicate code
        }

        ContentValues cv = new ContentValues();
        cv.put(COL_HABIT_TITLE, title.trim());
        cv.put(COL_HABIT_CATEGORY, category);
        cv.put(COL_HABIT_CREATED_AT, getTodayIsoDate());
        return db.insert(TABLE_HABITS, null, cv);
    }

    public boolean updateHabit(long id, String newTitle, String newCategory) {
        if (TextUtils.isEmpty(newTitle)) return false;
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_HABIT_TITLE, newTitle.trim());
        cv.put(COL_HABIT_CATEGORY, newCategory);
        int rows = db.update(TABLE_HABITS, cv, COL_HABIT_ID + " = ?", new String[]{String.valueOf(id)});
        return rows > 0;
    }

    public boolean deleteHabit(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_HABIT_LOGS, COL_LOG_HABIT_ID + " = ?", new String[]{String.valueOf(id)});
        int rows = db.delete(TABLE_HABITS, COL_HABIT_ID + " = ?", new String[]{String.valueOf(id)});
        return rows > 0;
    }

    public boolean toggleHabitCheckIn(long habitId, String dateIso) {
        SQLiteDatabase db = this.getWritableDatabase();
        Cursor cursor = db.query(TABLE_HABIT_LOGS, new String[]{COL_LOG_COMPLETED},
                COL_LOG_HABIT_ID + " = ? AND " + COL_LOG_DATE + " = ?",
                new String[]{String.valueOf(habitId), dateIso},
                null, null, null);

        boolean currentStatus = false;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                currentStatus = cursor.getInt(0) == 1;
            }
            cursor.close();
        }

        boolean newStatus = !currentStatus;
        if (newStatus) {
            ContentValues cv = new ContentValues();
            cv.put(COL_LOG_HABIT_ID, habitId);
            cv.put(COL_LOG_DATE, dateIso);
            cv.put(COL_LOG_COMPLETED, 1);
            db.insertWithOnConflict(TABLE_HABIT_LOGS, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        } else {
            db.delete(TABLE_HABIT_LOGS,
                    COL_LOG_HABIT_ID + " = ? AND " + COL_LOG_DATE + " = ?",
                    new String[]{String.valueOf(habitId), dateIso});
        }
        return newStatus;
    }

    public HabitItem getHabitById(long habitId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_HABITS, null, COL_HABIT_ID + " = ?",
                new String[]{String.valueOf(habitId)}, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            HabitItem item = new HabitItem();
            item.id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_HABIT_ID));
            item.title = cursor.getString(cursor.getColumnIndexOrThrow(COL_HABIT_TITLE));
            item.category = cursor.getString(cursor.getColumnIndexOrThrow(COL_HABIT_CATEGORY));
            item.createdAt = cursor.getString(cursor.getColumnIndexOrThrow(COL_HABIT_CREATED_AT));
            cursor.close();

            populateTelemetry(item);
            return item;
        }
        if (cursor != null) cursor.close();
        return null;
    }

    public List<HabitItem> getAllHabits(String categoryFilter) {
        List<HabitItem> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();

        String selection = null;
        String[] selectionArgs = null;
        if (!TextUtils.isEmpty(categoryFilter) && !"All".equalsIgnoreCase(categoryFilter)) {
            selection = COL_HABIT_CATEGORY + " = ?";
            selectionArgs = new String[]{categoryFilter};
        }

        Cursor cursor = db.query(TABLE_HABITS, null, selection, selectionArgs, null, null, COL_HABIT_ID + " DESC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                HabitItem item = new HabitItem();
                item.id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_HABIT_ID));
                item.title = cursor.getString(cursor.getColumnIndexOrThrow(COL_HABIT_TITLE));
                item.category = cursor.getString(cursor.getColumnIndexOrThrow(COL_HABIT_CATEGORY));
                item.createdAt = cursor.getString(cursor.getColumnIndexOrThrow(COL_HABIT_CREATED_AT));
                populateTelemetry(item);
                list.add(item);
            }
            cursor.close();
        }
        return list;
    }

    private void populateTelemetry(HabitItem item) {
        SQLiteDatabase db = this.getReadableDatabase();
        String todayIso = getTodayIsoDate();

        // 1. Total Completions and Completed Today
        Cursor logCursor = db.query(TABLE_HABIT_LOGS, new String[]{COL_LOG_DATE},
                COL_LOG_HABIT_ID + " = ? AND " + COL_LOG_COMPLETED + " = 1",
                new String[]{String.valueOf(item.id)}, null, null, COL_LOG_DATE + " ASC");

        Set<String> completedDates = new HashSet<>();
        List<String> sortedDates = new ArrayList<>();
        if (logCursor != null) {
            while (logCursor.moveToNext()) {
                String d = logCursor.getString(0);
                completedDates.add(d);
                sortedDates.add(d);
            }
            logCursor.close();
        }

        item.totalCompletions = completedDates.size();
        item.isCompletedToday = completedDates.contains(todayIso);

        // 2. Compute 30-day bitmask (last 30 calendar days)
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        for (int i = 29; i >= 0; i--) {
            Calendar dayCal = (Calendar) cal.clone();
            dayCal.add(Calendar.DAY_OF_YEAR, -(29 - i));
            String dateString = sdf.format(dayCal.getTime());
            item.thirtyDayHistory[i] = completedDates.contains(dateString);
        }

        // 3. Compute Current Streak & Longest Streak
        item.currentStreak = computeCurrentStreak(completedDates);
        item.longestStreak = computeLongestStreak(sortedDates);
    }

    private int computeCurrentStreak(Set<String> completedDates) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        String today = sdf.format(cal.getTime());

        int streak = 0;
        // If today is completed, start from today. If not, start checking from yesterday.
        if (completedDates.contains(today)) {
            streak++;
            cal.add(Calendar.DAY_OF_YEAR, -1);
        } else {
            cal.add(Calendar.DAY_OF_YEAR, -1);
            String yesterday = sdf.format(cal.getTime());
            if (!completedDates.contains(yesterday)) {
                return 0; // Missed yesterday and today
            }
        }

        while (true) {
            String checkDate = sdf.format(cal.getTime());
            if (completedDates.contains(checkDate)) {
                streak++;
                cal.add(Calendar.DAY_OF_YEAR, -1);
            } else {
                break;
            }
        }
        return streak;
    }

    private int computeLongestStreak(List<String> sortedDates) {
        if (sortedDates == null || sortedDates.isEmpty()) return 0;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Collections.sort(sortedDates);

        int maxStreak = 0;
        int currentCount = 0;
        Calendar prevCal = null;

        for (String dateStr : sortedDates) {
            try {
                Date date = sdf.parse(dateStr);
                Calendar curCal = Calendar.getInstance();
                if (date != null) {
                    curCal.setTime(date);
                }

                if (prevCal == null) {
                    currentCount = 1;
                } else {
                    Calendar expectedNext = (Calendar) prevCal.clone();
                    expectedNext.add(Calendar.DAY_OF_YEAR, 1);
                    if (expectedNext.get(Calendar.YEAR) == curCal.get(Calendar.YEAR)
                            && expectedNext.get(Calendar.DAY_OF_YEAR) == curCal.get(Calendar.DAY_OF_YEAR)) {
                        currentCount++;
                    } else if (prevCal.get(Calendar.YEAR) == curCal.get(Calendar.YEAR)
                            && prevCal.get(Calendar.DAY_OF_YEAR) == curCal.get(Calendar.DAY_OF_YEAR)) {
                        // duplicate same day, ignore
                    } else {
                        currentCount = 1;
                    }
                }
                prevCal = curCal;
                if (currentCount > maxStreak) {
                    maxStreak = currentCount;
                }
            } catch (Exception ignored) {
            }
        }
        return maxStreak;
    }
}
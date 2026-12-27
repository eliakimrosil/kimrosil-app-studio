package com.kimrosil.runsheetworkflow;

import android.os.Handler;
import android.os.Looper;

public class StageChronometerController {

    public interface ChronometerCallback {
        void onTick(long elapsedMillis, int targetMinutes, boolean isOverage);
    }

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private boolean mIsRunning = false;
    private long mBaseElapsedMillis = 0;
    private long mStartTime = 0;
    private int mTargetMinutes = 15;
    private ChronometerCallback mCallback;

    private final Runnable mTicker = new Runnable() {
        @Override
        public void run() {
            if (mIsRunning) {
                long currentElapsed = mBaseElapsedMillis + (System.currentTimeMillis() - mStartTime);
                boolean isOverage = currentElapsed > (mTargetMinutes * 60L * 1000L);
                if (mCallback != null) {
                    mCallback.onTick(currentElapsed, mTargetMinutes, isOverage);
                }
                mHandler.postDelayed(this, 100);
            }
        }
    };

    public void setCallback(ChronometerCallback callback) {
        this.mCallback = callback;
    }

    public void start(long existingElapsedMillis, int targetMinutes) {
        this.mBaseElapsedMillis = Math.max(0, existingElapsedMillis);
        this.mTargetMinutes = Math.max(1, targetMinutes);
        this.mStartTime = System.currentTimeMillis();
        this.mIsRunning = true;
        mHandler.removeCallbacks(mTicker);
        mHandler.post(mTicker);
    }

    public void hold() {
        if (mIsRunning) {
            mBaseElapsedMillis += (System.currentTimeMillis() - mStartTime);
            mIsRunning = false;
            mHandler.removeCallbacks(mTicker);
        }
    }

    public void resume() {
        if (!mIsRunning) {
            mStartTime = System.currentTimeMillis();
            mIsRunning = true;
            mHandler.removeCallbacks(mTicker);
            mHandler.post(mTicker);
        }
    }

    public void stop() {
        if (mIsRunning) {
            mBaseElapsedMillis += (System.currentTimeMillis() - mStartTime);
        }
        mIsRunning = false;
        mHandler.removeCallbacks(mTicker);
    }

    public boolean isRunning() {
        return mIsRunning;
    }

    public long getElapsedMillis() {
        if (mIsRunning) {
            return mBaseElapsedMillis + (System.currentTimeMillis() - mStartTime);
        }
        return mBaseElapsedMillis;
    }

    public static String formatDuration(long millis) {
        long totalSeconds = millis / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        long tenths = (millis % 1000) / 100;

        if (hours > 0) {
            return String.format(java.util.Locale.US, "%02d:%02d:%02d.%d", hours, minutes, seconds, tenths);
        } else {
            return String.format(java.util.Locale.US, "%02d:%02d.%d", minutes, seconds, tenths);
        }
    }
}
package com.kimrosil.muckcure;

import android.content.Context;
import android.content.SharedPreferences;

public class PresetManager {

    private static final String PREF_NAME = "muckcure_presets_prefs";
    private static final String KEY_IS_PRO_USER = "is_pro_user";
    private static final String KEY_SELECTED_MATERIAL = "selected_material_idx";
    private static final String KEY_LAST_TEMP = "last_temperature_f";
    private static final String KEY_LAST_HUMIDITY = "last_humidity_pct";
    private static final String KEY_LAST_ADDITIVE = "last_additive_mode";

    private final SharedPreferences prefs;

    public PresetManager(Context context) {
        this.prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isProUser() {
        return prefs.getBoolean(KEY_IS_PRO_USER, false);
    }

    public void setProUser(boolean isPro) {
        prefs.edit().putBoolean(KEY_IS_PRO_USER, isPro).apply();
    }

    public int getSelectedMaterialIndex() {
        return prefs.getInt(KEY_SELECTED_MATERIAL, 0);
    }

    public void setSelectedMaterialIndex(int idx) {
        prefs.edit().putInt(KEY_SELECTED_MATERIAL, idx).apply();
    }

    public float getLastTemp() {
        return prefs.getFloat(KEY_LAST_TEMP, 72.0f);
    }

    public void setLastTemp(float temp) {
        prefs.edit().putFloat(KEY_LAST_TEMP, temp).apply();
    }

    public float getLastHumidity() {
        return prefs.getFloat(KEY_LAST_HUMIDITY, 50.0f);
    }

    public void setLastHumidity(float hum) {
        prefs.edit().putFloat(KEY_LAST_HUMIDITY, hum).apply();
    }

    public int getLastAdditiveMode() {
        return prefs.getInt(KEY_LAST_ADDITIVE, 0); // 0: None, 1: Accelerator, 2: Retarder
    }

    public void setLastAdditiveMode(int mode) {
        prefs.edit().putInt(KEY_LAST_ADDITIVE, mode).apply();
    }

    /**
     * Calculates environmental curing offset factor according to Arrhenius kinetics
     * adapted for Portland/Masonry Cements:
     * Standard baseline: 70°F (21°C), 50% Relative Humidity.
     * Higher temperature accelerates hydration (~halves time for every +18°F / 10°C).
     * High humidity slightly retards skinning and water evaporation.
     */
    public static double calculateEnvironmentalFactor(double tempF, double humidityPct, int additiveMode) {
        double deltaTemp = tempF - 70.0;
        // Thermal acceleration factor: e^(-deltaTemp / 26)
        double thermalFactor = Math.pow(0.5, deltaTemp / 18.0);
        if (thermalFactor < 0.25) thermalFactor = 0.25; // Cap maximum acceleration
        if (thermalFactor > 3.0) thermalFactor = 3.0;   // Cap extreme cold retardation

        // Humidity factor: dry windy air speeds surface loss, high RH preserves water
        double humidityFactor = 1.0 + ((humidityPct - 50.0) / 100.0) * 0.35;
        if (humidityFactor < 0.65) humidityFactor = 0.65;
        if (humidityFactor > 1.35) humidityFactor = 1.35;

        // Additive modifier
        double additiveFactor = 1.0;
        if (additiveMode == 1) {
            // Accelerator (e.g., Calcium Chloride / non-chloride accelerator): -40% window
            additiveFactor = 0.60;
        } else if (additiveMode == 2) {
            // Retarder (e.g., Citric/Lignosulfonate): +50% workability window
            additiveFactor = 1.50;
        }

        return thermalFactor * humidityFactor * additiveFactor;
    }
}
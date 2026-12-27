package com.kimrosil.beltdeflect;

public final class TensionCalculatorEngine {

    public static class BeltProfileData {
        public double defaultSpanMm;
        public double defaultSmallPulleyMm;
        public double defaultLargePulleyMm;
        public double minForceNewN;
        public double maxForceNewN;
        public double minForceRunInN;
        public double maxForceRunInN;
        public double linearMassKgPerM;

        public BeltProfileData(double span, double small, double large,
                               double fNewMin, double fNewMax,
                               double fRunMin, double fRunMax,
                               double mass) {
            this.defaultSpanMm = span;
            this.defaultSmallPulleyMm = small;
            this.defaultLargePulleyMm = large;
            this.minForceNewN = fNewMin;
            this.maxForceNewN = fNewMax;
            this.minForceRunInN = fRunMin;
            this.maxForceRunInN = fRunMax;
            this.linearMassKgPerM = mass;
        }
    }

    public static class DeflectionResult {
        public double deflectionDistanceMm;
        public double forceNewMinN;
        public double forceNewMaxN;
        public double forceRunInMinN;
        public double forceRunInMaxN;
        public double wrapAngleDeg;
        public double resonanceFrequencyHz;
    }

    public static String getProfileName(int profile) {
        switch (profile) {
            case MainActivity.PROFILE_CLASSICAL_A: return "Classical A (4L)";
            case MainActivity.PROFILE_CLASSICAL_B: return "Classical B (5L)";
            case MainActivity.PROFILE_CLASSICAL_C: return "Classical C";
            case MainActivity.PROFILE_WEDGE_3V: return "Wedge 3V (9N)";
            case MainActivity.PROFILE_WEDGE_5V: return "Wedge 5V (15N)";
            case MainActivity.PROFILE_MICRO_V_PK: return "Micro-V PK (6-Rib)";
            default: return "Custom Drive";
        }
    }

    public static BeltProfileData getProfileDefaults(int profile) {
        switch (profile) {
            case MainActivity.PROFILE_CLASSICAL_A:
                return new BeltProfileData(400.0, 75.0, 150.0, 18.0, 26.0, 13.0, 20.0, 0.105);
            case MainActivity.PROFILE_CLASSICAL_B:
                return new BeltProfileData(450.0, 90.0, 180.0, 28.0, 42.0, 21.0, 32.0, 0.170);
            case MainActivity.PROFILE_CLASSICAL_C:
                return new BeltProfileData(600.0, 180.0, 360.0, 52.0, 78.0, 39.0, 59.0, 0.300);
            case MainActivity.PROFILE_WEDGE_3V:
                return new BeltProfileData(400.0, 67.0, 134.0, 22.0, 34.0, 17.0, 26.0, 0.075);
            case MainActivity.PROFILE_WEDGE_5V:
                return new BeltProfileData(550.0, 180.0, 360.0, 65.0, 98.0, 49.0, 74.0, 0.220);
            case MainActivity.PROFILE_MICRO_V_PK:
                // 6-rib automotive serpentine
                return new BeltProfileData(500.0, 65.0, 130.0, 45.0, 65.0, 35.0, 50.0, 0.120);
            default:
                return new BeltProfileData(450.0, 90.0, 180.0, 28.0, 42.0, 21.0, 32.0, 0.170);
        }
    }

    public static DeflectionResult calculateDeflection(int profile, double spanMm, double smallDiaMm, double largeDiaMm) {
        DeflectionResult res = new DeflectionResult();

        // Standard Span / 64 Deflection Distance
        res.deflectionDistanceMm = spanMm / 64.0;

        // Pulley Wrap Angle Calculation on small sheave: theta = 180 - 2 * arcsin((D - d) / (2 * C))
        double diff = Math.abs(largeDiaMm - smallDiaMm);
        double angleRad = Math.asin(Math.min(1.0, diff / (2.0 * spanMm)));
        double wrapDeg = 180.0 - 2.0 * Math.toDegrees(angleRad);
        if (wrapDeg < 60.0) wrapDeg = 60.0;
        res.wrapAngleDeg = wrapDeg;

        // Arc of contact factor (C_theta ~ 1.0 at 180 deg, down to 0.85 at 120 deg)
        double cTheta = 1.0 - (180.0 - wrapDeg) * 0.0025;
        if (cTheta < 0.70) cTheta = 0.70;

        BeltProfileData base = getProfileDefaults(profile);

        res.forceNewMinN = base.minForceNewN * cTheta;
        res.forceNewMaxN = base.maxForceNewN * cTheta;
        res.forceRunInMinN = base.minForceRunInN * cTheta;
        res.forceRunInMaxN = base.maxForceRunInN * cTheta;

        // Transverse String Resonance Formula:
        // f = (1 / (2 * L)) * sqrt(T / m)
        // L = span in meters, m = mass per meter (kg/m), T = Static belt tension (N)
        // Tension T is approximately (F_deflect * L) / (4 * d_deflect) = 16 * F_deflect for Span/64 geometry
        double meanForceN = (res.forceRunInMinN + res.forceRunInMaxN) / 2.0;
        double staticTensionN = meanForceN * 16.0; // Geometric relationship for midspan deflection
        double spanMeters = spanMm / 1000.0;
        double massKgPerM = base.linearMassKgPerM;

        if (spanMeters > 0.05 && massKgPerM > 0.001) {
            res.resonanceFrequencyHz = (1.0 / (2.0 * spanMeters)) * Math.sqrt(staticTensionN / massKgPerM);
            if (res.resonanceFrequencyHz < 10.0) res.resonanceFrequencyHz = 10.0;
            if (res.resonanceFrequencyHz > 400.0) res.resonanceFrequencyHz = 400.0;
        } else {
            res.resonanceFrequencyHz = 50.0;
        }

        return res;
    }
}
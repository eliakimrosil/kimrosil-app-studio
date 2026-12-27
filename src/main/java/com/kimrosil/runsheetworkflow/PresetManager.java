package com.kimrosil.runsheetworkflow;

import android.content.Context;

public class PresetManager {

    public static void seedPreset(Context context, String presetType) {
        DatabaseHelper db = DatabaseHelper.getInstance(context);

        if ("Live Broadcast Run".equals(presetType)) {
            long wfId = db.insertWorkflow("Broadcast: Prime Time Live", "Media Operations");
            long s1 = db.insertStage(wfId, "Pre-Show System Check & Comms Verification", 1, 10);
            db.insertSubtask(s1, "Verify tally lights & return video feeds");
            db.insertSubtask(s1, "Confirm multi-cam audio levels & IFB");
            db.insertSubtask(s1, "Master control automation sync test");

            long s2 = db.insertStage(wfId, "Intro Cold Open & Anchor Slate", 2, 5);
            db.insertSubtask(s2, "Cue camera 1 & teleprompter reel");
            db.insertSubtask(s2, "Fire opening graphics sting");

            long s3 = db.insertStage(wfId, "Segment A: Headline Panel & Satellite Ingest", 3, 15);
            db.insertSubtask(s3, "Patch remote reporter feed");
            db.insertSubtask(s3, "Cue lower-third title supers");

            long s4 = db.insertStage(wfId, "Commercial Break & Sponsor Insertion", 4, 3);
            db.insertSubtask(s4, "Verify local ad insertion trigger");
            db.insertSubtask(s4, "Count down back to air (10s)");

            long s5 = db.insertStage(wfId, "Segment B: Featured Interview & Studio Wrap", 5, 12);
            long s6 = db.insertStage(wfId, "Closing Signoff, Credits & Master Handoff", 6, 5);
            db.insertSubtask(s6, "Roll copyright slate & theme music");
            db.insertSubtask(s6, "Hand off control to affiliate automation");

            db.logTelemetry(wfId, "Preset 'Broadcast: Prime Time Live' initialized");

        } else if ("Sprint Release Dispatch".equals(presetType)) {
            long wfId = db.insertWorkflow("Release: Production Hotfix v2.4", "Engineering");
            long s1 = db.insertStage(wfId, "Freeze Window & Artifact Verification", 1, 15);
            db.insertSubtask(s1, "Lock git release branch");
            db.insertSubtask(s1, "Verify SHA-256 binary signatures");

            long s2 = db.insertStage(wfId, "Database Schema Migrations & Backup Snapshot", 2, 20);
            db.insertSubtask(s2, "Run pre-migration write snapshot");
            db.insertSubtask(s2, "Apply idempotent DDL migrations");

            long s3 = db.insertStage(wfId, "Canary Deployment & Edge Routing (10%)", 3, 25);
            db.insertSubtask(s3, "Route 10% traffic to canary cluster");
            db.insertSubtask(s3, "Monitor error rate & latency anomalies");

            long s4 = db.insertStage(wfId, "100% Global Rollout & Cache Warming", 4, 20);
            long s5 = db.insertStage(wfId, "Smoke Sanity Suite & Post-Mortem Signoff", 5, 15);

            db.logTelemetry(wfId, "Preset 'Release: Production Hotfix v2.4' initialized");

        } else if ("Field Safety Audit".equals(presetType)) {
            long wfId = db.insertWorkflow("Audit: Tier-3 Facility Inspection", "Field Operations");
            long s1 = db.insertStage(wfId, "Perimeter Security & PPE Authorization", 1, 10);
            db.insertSubtask(s1, "Check biometric badge logs");
            db.insertSubtask(s1, "Mandatory hardhat & eye-shield check");

            long s2 = db.insertStage(wfId, "High-Voltage Transformer Substation Gate", 2, 30);
            db.insertSubtask(s2, "Infrared thermal scan on bus bars");
            db.insertSubtask(s2, "Verify lockout/tagout isolation points");

            long s3 = db.insertStage(wfId, "HVAC & Fire Suppression Redundancy Test", 3, 25);
            long s4 = db.insertStage(wfId, "Executive Egress Protocol & Incident Debrief", 4, 15);

            db.logTelemetry(wfId, "Preset 'Audit: Tier-3 Facility Inspection' initialized");
        }
    }
}
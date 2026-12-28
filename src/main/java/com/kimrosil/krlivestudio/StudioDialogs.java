package com.kimrosil.krlivestudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Clean, zero-emoji Broadcast Console dialogs for Walkthrough, FAQ, and Feedback.
 */
public final class StudioDialogs {

    public interface StepNavigator {
        void onStepSelected(int stepIndex);
    }

    private StudioDialogs() {}

    private static Typeface font(Context ctx, int fontRes, int fallbackStyle) {
        try {
            return ctx.getResources().getFont(fontRes);
        } catch (Throwable ignored) {
            return Typeface.create(Typeface.DEFAULT, fallbackStyle);
        }
    }

    private static Button makeButton(Context ctx, String text, int bgRes, int textColor, float density) {
        Button btn = new Button(ctx);
        btn.setBackgroundResource(bgRes);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(13.5f);
        btn.setAllCaps(false);
        btn.setElevation(0f);
        btn.setStateListAnimator(null);
        btn.setTypeface(font(ctx, R.font.jakarta_semibold, Typeface.BOLD));
        btn.setMinHeight((int) (48 * density));
        return btn;
    }

    public static void showWalkthrough(Activity activity, SharedPreferences prefs, boolean forceShow, StepNavigator navigator) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (!forceShow && prefs.getBoolean("pref_onboarding_completed", false)) {
            return;
        }
        prefs.edit().putBoolean("pref_onboarding_completed", true).apply();

        final String[] stepCounters = {
                "Step 1 of 5 · Destination",
                "Step 2 of 5 · Video Encoder",
                "Step 3 of 5 · Audio Mixer",
                "Step 4 of 5 · Facecam & VOD",
                "Step 5 of 5 · Privacy Shield"
        };
        final String[] stepTitles = {
                "Direct RTMP & RTMPS Ingest",
                "Hardware H.264 & Adaptive Bitrate",
                "Voice, Game Audio & Auto-Ducking",
                "Floating Facecam & Local MP4",
                "One-Tap Privacy Shield"
        };
        final String[] stepBodies = {
                "Select YouTube, Facebook, Twitch, TikTok, Kick, or Custom RTMP on the Stream tab.\n\n"
                        + "• Tap Get key to open your platform's creator dashboard.\n"
                        + "• Tap Paste to securely store a separate stream key for each platform.",
                "Switch to the Video tab to configure hardware H.264 encoding:\n\n"
                        + "• Pick 1080p, 720p, or 480p at 60, 30, or 24 fps.\n"
                        + "• Choose 16:9 Landscape, 9:16 Portrait, or Auto sensor orientation.\n"
                        + "• Keep Adaptive bitrate (ABR) enabled to absorb Wi-Fi or 5G congestion.",
                "Adjust audio routing live on the Audio & Cam tab:\n\n"
                        + "• Mic only: Voice commentary with 0–200% gain.\n"
                        + "• Game sound (Android 10+): Captures internal audio while freeing your mic for team chat.\n"
                        + "• Dual mix: Blends voice + game audio with automatic voice ducking.",
                "Add a floating camera or save recordings with zero extra CPU cost:\n\n"
                        + "• Drag the facecam anywhere, pinch to resize, or drag to the bottom target to close.\n"
                        + "• Enable Local MP4 recording on the Video tab to save VOD files to Movies/KRLiveStudio/.",
                "Keep sensitive screens private while staying live:\n\n"
                        + "• Tap Shield in the bottom broadcast dock before switching apps or entering passwords.\n"
                        + "• Viewers see a clean Be Right Back slate with audio muted while your RTMP stream stays connected."
        };

        float d = activity.getResources().getDisplayMetrics().density;
        int accentFill = AccentPalette.resolveAttrColor(activity, R.attr.colorAccentFill, R.color.accent_titanium_fill);
        int accentOnFill = AccentPalette.resolveAttrColor(activity, R.attr.colorAccentOnFill, R.color.text_on_accent);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.card_surface);
        int pad = (int) (20 * d);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout headerRow = new LinearLayout(activity);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvStep = new TextView(activity);
        tvStep.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        tvStep.setTextColor(activity.getColor(R.color.text_secondary));
        tvStep.setTextSize(12f);
        tvStep.setTypeface(font(activity, R.font.jakarta_semibold, Typeface.BOLD));

        TextView btnSkip = new TextView(activity);
        btnSkip.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, (int) (48 * d)));
        btnSkip.setGravity(Gravity.CENTER);
        btnSkip.setPadding((int) (12 * d), 0, (int) (4 * d), 0);
        btnSkip.setText("Skip");
        btnSkip.setTextColor(activity.getColor(R.color.text_tertiary));
        btnSkip.setTextSize(13f);
        btnSkip.setTypeface(font(activity, R.font.jakarta_semibold, Typeface.BOLD));
        btnSkip.setClickable(true);
        btnSkip.setFocusable(true);

        headerRow.addView(tvStep);
        headerRow.addView(btnSkip);
        root.addView(headerRow);

        TextView tvTitle = new TextView(activity);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = (int) (4 * d);
        tvTitle.setLayoutParams(titleLp);
        tvTitle.setTextColor(activity.getColor(R.color.text_primary));
        tvTitle.setTextSize(19f);
        tvTitle.setLetterSpacing(-0.02f);
        tvTitle.setTypeface(font(activity, R.font.jakarta_bold, Typeface.BOLD));
        root.addView(tvTitle);

        LinearLayout bodyCard = new LinearLayout(activity);
        bodyCard.setOrientation(LinearLayout.VERTICAL);
        bodyCard.setBackgroundResource(R.drawable.card_recessed);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = (int) (14 * d);
        bodyLp.bottomMargin = (int) (16 * d);
        bodyCard.setLayoutParams(bodyLp);
        int cPad = (int) (14 * d);
        bodyCard.setPadding(cPad, cPad, cPad, cPad);

        TextView tvDesc = new TextView(activity);
        tvDesc.setTextColor(activity.getColor(R.color.text_secondary));
        tvDesc.setTextSize(13f);
        tvDesc.setLineSpacing((int) (3 * d), 1.0f);
        tvDesc.setTypeface(font(activity, R.font.jakarta_regular, Typeface.NORMAL));
        bodyCard.addView(tvDesc);
        root.addView(bodyCard);

        final View[] dots = new View[stepTitles.length];
        LinearLayout dotsRow = new LinearLayout(activity);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dotsLp.bottomMargin = (int) (16 * d);
        dotsRow.setLayoutParams(dotsLp);
        for (int i = 0; i < stepTitles.length; i++) {
            View dot = new View(activity);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams((int) (26 * d), (int) (4 * d));
            dlp.leftMargin = (int) (3 * d);
            dlp.rightMargin = (int) (3 * d);
            dot.setLayoutParams(dlp);
            dots[i] = dot;
            dotsRow.addView(dot);
        }
        root.addView(dotsRow);

        LinearLayout navRow = new LinearLayout(activity);
        navRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnBack = makeButton(activity, "Back", R.drawable.btn_secondary,
                activity.getColor(R.color.text_primary), d);
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(0, (int) (48 * d), 1f);
        backLp.rightMargin = (int) (8 * d);
        btnBack.setLayoutParams(backLp);

        Button btnNext = makeButton(activity, "Next", R.drawable.btn_primary, accentOnFill, d);
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(0, (int) (48 * d), 1.35f);
        btnNext.setLayoutParams(nextLp);

        navRow.addView(btnBack);
        navRow.addView(btnNext);
        root.addView(navRow);

        AlertDialog dialog = new AlertDialog.Builder(activity).setView(root).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        final int[] current = {0};
        final Runnable render = () -> {
            int idx = current[0];
            tvStep.setText(stepCounters[idx]);
            tvTitle.setText(stepTitles[idx]);
            tvDesc.setText(stepBodies[idx]);
            btnBack.setVisibility(idx == 0 ? View.INVISIBLE : View.VISIBLE);
            btnNext.setText(idx == stepTitles.length - 1 ? "Done" : "Next");
            for (int i = 0; i < dots.length; i++) {
                GradientDrawable gd = new GradientDrawable();
                gd.setCornerRadius(4f * d);
                gd.setColor(i <= idx ? accentFill : activity.getColor(R.color.border_hairline));
                dots[i].setBackground(gd);
            }
            if (navigator != null) {
                navigator.onStepSelected(idx);
            }
        };

        render.run();

        btnSkip.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            dialog.dismiss();
        });
        btnBack.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (current[0] > 0) {
                current[0]--;
                render.run();
            }
        });
        btnNext.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (current[0] < stepTitles.length - 1) {
                current[0]++;
                render.run();
            } else {
                dialog.dismiss();
            }
        });

        dialog.show();
    }

    public static void showFaq(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        float d = activity.getResources().getDisplayMetrics().density;
        int accentOnFill = AccentPalette.resolveAttrColor(activity, R.attr.colorAccentOnFill, R.color.text_on_accent);

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundResource(R.drawable.card_surface);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        int pad = (int) (20 * d);
        scroll.setPadding(pad, pad, pad, pad);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);

        TextView tvTitle = new TextView(activity);
        tvTitle.setText("FAQ & Compatibility");
        tvTitle.setTextColor(activity.getColor(R.color.text_primary));
        tvTitle.setTextSize(19f);
        tvTitle.setLetterSpacing(-0.02f);
        tvTitle.setTypeface(font(activity, R.font.jakarta_bold, Typeface.BOLD));
        root.addView(tvTitle);

        TextView tvSub = new TextView(activity);
        tvSub.setText("System specifications and common streaming answers");
        tvSub.setTextColor(activity.getColor(R.color.text_secondary));
        tvSub.setTextSize(12.5f);
        tvSub.setTypeface(font(activity, R.font.jakarta_regular, Typeface.NORMAL));
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = (int) (3 * d);
        subLp.bottomMargin = (int) (14 * d);
        tvSub.setLayoutParams(subLp);
        root.addView(tvSub);

        String[][] items = {
                {
                        "Device & OS requirements",
                        "• Minimum: Android 8.0+ (API 26) with hardware H.264 MediaCodec & AAC-LC.\n"
                                + "• Recommended: Android 10–16 for internal game audio capture and MediaStore MP4 VOD recording.\n"
                                + "• Upload bandwidth: 2.5 Mbps+ for 720p, 5 Mbps+ for 1080p 60 fps."
                },
                {
                        "Finding your Stream Key on mobile",
                        "Pick your platform on the Stream tab and tap Get key. On Facebook or YouTube mobile browsers, open the browser menu and enable Desktop site to reveal your persistent Stream Key."
                },
                {
                        "Game sound vs. in-game voice chat",
                        "• Game sound captures clean internal audio and releases your microphone so you can talk in in-game team chat without conflict.\n"
                                + "• Dual mix blends your commentary and game audio with automatic voice ducking."
                },
                {
                        "Privacy Shield (Be Right Back slate)",
                        "Tapping Shield swaps screen capture to a live Be Right Back slate and mutes audio while keeping your RTMP ingest connection online."
                },
                {
                        "Local MP4 VOD storage",
                        "When Local MP4 recording is enabled, recordings are saved directly to Movies/KRLiveStudio/ with zero extra CPU encoding overhead."
                }
        };

        for (String[] item : items) {
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.card_recessed);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = (int) (10 * d);
            card.setLayoutParams(cardLp);
            int cPad = (int) (13 * d);
            card.setPadding(cPad, cPad, cPad, cPad);

            TextView q = new TextView(activity);
            q.setText(item[0]);
            q.setTextColor(activity.getColor(R.color.text_primary));
            q.setTextSize(13.5f);
            q.setTypeface(font(activity, R.font.jakarta_semibold, Typeface.BOLD));
            card.addView(q);

            TextView a = new TextView(activity);
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            aLp.topMargin = (int) (4 * d);
            a.setLayoutParams(aLp);
            a.setText(item[1]);
            a.setTextColor(activity.getColor(R.color.text_secondary));
            a.setTextSize(12.5f);
            a.setLineSpacing((int) (2 * d), 1.0f);
            a.setTypeface(font(activity, R.font.jakarta_regular, Typeface.NORMAL));
            card.addView(a);

            root.addView(card);
        }

        Button btnClose = makeButton(activity, "Done", R.drawable.btn_primary, accentOnFill, d);
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (48 * d));
        closeLp.topMargin = (int) (6 * d);
        btnClose.setLayoutParams(closeLp);
        root.addView(btnClose);

        AlertDialog dialog = new AlertDialog.Builder(activity).setView(scroll).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        btnClose.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            dialog.dismiss();
        });
        dialog.show();
    }

    public static void showFeedback(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        float d = activity.getResources().getDisplayMetrics().density;
        int accentOnFill = AccentPalette.resolveAttrColor(activity, R.attr.colorAccentOnFill, R.color.text_on_accent);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.card_surface);
        int pad = (int) (20 * d);
        root.setPadding(pad, pad, pad, pad);

        TextView tvTitle = new TextView(activity);
        tvTitle.setText("Send Feedback");
        tvTitle.setTextColor(activity.getColor(R.color.text_primary));
        tvTitle.setTextSize(19f);
        tvTitle.setLetterSpacing(-0.02f);
        tvTitle.setTypeface(font(activity, R.font.jakarta_bold, Typeface.BOLD));
        root.addView(tvTitle);

        TextView tvSub = new TextView(activity);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = (int) (4 * d);
        subLp.bottomMargin = (int) (14 * d);
        tvSub.setLayoutParams(subLp);
        tvSub.setText("Share a feature request, streaming note, or issue below.");
        tvSub.setTextColor(activity.getColor(R.color.text_secondary));
        tvSub.setTextSize(12.5f);
        tvSub.setTypeface(font(activity, R.font.jakarta_regular, Typeface.NORMAL));
        root.addView(tvSub);

        EditText etFeedback = new EditText(activity);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (110 * d));
        etLp.bottomMargin = (int) (16 * d);
        etFeedback.setLayoutParams(etLp);
        etFeedback.setBackgroundResource(R.drawable.edittext_bg);
        etFeedback.setGravity(Gravity.TOP | Gravity.START);
        int ePad = (int) (13 * d);
        etFeedback.setPadding(ePad, ePad, ePad, ePad);
        etFeedback.setHint("Describe your suggestion or issue");
        etFeedback.setHintTextColor(activity.getColor(R.color.text_tertiary));
        etFeedback.setTextColor(activity.getColor(R.color.text_primary));
        etFeedback.setTextSize(13.5f);
        etFeedback.setTypeface(font(activity, R.font.jakarta_regular, Typeface.NORMAL));
        root.addView(etFeedback);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = makeButton(activity, "Cancel", R.drawable.btn_secondary,
                activity.getColor(R.color.text_primary), d);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, (int) (48 * d), 1f);
        cancelLp.rightMargin = (int) (8 * d);
        btnCancel.setLayoutParams(cancelLp);

        Button btnSend = makeButton(activity, "Send", R.drawable.btn_primary, accentOnFill, d);
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(0, (int) (48 * d), 1.35f);
        btnSend.setLayoutParams(sendLp);

        btnRow.addView(btnCancel);
        btnRow.addView(btnSend);
        root.addView(btnRow);

        AlertDialog dialog = new AlertDialog.Builder(activity).setView(root).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSend.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            String msg = etFeedback.getText().toString().trim();
            String verName = "1.12.0";
            try {
                verName = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
            } catch (Exception ignored) {}
            String deviceInfo = "Device: " + Build.MANUFACTURER + " " + Build.MODEL
                    + " (Android " + Build.VERSION.RELEASE + " / SDK " + Build.VERSION.SDK_INT + ")\n"
                    + "App: KR Live Studio v" + verName + "\n\n"
                    + (msg.isEmpty() ? "[Feedback / Suggestion]" : msg);
            dialog.dismiss();
            try {
                Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
                emailIntent.setData(Uri.parse("mailto:eliakimrosilarts@gmail.com"));
                emailIntent.putExtra(Intent.EXTRA_SUBJECT, "KR Live Studio v" + verName + " Feedback (" + Build.MODEL + ")");
                emailIntent.putExtra(Intent.EXTRA_TEXT, deviceInfo);
                activity.startActivity(Intent.createChooser(emailIntent, "Send Feedback"));
            } catch (Exception e) {
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("KR Live Studio Feedback", deviceInfo));
                }
                Toast.makeText(activity, "Feedback copied to clipboard", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }
}

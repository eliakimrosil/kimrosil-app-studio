package com.phvat.calc;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DecimalFormat;

public class MainActivity extends Activity {

    public static final String PREFS_NAME = "ph_vat_prefs";
    public static final String KEY_THEME_MODE = "theme_mode"; // 0 = Auto, 1 = Light, 2 = Dark
    public static final String KEY_HAPTICS = "haptics_enabled";
    public static final String KEY_DEFAULT_INCLUSIVE = "default_inclusive";
    public static final String KEY_DEFAULT_WHT_BITS = "default_wht_bits";
    public static final String KEY_RESET_TIMESTAMP = "defaults_reset_ts";
    public static final String KEY_SAVED_AMOUNT = "saved_amount_text";
    public static final String KEY_SAVED_SENIOR = "saved_senior_pwd";
    public static final String KEY_SAVED_WHT_ON = "saved_wht_on";
    public static final String KEY_SAVED_VAT_BITS = "saved_vat_rate_bits";
    public static final String KEY_SAVED_WHT_ACTIVE_BITS = "saved_wht_active_bits";

    private int themeMode = 0;
    private String accentScheme = AccentPalette.MATCHA;
    private long lastHandledResetTs = 0L;

    // Header
    private View btnSettings;

    // Input & Mode (48dp hitbox wrappers + sleek visual pills)
    private EditText etAmount;
    private View btnModeInclusive;
    private View btnModeExclusive;
    private TextView tvModeInclusive;
    private TextView tvModeExclusive;

    // Adjustments & Tax Rates
    private Switch swSeniorPwd;
    private View chipVat12, chipVat0;
    private TextView tvVat12, tvVat0;
    private Switch swWht;
    private View llWhtRateRow;
    private View chipWhtNone, chipWht1, chipWht2, chipWht5;
    private TextView tvWhtNone, tvWht1, tvWht2, tvWht5;

    // Invoice Breakdown
    private TextView tvVatableVal;
    private TextView tvVatLabel, tvVatVal;
    private LinearLayout llDiscountRow;
    private TextView tvDiscountVal;
    private LinearLayout llWhtResultRow;
    private TextView tvWhtAmountLabel, tvWhtAmountVal;
    private TextView tvTotalVal;
    private LinearLayout llNetAfterWhtRow;
    private TextView tvNetAfterWhtVal;
    private TextView tvFormulaNote;

    // Numpad
    private Button btnKey0, btnKey1, btnKey2, btnKey3, btnKey4;
    private Button btnKey5, btnKey6, btnKey7, btnKey8, btnKey9;
    private Button btnKey00, btnKeyDot, btnKeyPlus, btnKeyMinus, btnKeyC;
    private View btnKeyDel;

    // Primary Action
    private View btnCopy;

    // State
    private boolean isInclusive = true;
    private boolean hapticsEnabled = true;
    private double defaultWhtRate = 0.02;
    private double customVatRate = 0.12;
    private double whtRate = 0.0;
    private SharedPreferences prefs;
    private Vibrator vibrator;

    private final DecimalFormat currencyFmt = new DecimalFormat("₱#,##0.00");
    private final DecimalFormat plainFmt = new DecimalFormat("#.##");
    private final DecimalFormat pctFmt = new DecimalFormat("0.##'%'");

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        themeMode = sp.getInt(KEY_THEME_MODE, 0);

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        if (themeMode == 1) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_NO;
        } else if (themeMode == 2) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
        }
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (themeMode == 1) {
            setTheme(R.style.AppTheme_Light);
        } else if (themeMode == 2) {
            setTheme(R.style.AppTheme_Dark);
        } else {
            setTheme(R.style.AppTheme);
        }
        accentScheme = AccentPalette.applyOverlay(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        lastHandledResetTs = prefs.getLong(KEY_RESET_TIMESTAMP, 0L);

        loadPreferences(true);
        initViews();

        // Restore live input & calculator state across rotation / recreation / process death
        String restoredAmount = savedInstanceState != null
                ? savedInstanceState.getString(KEY_SAVED_AMOUNT, prefs.getString(KEY_SAVED_AMOUNT, ""))
                : prefs.getString(KEY_SAVED_AMOUNT, "");
        if (savedInstanceState != null) {
            isInclusive = savedInstanceState.getBoolean("state_inc", isInclusive);
            customVatRate = savedInstanceState.getDouble("state_vat", customVatRate);
            whtRate = savedInstanceState.getDouble("state_wht", whtRate);
            if (swSeniorPwd != null) swSeniorPwd.setChecked(savedInstanceState.getBoolean("state_pwd", false));
            if (swWht != null) swWht.setChecked(savedInstanceState.getBoolean("state_wht_on", false));
        } else {
            customVatRate = Double.longBitsToDouble(
                    prefs.getLong(KEY_SAVED_VAT_BITS, Double.doubleToLongBits(0.12)));
            whtRate = Double.longBitsToDouble(
                    prefs.getLong(KEY_SAVED_WHT_ACTIVE_BITS, Double.doubleToLongBits(0.0)));
            if (swSeniorPwd != null) swSeniorPwd.setChecked(prefs.getBoolean(KEY_SAVED_SENIOR, false));
            if (swWht != null) swWht.setChecked(prefs.getBoolean(KEY_SAVED_WHT_ON, false));
        }
        if (etAmount != null && restoredAmount != null && !restoredAmount.isEmpty()) {
            etAmount.setText(restoredAmount);
            etAmount.setSelection(restoredAmount.length());
        }

        setupListeners();
        refreshAllVisualStates();
        calculate();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        String curAmt = etAmount != null ? etAmount.getText().toString() : "";
        outState.putString(KEY_SAVED_AMOUNT, curAmt);
        outState.putBoolean("state_inc", isInclusive);
        outState.putDouble("state_vat", customVatRate);
        outState.putDouble("state_wht", whtRate);
        outState.putBoolean("state_pwd", swSeniorPwd != null && swSeniorPwd.isChecked());
        outState.putBoolean("state_wht_on", swWht != null && swWht.isChecked());
        persistLiveState();
    }

    private void persistLiveState() {
        if (prefs == null) return;
        String curAmt = etAmount != null ? etAmount.getText().toString() : "";
        prefs.edit()
                .putString(KEY_SAVED_AMOUNT, curAmt)
                .putBoolean(KEY_SAVED_SENIOR, swSeniorPwd != null && swSeniorPwd.isChecked())
                .putBoolean(KEY_SAVED_WHT_ON, swWht != null && swWht.isChecked())
                .putLong(KEY_SAVED_VAT_BITS, Double.doubleToLongBits(customVatRate))
                .putLong(KEY_SAVED_WHT_ACTIVE_BITS, Double.doubleToLongBits(whtRate))
                .apply();
    }

    @Override
    protected void onResume() {
        super.onResume();
        int savedMode = prefs.getInt(KEY_THEME_MODE, 0);
        String savedAccent = AccentPalette.getSavedScheme(this);
        if (savedMode != themeMode || !savedAccent.equals(accentScheme)) {
            recreate();
            return;
        }

        long resetTs = prefs.getLong(KEY_RESET_TIMESTAMP, 0L);
        if (resetTs != lastHandledResetTs) {
            lastHandledResetTs = resetTs;
            loadPreferences(true);
            customVatRate = 0.12;
            whtRate = 0.0;
            if (etAmount != null) etAmount.setText("");
            if (swSeniorPwd != null) swSeniorPwd.setChecked(false);
            if (swWht != null) swWht.setChecked(false);
            persistLiveState();
            refreshAllVisualStates();
            calculate();
        } else {
            loadPreferences(false);
            if (swWht != null && swWht.isChecked() && whtRate == 0.0) {
                whtRate = defaultWhtRate;
                refreshWhtRateChips();
                calculate();
            }
        }
    }

    private void loadPreferences(boolean applyDefaultMode) {
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true);
        defaultWhtRate = Double.longBitsToDouble(
                prefs.getLong(KEY_DEFAULT_WHT_BITS, Double.doubleToLongBits(0.02)));
        if (applyDefaultMode) {
            isInclusive = prefs.getBoolean(KEY_DEFAULT_INCLUSIVE, true);
        }
    }

    private void initViews() {
        btnSettings = findViewById(R.id.btn_settings);

        etAmount = findViewById(R.id.et_amount);
        btnModeInclusive = findViewById(R.id.btn_mode_inclusive);
        btnModeExclusive = findViewById(R.id.btn_mode_exclusive);
        tvModeInclusive = findViewById(R.id.tv_mode_inclusive);
        tvModeExclusive = findViewById(R.id.tv_mode_exclusive);

        if (etAmount != null) {
            etAmount.setShowSoftInputOnFocus(false);
        }

        swSeniorPwd = findViewById(R.id.sw_senior_pwd);
        chipVat12 = findViewById(R.id.chip_vat_12);
        chipVat0 = findViewById(R.id.chip_vat_0);
        tvVat12 = findViewById(R.id.tv_vat_12);
        tvVat0 = findViewById(R.id.tv_vat_0);

        swWht = findViewById(R.id.sw_wht);
        llWhtRateRow = findViewById(R.id.ll_wht_rate_row);
        chipWhtNone = findViewById(R.id.chip_wht_none);
        chipWht1 = findViewById(R.id.chip_wht_1);
        chipWht2 = findViewById(R.id.chip_wht_2);
        chipWht5 = findViewById(R.id.chip_wht_5);
        tvWhtNone = findViewById(R.id.tv_wht_none);
        tvWht1 = findViewById(R.id.tv_wht_1);
        tvWht2 = findViewById(R.id.tv_wht_2);
        tvWht5 = findViewById(R.id.tv_wht_5);

        tvVatableVal = findViewById(R.id.tv_vatable_val);
        tvVatLabel = findViewById(R.id.tv_vat_label);
        tvVatVal = findViewById(R.id.tv_vat_val);
        llDiscountRow = findViewById(R.id.ll_discount_row);
        tvDiscountVal = findViewById(R.id.tv_discount_val);
        llWhtResultRow = findViewById(R.id.ll_wht_result_row);
        tvWhtAmountLabel = findViewById(R.id.tv_wht_amount_label);
        tvWhtAmountVal = findViewById(R.id.tv_wht_amount_val);
        tvTotalVal = findViewById(R.id.tv_total_val);
        llNetAfterWhtRow = findViewById(R.id.ll_net_after_wht_row);
        tvNetAfterWhtVal = findViewById(R.id.tv_net_after_wht_val);
        tvFormulaNote = findViewById(R.id.tv_formula_note);

        btnKey0 = findViewById(R.id.btn_key_0);
        btnKey1 = findViewById(R.id.btn_key_1);
        btnKey2 = findViewById(R.id.btn_key_2);
        btnKey3 = findViewById(R.id.btn_key_3);
        btnKey4 = findViewById(R.id.btn_key_4);
        btnKey5 = findViewById(R.id.btn_key_5);
        btnKey6 = findViewById(R.id.btn_key_6);
        btnKey7 = findViewById(R.id.btn_key_7);
        btnKey8 = findViewById(R.id.btn_key_8);
        btnKey9 = findViewById(R.id.btn_key_9);
        btnKey00 = findViewById(R.id.btn_key_00);
        btnKeyDot = findViewById(R.id.btn_key_dot);
        btnKeyPlus = findViewById(R.id.btn_key_plus);
        btnKeyMinus = findViewById(R.id.btn_key_minus);
        btnKeyDel = findViewById(R.id.btn_key_del);
        btnKeyC = findViewById(R.id.btn_key_c);

        btnCopy = findViewById(R.id.btn_copy);
    }

    private void setupListeners() {
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> {
                haptic(18);
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            });
        }

        if (etAmount != null) {
            etAmount.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
                @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                    persistLiveState();
                    calculate();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        if (btnModeInclusive != null) {
            btnModeInclusive.setOnClickListener(v -> {
                if (!isInclusive) {
                    isInclusive = true;
                    persistLiveState();
                    refreshVatModeSegments();
                    calculate();
                    haptic(15);
                }
            });
        }

        if (btnModeExclusive != null) {
            btnModeExclusive.setOnClickListener(v -> {
                if (isInclusive) {
                    isInclusive = false;
                    persistLiveState();
                    refreshVatModeSegments();
                    calculate();
                    haptic(15);
                }
            });
        }

        if (swSeniorPwd != null) {
            swSeniorPwd.setOnCheckedChangeListener((btn, checked) -> {
                persistLiveState();
                calculate();
                haptic(15);
            });
        }

        if (chipVat12 != null) {
            chipVat12.setOnClickListener(v -> {
                customVatRate = 0.12;
                persistLiveState();
                refreshVatRateChips();
                calculate();
                haptic(15);
            });
        }

        if (chipVat0 != null) {
            chipVat0.setOnClickListener(v -> {
                customVatRate = 0.0;
                persistLiveState();
                refreshVatRateChips();
                calculate();
                haptic(15);
            });
        }

        if (swWht != null) {
            swWht.setOnCheckedChangeListener((btn, checked) -> {
                updateWhtVisibility();
                if (checked && whtRate == 0.0) {
                    whtRate = defaultWhtRate;
                    refreshWhtRateChips();
                }
                persistLiveState();
                calculate();
                haptic(15);
            });
        }

        if (chipWhtNone != null) chipWhtNone.setOnClickListener(v -> { whtRate = 0.0;  persistLiveState(); refreshWhtRateChips(); calculate(); haptic(15); });
        if (chipWht1 != null)    chipWht1.setOnClickListener(v ->    { whtRate = 0.01; persistLiveState(); refreshWhtRateChips(); calculate(); haptic(15); });
        if (chipWht2 != null)    chipWht2.setOnClickListener(v ->    { whtRate = 0.02; persistLiveState(); refreshWhtRateChips(); calculate(); haptic(15); });
        if (chipWht5 != null)    chipWht5.setOnClickListener(v ->    { whtRate = 0.05; persistLiveState(); refreshWhtRateChips(); calculate(); haptic(15); });

        setupNumpadKey(btnKey0, "0");
        setupNumpadKey(btnKey1, "1");
        setupNumpadKey(btnKey2, "2");
        setupNumpadKey(btnKey3, "3");
        setupNumpadKey(btnKey4, "4");
        setupNumpadKey(btnKey5, "5");
        setupNumpadKey(btnKey6, "6");
        setupNumpadKey(btnKey7, "7");
        setupNumpadKey(btnKey8, "8");
        setupNumpadKey(btnKey9, "9");
        setupNumpadKey(btnKey00, "00");
        setupNumpadKey(btnKeyDot, ".");
        setupNumpadKey(btnKeyPlus, "+");
        setupNumpadKey(btnKeyMinus, "-");

        if (btnKeyDel != null) {
            btnKeyDel.setOnClickListener(v -> deleteCharacter());
            btnKeyDel.setOnLongClickListener(v -> {
                clearInput();
                return true;
            });
        }

        if (btnKeyC != null) {
            btnKeyC.setOnClickListener(v -> clearInput());
        }

        if (btnCopy != null) {
            btnCopy.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                copySummary();
            });
        }
    }

    private void refreshAllVisualStates() {
        refreshVatModeSegments();
        refreshVatRateChips();
        refreshWhtRateChips();
        updateWhtVisibility();
    }

    private void styleSegmentTab(TextView tv, boolean active) {
        if (tv == null) return;
        Typeface semi = null;
        Typeface med = null;
        try {
            semi = getResources().getFont(R.font.jakarta_semibold);
            med = getResources().getFont(R.font.jakarta_medium);
        } catch (Throwable ignored) {}

        int onAccentColor = AccentPalette.resolveAttrColor(this, R.attr.colorAccentOnFill, R.color.text_on_accent);
        tv.setBackgroundResource(active ? R.drawable.bg_segmented_active : R.drawable.bg_segmented_inactive);
        tv.setTextColor(active ? onAccentColor : getColor(R.color.text_secondary));
        if (active && semi != null) {
            tv.setTypeface(semi);
        } else if (!active && med != null) {
            tv.setTypeface(med);
        }
    }

    private void refreshVatModeSegments() {
        styleSegmentTab(tvModeInclusive, isInclusive);
        styleSegmentTab(tvModeExclusive, !isInclusive);
    }

    private void refreshVatRateChips() {
        boolean is12 = Math.abs(customVatRate - 0.12) < 0.0001;
        styleSegmentTab(tvVat12, is12);
        styleSegmentTab(tvVat0, !is12);
    }

    private void refreshWhtRateChips() {
        TextView[] pills = {tvWhtNone, tvWht1, tvWht2, tvWht5};
        double[] rates = {0.0, 0.01, 0.02, 0.05};
        for (int i = 0; i < pills.length; i++) {
            boolean active = Math.abs(whtRate - rates[i]) < 0.0001;
            styleSegmentTab(pills[i], active);
        }
    }

    private void updateWhtVisibility() {
        if (swWht == null) return;
        boolean on = swWht.isChecked();
        if (llWhtRateRow != null) llWhtRateRow.setVisibility(on ? View.VISIBLE : View.GONE);
        if (llWhtResultRow != null) llWhtResultRow.setVisibility(on ? View.VISIBLE : View.GONE);
        if (llNetAfterWhtRow != null) llNetAfterWhtRow.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void setupNumpadKey(Button btn, final String text) {
        if (btn == null) return;
        btn.setOnClickListener(v -> insertText(text));
    }

    private void insertText(String str) {
        haptic(12);
        if (etAmount == null) return;
        int start = Math.max(etAmount.getSelectionStart(), 0);
        int end = Math.max(etAmount.getSelectionEnd(), 0);
        Editable editable = etAmount.getText();
        if (editable == null) {
            etAmount.setText(str);
            etAmount.setSelection(str.length());
            return;
        }
        editable.replace(Math.min(start, end), Math.max(start, end), str);
    }

    private void deleteCharacter() {
        haptic(12);
        if (etAmount == null) return;
        Editable editable = etAmount.getText();
        if (editable == null || editable.length() == 0) return;
        int start = etAmount.getSelectionStart();
        int end = etAmount.getSelectionEnd();
        if (start != end) {
            editable.delete(Math.min(start, end), Math.max(start, end));
        } else if (start > 0) {
            editable.delete(start - 1, start);
        } else {
            editable.delete(editable.length() - 1, editable.length());
        }
    }

    private void clearInput() {
        haptic(20);
        if (etAmount != null) {
            etAmount.setText("");
        }
    }

    // ─── Calculation Engine ───────────────────────────────────────────────────
    private double parseInput() {
        if (etAmount == null) return 0.0;
        String str = etAmount.getText().toString().trim();
        if (str.isEmpty()) return 0.0;
        try {
            double val = evalExpression(str);
            if (Double.isNaN(val) || Double.isInfinite(val)) return 0.0;
            return Math.max(0.0, Math.min(val, 1e12));
        } catch (Exception e) {
            return 0.0;
        }
    }

    private int pos;
    private String curExpr;

    private double evalExpression(String expr) {
        curExpr = expr.trim();
        pos = 0;
        return parseAS();
    }

    private double parseAS() {
        double result = parseMD();
        while (pos < curExpr.length()) {
            char c = curExpr.charAt(pos);
            if (c == '+') { pos++; result += parseMD(); }
            else if (c == '-') { pos++; result -= parseMD(); }
            else break;
        }
        return result;
    }

    private double parseMD() {
        double result = parseNum();
        while (pos < curExpr.length()) {
            char c = curExpr.charAt(pos);
            if (c == '*') { pos++; result *= parseNum(); }
            else if (c == '/') { pos++; double d = parseNum(); result = d != 0 ? result / d : 0; }
            else break;
        }
        return result;
    }

    private double parseNum() {
        while (pos < curExpr.length() && curExpr.charAt(pos) == ' ') pos++;
        int start = pos;
        if (pos < curExpr.length() && curExpr.charAt(pos) == '-') pos++;
        boolean seenDot = false;
        while (pos < curExpr.length()) {
            char ch = curExpr.charAt(pos);
            if (Character.isDigit(ch)) {
                pos++;
            } else if (ch == '.' && !seenDot) {
                seenDot = true;
                pos++;
            } else {
                break;
            }
        }
        String token = curExpr.substring(start, pos).trim();
        if (token.isEmpty() || token.equals("-") || token.equals(".") || token.equals("-.")) {
            return 0.0;
        }
        return Double.parseDouble(token);
    }

    private void calculate() {
        double input = parseInput();
        boolean isSeniorPwd = swSeniorPwd != null && swSeniorPwd.isChecked();
        boolean useWht = swWht != null && swWht.isChecked();

        double vatRate = isSeniorPwd ? 0.0 : customVatRate;
        double vatDivisor = 1.0 + vatRate;

        double vatableSales, vatAmount, discount = 0.0, total;

        if (isSeniorPwd) {
            vatableSales = isInclusive ? (input / 1.12) : input;
            vatAmount = 0.0;
            discount = vatableSales * 0.20;
            total = vatableSales - discount;

            if (llDiscountRow != null) llDiscountRow.setVisibility(View.VISIBLE);
            if (tvDiscountVal != null) tvDiscountVal.setText("-" + currencyFmt.format(discount));
            if (tvVatLabel != null) tvVatLabel.setText("VAT (Senior / PWD)");
            if (tvVatVal != null) tvVatVal.setText("₱0.00 · Exempt");
            if (tvFormulaNote != null) {
                tvFormulaNote.setText("RA 9994 · Net = Amount ÷ 1.12 · VAT Exempt · 20% Off");
            }
        } else {
            if (llDiscountRow != null) llDiscountRow.setVisibility(View.GONE);
            if (tvVatLabel != null) tvVatLabel.setText(getString(R.string.vat_amount));

            if (vatRate == 0.0) {
                vatableSales = input;
                vatAmount = 0.0;
                total = input;
                if (tvVatVal != null) tvVatVal.setText("₱0.00 · Exempt");
                if (tvFormulaNote != null) tvFormulaNote.setText("Zero-rated / VAT-exempt transaction");
            } else if (isInclusive) {
                vatableSales = input / vatDivisor;
                vatAmount = input - vatableSales;
                total = input;
                if (tvVatVal != null) tvVatVal.setText(currencyFmt.format(vatAmount));
                if (tvFormulaNote != null) {
                    tvFormulaNote.setText("Net = Amount ÷ " + plainFmt.format(vatDivisor)
                            + " · " + pctFmt.format(vatRate * 100) + " VAT = Gross − Net");
                }
            } else {
                vatableSales = input;
                vatAmount = input * vatRate;
                total = input + vatAmount;
                if (tvVatVal != null) tvVatVal.setText(currencyFmt.format(vatAmount));
                if (tvFormulaNote != null) {
                    tvFormulaNote.setText("Output VAT = Net × " + plainFmt.format(vatRate) + " · Total = Net + VAT");
                }
            }
        }

        if (tvVatableVal != null) tvVatableVal.setText(currencyFmt.format(vatableSales));
        if (tvTotalVal != null) tvTotalVal.setText(currencyFmt.format(total));

        if (useWht) {
            double whtAmount = vatableSales * whtRate;
            double netAfterWht = total - whtAmount;

            if (llWhtResultRow != null) llWhtResultRow.setVisibility(View.VISIBLE);
            if (llNetAfterWhtRow != null) llNetAfterWhtRow.setVisibility(View.VISIBLE);
            if (tvWhtAmountVal != null) tvWhtAmountVal.setText("-" + currencyFmt.format(whtAmount));
            if (tvNetAfterWhtVal != null) tvNetAfterWhtVal.setText(currencyFmt.format(netAfterWht));
            if (tvWhtAmountLabel != null) {
                tvWhtAmountLabel.setText("Less: EWT (" + pctFmt.format(whtRate * 100) + ")");
            }
        } else {
            if (llWhtResultRow != null) llWhtResultRow.setVisibility(View.GONE);
            if (llNetAfterWhtRow != null) llNetAfterWhtRow.setVisibility(View.GONE);
        }
    }

    // ─── Copy Summary ─────────────────────────────────────────────────────────
    private void copySummary() {
        String inputStr = etAmount != null ? etAmount.getText().toString().trim() : "";
        if (inputStr.isEmpty()) inputStr = "0.00";

        boolean isSeniorPwd = swSeniorPwd != null && swSeniorPwd.isChecked();
        StringBuilder sb = new StringBuilder();
        sb.append("--- VatCal PH Invoice Breakdown ---\n");
        sb.append("Mode:           ").append(isInclusive ? "VAT Inclusive" : "VAT Exclusive").append("\n");
        sb.append("VAT Rate:       ").append(isSeniorPwd ? "Exempt (Senior/PWD)" : pctFmt.format(customVatRate * 100)).append("\n");
        sb.append("Entered Amount: ₱").append(inputStr).append("\n");
        sb.append("Vatable Sales:  ").append(tvVatableVal.getText()).append("\n");
        sb.append("12% Output VAT: ").append(tvVatVal.getText()).append("\n");
        if (isSeniorPwd) {
            sb.append("Senior/PWD 20%: ").append(tvDiscountVal.getText()).append("\n");
        }
        sb.append("Total Payable:  ").append(tvTotalVal.getText()).append("\n");
        if (swWht != null && swWht.isChecked()) {
            sb.append("Less EWT:       ").append(tvWhtAmountVal.getText()).append("\n");
            sb.append("Net Receivable: ").append(tvNetAfterWhtVal.getText()).append("\n");
        }
        sb.append("Calculated via VatCal PH · https://apps.kimrosil.com/ph-vat-calculator/");

        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("VatCal PH Invoice", sb.toString()));
            Toast.makeText(this, "Invoice breakdown copied", Toast.LENGTH_SHORT).show();
        }
        haptic(28);
    }

    private void haptic(int ms) {
        if (!hapticsEnabled || vibrator == null || !vibrator.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vibrator.vibrate(ms);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int kc = event.getKeyCode();
            if (event.isCtrlPressed() && kc == KeyEvent.KEYCODE_C) {
                copySummary();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_ESCAPE) {
                clearInput();
                return true;
            }
            if (event.isAltPressed()) {
                if (kc == KeyEvent.KEYCODE_T) {
                    int next = (themeMode + 1) % 3;
                    prefs.edit().putInt(KEY_THEME_MODE, next).apply();
                    recreate();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_I) {
                    isInclusive = true;
                    refreshVatModeSegments();
                    calculate();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_E) {
                    isInclusive = false;
                    refreshVatModeSegments();
                    calculate();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_S && swSeniorPwd != null) {
                    swSeniorPwd.setChecked(!swSeniorPwd.isChecked());
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_W && swWht != null) {
                    swWht.setChecked(!swWht.isChecked());
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }
}

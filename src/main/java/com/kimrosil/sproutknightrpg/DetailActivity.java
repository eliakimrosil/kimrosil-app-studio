package com.kimrosil.sproutknightrpg;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Knight Adventure Journal Activity.
 * Displays persistent combat logs, monster encouters, and historical battle achievements.
 */
public class DetailActivity extends Activity {

    private DatabaseHelper dbHelper;
    private ListView lvCombatHistory;
    private LinearLayout llEmptyState;
    private Button btnBack;
    private Button btnClearHistory;
    private ArrayAdapter<DatabaseHelper.CombatLogEntry> adapter;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences("sprout-knight-rpg_prefs", MODE_PRIVATE);
        int mode = prefs.getInt("pref_theme_mode", 0);

        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        if (mode == 1) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_NO;
        } else if (mode == 2) {
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
        } else {
            int systemNight = Settings.Secure.getInt(newBase.getContentResolver(), "ui_night_mode", 0);
            if (systemNight == 2) {
                config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
            } else {
                config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_NO;
            }
        }
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        dbHelper = new DatabaseHelper(this);
        lvCombatHistory = findViewById(R.id.lvCombatHistory);
        llEmptyState = findViewById(R.id.llEmptyState);
        btnBack = findViewById(R.id.btnBack);
        btnClearHistory = findViewById(R.id.btnClearHistory);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                finish();
            }
        });

        btnClearHistory.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                dbHelper.clearCombatLogs();
                Toast.makeText(DetailActivity.this, "Adventure journal cleared.", Toast.LENGTH_SHORT).show();
                loadJournal();
            }
        });

        loadJournal();
    }

    private void loadJournal() {
        final List<DatabaseHelper.CombatLogEntry> entries = dbHelper.getAllCombatLogs();
        if (entries.isEmpty()) {
            llEmptyState.setVisibility(View.VISIBLE);
            lvCombatHistory.setVisibility(View.GONE);
        } else {
            llEmptyState.setVisibility(View.GONE);
            lvCombatHistory.setVisibility(View.VISIBLE);

            adapter = new ArrayAdapter<DatabaseHelper.CombatLogEntry>(this, R.layout.item_combat_log, entries) {
                @Override
                public View getView(int position, View convertView, ViewGroup parent) {
                    if (convertView == null) {
                        convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_combat_log, parent, false);
                    }
                    DatabaseHelper.CombatLogEntry entry = getItem(position);
                    if (entry != null) {
                        TextView tvTitle = convertView.findViewById(R.id.tvItemTitle);
                        TextView tvTime = convertView.findViewById(R.id.tvItemTime);
                        TextView tvDesc = convertView.findViewById(R.id.tvItemDesc);

                        tvTitle.setText(entry.title);
                        tvTime.setText(entry.timestamp);
                        tvDesc.setText(entry.details);
                    }
                    return convertView;
                }
            };
            lvCombatHistory.setAdapter(adapter);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE || event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                finish();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (dbHelper != null) {
            dbHelper.close();
        }
    }
}

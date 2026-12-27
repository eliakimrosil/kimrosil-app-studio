package com.kimrosil.sproutknightrpg;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Random;

/**
 * Main Controller for SproutKnight: 2D Action Fighting Arena & Cozy Forest RPG.
 * Coordinates 60 FPS real-time kinematics, combo chains, precision parries,
 * campfire healing, forge upgrades, and dual tactile control pads.
 */
public class MainActivity extends Activity implements SproutBattleCanvasView.BattleListener {

    private DatabaseHelper dbHelper;
    private ProceduralRpgAudio audio;
    private Vibrator vibrator;

    private TextView tvHeroLevel;
    private TextView tvGoldAcorns;
    private TextView tvDewdrops;

    private Button btnCampfire;
    private Button btnForge;
    private Button btnJournal;
    private Button btnThemeToggle;
    private Button btnSoundToggle;

    private TextView tvHeroGear;
    private ProgressBar pbHeroHp;
    private TextView tvHeroHp;
    private ProgressBar pbHeroMp;
    private TextView tvHeroMp;

    private TextView tvEnemyName;
    private ProgressBar pbEnemyHp;
    private TextView tvEnemyHp;
    private ProgressBar pbEnemyPoise;
    private TextView tvEnemyPoise;
    private TextView tvEnemyReward;

    private TextView tvCombatLog;
    private SproutBattleCanvasView battleCanvas;

    // Tactile Fighting Deck Containers & Buttons
    private View llBattleDeckContainer;
    private LinearLayout llMovementControls;
    private View llBattleActions;
    private MobaJoystickView mobaJoystick;
    private TextView tvPotionCount;

    private Button btnMoveLeft;
    private Button btnMoveRight;
    private Button btnJump;
    private Button btnRoll;

    private Button btnAttack;
    private Button btnGuard;
    private Button btnMagic;
    private Button btnUlt;
    private Button btnPotion;
    private Button btnNextBattle;
    private TextView tvAdNotice;

    private int themeMode = 0; // 0=Auto, 1=Light, 2=Dark
    private final Random random = new Random();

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
        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);
        audio = new ProceduralRpgAudio();
        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Exception ignored) {}

        SharedPreferences prefs = getSharedPreferences("sprout-knight-rpg_prefs", MODE_PRIVATE);
        themeMode = prefs.getInt("pref_theme_mode", 0);

        initViews();
        setupListeners();
        setupStatusBar();
        refreshHUD();
    }

    private void triggerVibration(long ms) {
        try {
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(ms);
                }
            }
        } catch (Exception ignored) {}
    }

    private void initViews() {
        tvHeroLevel = findViewById(R.id.tvHeroLevel);
        tvGoldAcorns = findViewById(R.id.tvGoldAcorns);
        tvDewdrops = findViewById(R.id.tvDewdrops);

        btnCampfire = findViewById(R.id.btnCampfire);
        btnForge = findViewById(R.id.btnForge);
        btnJournal = findViewById(R.id.btnJournal);
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        btnSoundToggle = findViewById(R.id.btnSoundToggle);

        tvHeroGear = findViewById(R.id.tvHeroGear);
        pbHeroHp = findViewById(R.id.pbHeroHp);
        tvHeroHp = findViewById(R.id.tvHeroHp);
        pbHeroMp = findViewById(R.id.pbHeroMp);
        tvHeroMp = findViewById(R.id.tvHeroMp);

        tvEnemyName = findViewById(R.id.tvEnemyName);
        pbEnemyHp = findViewById(R.id.pbEnemyHp);
        tvEnemyHp = findViewById(R.id.tvEnemyHp);
        pbEnemyPoise = findViewById(R.id.pbEnemyPoise);
        tvEnemyPoise = findViewById(R.id.tvEnemyPoise);
        tvEnemyReward = findViewById(R.id.tvEnemyReward);

        tvCombatLog = findViewById(R.id.tvCombatLog);
        battleCanvas = findViewById(R.id.battleCanvas);
        battleCanvas.setAudio(audio);
        battleCanvas.setBattleListener(this);

        llBattleDeckContainer = findViewById(R.id.llBattleDeckContainer);
        llMovementControls = findViewById(R.id.llMovementControls);
        llBattleActions = findViewById(R.id.llBattleActions);

        mobaJoystick = findViewById(R.id.mobaJoystick);
        tvPotionCount = findViewById(R.id.tvPotionCount);

        btnMoveLeft = findViewById(R.id.btnMoveLeft);
        btnMoveRight = findViewById(R.id.btnMoveRight);
        btnJump = findViewById(R.id.btnJump);
        btnRoll = findViewById(R.id.btnRoll);

        btnAttack = findViewById(R.id.btnAttack);
        btnGuard = findViewById(R.id.btnGuard);
        btnMagic = findViewById(R.id.btnMagic);
        btnUlt = findViewById(R.id.btnUlt);
        btnPotion = findViewById(R.id.btnPotion);
        btnNextBattle = findViewById(R.id.btnNextBattle);
        tvAdNotice = findViewById(R.id.tvAdNotice);

        updateThemeButtonLabel();
    }

    private void setupStatusBar() {
        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        battleCanvas.setNightMode(isNight);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                if (!isNight) {
                    controller.setSystemBarsAppearance(
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    );
                } else {
                    controller.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                }
            }
        }
    }

    private void setupListeners() {
        // --- 1. Continuous Mobility Listeners (MOBA Virtual Analog Joystick) ---
        if (mobaJoystick != null) {
            mobaJoystick.setJoystickListener(new MobaJoystickView.JoystickListener() {
                @Override
                public void onJoystickMoved(float xPercent, float yPercent) {
                    battleCanvas.setMoveInput(xPercent);
                }

                @Override
                public void onJoystickReleased() {
                    battleCanvas.setMoveInput(0f);
                }
            });
        }

        if (btnMoveLeft != null) {
            btnMoveLeft.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    int action = event.getAction();
                    if (action == MotionEvent.ACTION_DOWN) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        battleCanvas.setMoveInput(-1f);
                        return true;
                    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        battleCanvas.setMoveInput(0f);
                        return true;
                    }
                    return false;
                }
            });
        }

        if (btnMoveRight != null) {
            btnMoveRight.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    int action = event.getAction();
                    if (action == MotionEvent.ACTION_DOWN) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        battleCanvas.setMoveInput(1f);
                        return true;
                    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        battleCanvas.setMoveInput(0f);
                        return true;
                    }
                    return false;
                }
            });
        }

        btnJump.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                battleCanvas.triggerJump();
            }
        });

        btnRoll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                triggerVibration(20);
                battleCanvas.triggerDodgeRoll();
            }
        });

        // --- 2. Real-Time Combat Action Listeners ---

        // Strike Action: Real-Time 3-Hit Combo Chain
        btnAttack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
                if (hero.currentHp <= 0) return;

                int baseAtk = hero.getEffectiveAttack();
                boolean isCrit = random.nextInt(100) < hero.getCritRatePercent();
                int variance = random.nextInt(7) - 3;
                int damage = Math.max(1, baseAtk + variance);
                if (isCrit) damage = (int) (damage * 1.75f);
                triggerVibration(isCrit ? 45 : 18);

                battleCanvas.triggerHeroAttackCombo(damage, hero.weaponTier, isCrit);
            }
        });

        // Guard / Parry Action: Tap for Parry window (220ms), Hold for Continuous Block
        btnGuard.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getAction();
                if (action == MotionEvent.ACTION_DOWN) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    battleCanvas.startGuard();
                    return true;
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    battleCanvas.stopGuard();
                    return true;
                }
                return false;
            }
        });

        // Magic Spell Cast: Real-Time Projectile Launch
        btnMagic.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
                if (hero.currentHp <= 0) return;

                int cost = hero.getSpellCost();
                if (hero.currentMp < cost) {
                    triggerVibration(15);
                    Toast.makeText(MainActivity.this, "Not enough MP! Need " + cost + " MP", Toast.LENGTH_SHORT).show();
                    return;
                }

                triggerVibration(35);
                hero.currentMp -= cost;

                int damage = 0;
                int heal = 0;

                if (hero.magicTier == 1) {
                    heal = 35;
                    hero.currentHp = Math.min(hero.maxHp, hero.currentHp + heal);
                    tvCombatLog.setText("Cast Dewdrop Shield! Restored " + heal + " HP with water blessing.");
                } else if (hero.magicTier == 2) {
                    damage = 50 + (hero.level * 6);
                    tvCombatLog.setText("Cast Solar Flare! Scorched the enemy for " + damage + " radiant damage!");
                } else if (hero.magicTier == 3) {
                    damage = 80 + (hero.level * 9);
                    tvCombatLog.setText("Cast Bramble Entangle! Rooted the enemy for " + damage + " thorn damage!");
                } else {
                    damage = 125 + (hero.level * 14);
                    tvCombatLog.setText("Cast Firefly Swarm! Unleashed celestial starlight for " + damage + " damage!");
                }

                dbHelper.saveHeroStats(hero);
                refreshHUD();
                battleCanvas.triggerHeroMagic(hero.magicTier, damage, heal);
            }
        });

        // MOBA Ultimate Skill (Verdant Sunburst Cyclone)
        if (btnUlt != null) {
            btnUlt.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
                    if (hero.currentHp <= 0) return;

                    if (!battleCanvas.isUltReady()) {
                        triggerVibration(15);
                        Toast.makeText(MainActivity.this, "Ultimate charging! (" + (int)battleCanvas.getUltEnergy() + "%)", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    triggerVibration(65);
                    battleCanvas.triggerHeroUltimate(hero.getEffectiveAttack());
                }
            });
        }

        // Berry Potion Quick-Heal
        btnPotion.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
                if (hero.potions <= 0) {
                    triggerVibration(15);
                    Toast.makeText(MainActivity.this, "Out of Forest Berries! Visit Campfire or Forge.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (hero.currentHp >= hero.maxHp) {
                    triggerVibration(15);
                    Toast.makeText(MainActivity.this, "HP is already full!", Toast.LENGTH_SHORT).show();
                    return;
                }

                triggerVibration(25);
                hero.potions--;
                int heal = (int) (hero.maxHp * 0.45f);
                hero.currentHp = Math.min(hero.maxHp, hero.currentHp + heal);
                dbHelper.saveHeroStats(hero);

                audio.playPotionDrink();
                battleCanvas.addCombatText(battleCanvas.getHeroX(), battleCanvas.getHeroY() - 40f, "+" + heal + " HP", Color.parseColor("#22C55E"), 40f);
                tvCombatLog.setText("Ate a juicy Forest Berry! Restored " + heal + " HP. (" + hero.potions + " left)");
                refreshHUD();
            }
        });

        // Next Battle (Victory advance)
        btnNextBattle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                triggerVibration(25);
                DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
                battleCanvas.spawnNextMonster(hero.level);
                btnNextBattle.setVisibility(View.GONE);
                llBattleDeckContainer.setVisibility(View.VISIBLE);
                llBattleActions.setVisibility(View.VISIBLE);
                llMovementControls.setVisibility(View.VISIBLE);

                SproutBattleCanvasView.Monster m = battleCanvas.getCurrentEnemy();
                if (m != null) {
                    if (m.isBoss) {
                        tvCombatLog.setText("⚠️ BOSS ENCOUNTER: " + m.name + " (" + m.bossTitle + ") emerged!");
                    } else {
                        tvCombatLog.setText("A wild " + m.name + " appeared in the ferns!");
                    }
                }
                refreshHUD();
            }
        });

        // --- 3. Persistent Forest Navigation ---

        // Campfire Rest
        btnCampfire.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                triggerVibration(40);
                dbHelper.restCampfire();
                audio.playPotionDrink();
                audio.playWispChirp();
                refreshHUD();
                try {
                    CampfireWidgetProvider.updateAllWidgets(MainActivity.this);
                } catch (Exception ignored) {}
                Toast.makeText(MainActivity.this, "Rested by the warm campfire. HP & MP fully restored! 🏕️", Toast.LENGTH_LONG).show();
                tvCombatLog.setText("Rested by the crackling campfire. Pippin cuddled in the warm embers!");
            }
        });

        // Forge Screen
        btnForge.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                triggerVibration(25);
                Intent i = new Intent(MainActivity.this, ForgeActivity.class);
                startActivity(i);
            }
        });

        // Adventure Journal Screen
        if (btnJournal != null) {
            btnJournal.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    triggerVibration(25);
                    Intent i = new Intent(MainActivity.this, DetailActivity.class);
                    startActivity(i);
                }
            });
        }

        // Theme Toggle
        btnThemeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                triggerVibration(20);
                themeMode = (themeMode + 1) % 3;
                SharedPreferences p = getSharedPreferences("sprout-knight-rpg_prefs", MODE_PRIVATE);
                p.edit().putInt("pref_theme_mode", themeMode).apply();
                recreate();
            }
        });

        // Sound Toggle
        btnSoundToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                triggerVibration(20);
                audio.toggleMute();
                btnSoundToggle.setText(audio.isMuted() ? "🔕" : "🔔");
                Toast.makeText(MainActivity.this, audio.isMuted() ? "Audio Muted" : "Chimes & Combat Audio Active", Toast.LENGTH_SHORT).show();
            }
        });

        // Developer Link
        tvAdNotice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://apps.kimrosil.com"));
                    startActivity(browserIntent);
                } catch (Exception ignored) {}
            }
        });
    }

    private void updateThemeButtonLabel() {
        if (themeMode == 1) btnThemeToggle.setText("☀️");
        else if (themeMode == 2) btnThemeToggle.setText("🌙");
        else btnThemeToggle.setText("🌓");
    }

    private void refreshHUD() {
        DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();

        tvHeroLevel.setText("Lv. " + hero.level + " Sprout Knight (EXP " + hero.exp + "/" + (hero.level * 80) + ")");
        tvGoldAcorns.setText("🌰 " + hero.goldAcorns);
        tvDewdrops.setText("💧 " + hero.dewdrops);

        tvHeroGear.setText(hero.getWeaponName() + " • " + hero.getArmorName());
        pbHeroHp.setMax(hero.maxHp);
        pbHeroHp.setProgress(hero.currentHp);
        tvHeroHp.setText(hero.currentHp + "/" + hero.maxHp + " HP");

        pbHeroMp.setMax(hero.maxMp);
        pbHeroMp.setProgress(hero.currentMp);
        tvHeroMp.setText(hero.currentMp + "/" + hero.maxMp + " MP");

        btnMagic.setText("✨\n" + getMagicShortLabel(hero.magicTier));
        btnMagic.setContentDescription("MOBA Skill 2: Cast " + hero.getMagicSpellName() + " (" + hero.getSpellCost() + " MP)");
        btnPotion.setText("🧪");
        if (tvPotionCount != null) {
            tvPotionCount.setText("Berry (" + hero.potions + ")");
        }
        btnPotion.setContentDescription("MOBA Consumable: Forest Berry quick heal (" + hero.potions + " left)");

        battleCanvas.setHeroTiers(hero.weaponTier, hero.armorTier);
        battleCanvas.updateHeroHp(hero.currentHp, hero.maxHp);

        SproutBattleCanvasView.Monster m = battleCanvas.getCurrentEnemy();
        if (m != null) {
            if (m.isBoss) {
                tvEnemyName.setText("👑 " + m.name + (m.bossTitle.isEmpty() ? "" : " (" + m.bossTitle + ")"));
            } else {
                tvEnemyName.setText(m.name);
            }
            pbEnemyHp.setMax(m.maxHp);
            pbEnemyHp.setProgress(m.currentHp);
            tvEnemyHp.setText(m.currentHp + "/" + m.maxHp + " HP");
            tvEnemyReward.setText("Loot: 🌰 " + m.goldDrop + " • 💧 " + m.dewDrop);
            onPoiseChanged(m.currentPoise, m.maxPoise);
        }

        onUltEnergyChanged(battleCanvas.getUltEnergy());
    }

    private String getMagicShortLabel(int tier) {
        switch (tier) {
            case 1: return "SHIELD";
            case 2: return "FLARE";
            case 3: return "ROOT";
            case 4: return "SWARM";
            default: return "MAGIC";
        }
    }

    // --- BattleListener Callbacks ---

    @Override
    public void onHeroDamaged(int damage) {
        DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
        hero.currentHp = Math.max(0, hero.currentHp - damage);
        dbHelper.saveHeroStats(hero);
        triggerVibration(40);
        refreshHUD();

        if (hero.currentHp <= 0) {
            Toast.makeText(this, "Sprout Knight fainted! Retreating to cozy campfire...", Toast.LENGTH_LONG).show();
            dbHelper.restCampfire();
            battleCanvas.spawnNextMonster(hero.level);
            refreshHUD();
            btnNextBattle.setVisibility(View.GONE);
            tvCombatLog.setText("Restored by the warm campfire embers. Ready to try again!");
        }
    }

    @Override
    public void onEnemyDamaged(int currentHp, int maxHp) {
        pbEnemyHp.setProgress(Math.max(0, currentHp));
        tvEnemyHp.setText(Math.max(0, currentHp) + "/" + maxHp + " HP");
    }

    @Override
    public void onPoiseChanged(float currentPoise, float maxPoise) {
        if (pbEnemyPoise != null && tvEnemyPoise != null) {
            pbEnemyPoise.setMax((int) Math.max(1f, maxPoise));
            pbEnemyPoise.setProgress((int) Math.max(0, currentPoise));
            if (currentPoise <= 0f) {
                tvEnemyPoise.setText("STAGGERED!");
                tvEnemyPoise.setTextColor(Color.parseColor("#EF4444"));
            } else {
                int pct = (int) ((currentPoise / Math.max(1f, maxPoise)) * 100f);
                tvEnemyPoise.setText(pct + "%");
                tvEnemyPoise.setTextColor(Color.parseColor("#F59E0B"));
            }
        }
    }

    @Override
    public void onComboStreakChanged(int streakCount) {
        if (streakCount >= 3) {
            String streakRank = (streakCount >= 10) ? "⭐ S-RANK " + streakCount + "x STREAK!" : ((streakCount >= 6) ? "⚡ A-RANK " + streakCount + "x STREAK!" : "🔥 " + streakCount + "x STREAK!");
            tvCombatLog.setText(streakRank + " Keep the pressure on!");
        }
    }

    @Override
    public void onMonsterDefeated() {
        triggerVibration(80);
        SproutBattleCanvasView.Monster m = battleCanvas.getCurrentEnemy();
        if (m != null) {
            int maxStreak = battleCanvas.getMaxComboStreak();
            int bonusGold = maxStreak * 5;
            int bonusDew = maxStreak * 2;
            int totalGold = m.goldDrop + bonusGold;
            int totalDew = m.dewDrop + bonusDew;
            dbHelper.awardBattleLoot(m.expDrop, totalGold, totalDew);
            String streakNotice = maxStreak >= 3 ? " (Combo " + maxStreak + "x Bonus: +" + bonusGold + " 🌰, +" + bonusDew + " 💧!)" : "";
            tvCombatLog.setText("Victory! Defeated " + m.name + "! Found 🌰 " + totalGold + " Gold & 💧 " + totalDew + " Dewdrops!" + streakNotice);
            refreshHUD();
            try {
                CampfireWidgetProvider.updateAllWidgets(MainActivity.this);
            } catch (Exception ignored) {}
        }

        btnNextBattle.setVisibility(View.VISIBLE);
    }

    @Override
    public void onCombatLog(String message) {
        tvCombatLog.setText(message);
    }

    @Override
    public void onUltEnergyChanged(float percent) {
        if (btnUlt == null) return;
        if (percent >= 100f) {
            btnUlt.setBackgroundResource(R.drawable.btn_moba_ult_ready);
            btnUlt.setAlpha(1.0f);
            btnUlt.setText("⚡\nULT!");
            btnUlt.setTextColor(Color.parseColor("#FEF08A"));
        } else {
            btnUlt.setBackgroundResource(R.drawable.btn_moba_ult);
            btnUlt.setAlpha(0.70f);
            btnUlt.setText("👑\n" + (int)percent + "%");
            btnUlt.setTextColor(Color.parseColor("#FDE68A"));
        }
    }

    @Override
    public void onLootCollected(int lootType, int amount) {
        DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
        if (lootType == 0) {
            hero.goldAcorns += amount;
            triggerVibration(15);
        } else if (lootType == 1) {
            hero.dewdrops += amount;
            triggerVibration(15);
        } else if (lootType == 2) {
            hero.potions = Math.min(99, hero.potions + amount);
            triggerVibration(30);
        }
        dbHelper.saveHeroStats(hero);
        refreshHUD();
    }

    @Override
    public void onWispHealTriggered(int healAmount) {
        DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();
        hero.currentHp = Math.min(hero.maxHp, hero.currentHp + healAmount);
        dbHelper.saveHeroStats(hero);
        triggerVibration(60);
        refreshHUD();
    }

    @Override
    public void onHeroActionDone() {}

    @Override
    public void onEnemyActionDone() {}

    // --- Full Hardware Keyboard & Gamepad Dispatch ---

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int action = event.getAction();
        int keyCode = event.getKeyCode();

        if (action == KeyEvent.ACTION_DOWN) {
            switch (keyCode) {
                // Movement: Left
                case KeyEvent.KEYCODE_A:
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    battleCanvas.setMoveInput(-1f);
                    return true;

                // Movement: Right
                case KeyEvent.KEYCODE_D:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    battleCanvas.setMoveInput(1f);
                    return true;

                // Jump
                case KeyEvent.KEYCODE_W:
                case KeyEvent.KEYCODE_SPACE:
                case KeyEvent.KEYCODE_DPAD_UP:
                    battleCanvas.triggerJump();
                    return true;

                // Dodge Roll
                case KeyEvent.KEYCODE_S:
                case KeyEvent.KEYCODE_SHIFT_LEFT:
                case KeyEvent.KEYCODE_SHIFT_RIGHT:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    battleCanvas.triggerDodgeRoll();
                    return true;

                // Attack Combo Chain
                case KeyEvent.KEYCODE_J:
                case KeyEvent.KEYCODE_1:
                    btnAttack.performClick();
                    return true;

                // Parry / Guard
                case KeyEvent.KEYCODE_K:
                case KeyEvent.KEYCODE_2:
                    battleCanvas.startGuard();
                    return true;

                // Magic Blast
                case KeyEvent.KEYCODE_L:
                case KeyEvent.KEYCODE_3:
                    btnMagic.performClick();
                    return true;

                // Ultimate Whirlwind
                case KeyEvent.KEYCODE_U:
                case KeyEvent.KEYCODE_5:
                    if (btnUlt != null) btnUlt.performClick();
                    return true;

                // Quick Potion
                case KeyEvent.KEYCODE_P:
                case KeyEvent.KEYCODE_4:
                    btnPotion.performClick();
                    return true;

                // Next Battle / Enter
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_N:
                    if (btnNextBattle.getVisibility() == View.VISIBLE) {
                        btnNextBattle.performClick();
                    } else {
                        btnAttack.performClick();
                    }
                    return true;

                case KeyEvent.KEYCODE_F:
                    btnForge.performClick();
                    return true;

                case KeyEvent.KEYCODE_C:
                    btnCampfire.performClick();
                    return true;

                case KeyEvent.KEYCODE_T:
                    btnThemeToggle.performClick();
                    return true;
            }
        } else if (action == KeyEvent.ACTION_UP) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_A:
                case KeyEvent.KEYCODE_D:
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    battleCanvas.setMoveInput(0f);
                    return true;

                case KeyEvent.KEYCODE_K:
                case KeyEvent.KEYCODE_2:
                    battleCanvas.stopGuard();
                    return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        setupStatusBar();
        if (battleCanvas != null) {
            battleCanvas.resetArenaPositions();
            battleCanvas.postInvalidate();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshHUD();
        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        battleCanvas.setNightMode(isNight);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (audio != null) {
            audio.release();
        }
        if (dbHelper != null) {
            dbHelper.close();
        }
    }
}

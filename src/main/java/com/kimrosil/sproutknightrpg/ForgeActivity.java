package com.kimrosil.sproutknightrpg;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The Blacksmith Forge & Magic Altar Activity.
 * Allows upgrading weapons (ATK, CRIT), armor (DEF, HP), and spells (DMG, MP).
 */
public class ForgeActivity extends Activity {

    private DatabaseHelper dbHelper;
    private ProceduralRpgAudio audio;

    private TextView tvForgeGold;
    private TextView tvForgeDew;

    // Weapon
    private TextView tvWeaponTierStars;
    private TextView tvWeaponName;
    private TextView tvWeaponStats;
    private TextView tvWeaponNextDesc;
    private TextView tvWeaponCost;
    private Button btnUpgradeWeapon;

    // Armor
    private TextView tvArmorTierStars;
    private TextView tvArmorName;
    private TextView tvArmorStats;
    private TextView tvArmorNextDesc;
    private TextView tvArmorCost;
    private Button btnUpgradeArmor;

    // Magic
    private TextView tvMagicTierStars;
    private TextView tvMagicName;
    private TextView tvMagicStats;
    private TextView tvMagicNextDesc;
    private TextView tvMagicCost;
    private Button btnUpgradeMagic;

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
        setContentView(R.layout.activity_forge);

        dbHelper = new DatabaseHelper(this);
        audio = new ProceduralRpgAudio();

        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        initViews();
        refreshForgeUI();
    }

    private void initViews() {
        tvForgeGold = findViewById(R.id.tvForgeGold);
        tvForgeDew = findViewById(R.id.tvForgeDew);

        // Weapon
        tvWeaponTierStars = findViewById(R.id.tvWeaponTierStars);
        tvWeaponName = findViewById(R.id.tvWeaponName);
        tvWeaponStats = findViewById(R.id.tvWeaponStats);
        tvWeaponNextDesc = findViewById(R.id.tvWeaponNextDesc);
        tvWeaponCost = findViewById(R.id.tvWeaponCost);
        btnUpgradeWeapon = findViewById(R.id.btnUpgradeWeapon);

        // Armor
        tvArmorTierStars = findViewById(R.id.tvArmorTierStars);
        tvArmorName = findViewById(R.id.tvArmorName);
        tvArmorStats = findViewById(R.id.tvArmorStats);
        tvArmorNextDesc = findViewById(R.id.tvArmorNextDesc);
        tvArmorCost = findViewById(R.id.tvArmorCost);
        btnUpgradeArmor = findViewById(R.id.btnUpgradeArmor);

        // Magic
        tvMagicTierStars = findViewById(R.id.tvMagicTierStars);
        tvMagicName = findViewById(R.id.tvMagicName);
        tvMagicStats = findViewById(R.id.tvMagicStats);
        tvMagicNextDesc = findViewById(R.id.tvMagicNextDesc);
        tvMagicCost = findViewById(R.id.tvMagicCost);
        btnUpgradeMagic = findViewById(R.id.btnUpgradeMagic);

        // Upgrade Handlers
        btnUpgradeWeapon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (dbHelper.upgradeWeapon()) {
                    audio.playAnvilStrike();
                    Toast.makeText(ForgeActivity.this, "Blade Reforged Successfully! ★", Toast.LENGTH_SHORT).show();
                    refreshForgeUI();
                } else {
                    Toast.makeText(ForgeActivity.this, "Need more Gold Acorns or Dewdrops!", Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnUpgradeArmor.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (dbHelper.upgradeArmor()) {
                    audio.playAnvilStrike();
                    Toast.makeText(ForgeActivity.this, "Armor Woven Successfully! ★", Toast.LENGTH_SHORT).show();
                    refreshForgeUI();
                } else {
                    Toast.makeText(ForgeActivity.this, "Need more Gold Acorns or Dewdrops!", Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnUpgradeMagic.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (dbHelper.upgradeMagic()) {
                    audio.playMagicCast();
                    Toast.makeText(ForgeActivity.this, "Spell Infused with Ancient Dew! ★", Toast.LENGTH_SHORT).show();
                    refreshForgeUI();
                } else {
                    Toast.makeText(ForgeActivity.this, "Need more Gold Acorns or Dewdrops!", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void refreshForgeUI() {
        DatabaseHelper.HeroStats hero = dbHelper.getHeroStats();

        tvForgeGold.setText("🌰 " + hero.goldAcorns);
        tvForgeDew.setText("💧 " + hero.dewdrops);

        // Weapon
        tvWeaponName.setText(hero.getWeaponName());
        tvWeaponTierStars.setText(getStarString(hero.weaponTier));
        tvWeaponStats.setText("ATK: +" + hero.getEffectiveAttack() + " • CRIT: " + hero.getCritRatePercent() + "%");

        if (hero.weaponTier == 1) {
            tvWeaponNextDesc.setText("Next: Bramble Thornblade (+12 ATK, +4% CRIT)");
            tvWeaponCost.setText("Cost: 45 🌰 | 6 💧");
            btnUpgradeWeapon.setEnabled(true);
        } else if (hero.weaponTier == 2) {
            tvWeaponNextDesc.setText("Next: Pinecone Mace (+18 ATK, +5% CRIT)");
            tvWeaponCost.setText("Cost: 110 🌰 | 14 💧");
            btnUpgradeWeapon.setEnabled(true);
        } else if (hero.weaponTier == 3) {
            tvWeaponNextDesc.setText("Next: Dewdrop Rapier (+26 ATK, +6% CRIT)");
            tvWeaponCost.setText("Cost: 240 🌰 | 28 💧");
            btnUpgradeWeapon.setEnabled(true);
        } else if (hero.weaponTier == 4) {
            tvWeaponNextDesc.setText("Next: Sunblossom Claymore (+37 ATK, +10% CRIT)");
            tvWeaponCost.setText("Cost: 500 🌰 | 50 💧");
            btnUpgradeWeapon.setEnabled(true);
        } else {
            tvWeaponNextDesc.setText("★ Masterwork Sunblossom Claymore (Max Tier)");
            tvWeaponCost.setText("MAX LEVEL");
            btnUpgradeWeapon.setEnabled(false);
        }

        // Armor
        tvArmorName.setText(hero.getArmorName());
        tvArmorTierStars.setText(getStarString(hero.armorTier));
        tvArmorStats.setText("DEF: +" + hero.getEffectiveDefense() + " • Max HP: " + hero.getEffectiveMaxHp());

        if (hero.armorTier == 1) {
            tvArmorNextDesc.setText("Next: Walnut Shell Plate (+45 HP, +8 DEF)");
            tvArmorCost.setText("Cost: 40 🌰 | 5 💧");
            btnUpgradeArmor.setEnabled(true);
        } else if (hero.armorTier == 2) {
            tvArmorNextDesc.setText("Next: Silk Moth Cloak (+55 HP, +12 DEF)");
            tvArmorCost.setText("Cost: 95 🌰 | 12 💧");
            btnUpgradeArmor.setEnabled(true);
        } else if (hero.armorTier == 3) {
            tvArmorNextDesc.setText("Next: Ancient Barkguard (+80 HP, +16 DEF)");
            tvArmorCost.setText("Cost: 210 🌰 | 24 💧");
            btnUpgradeArmor.setEnabled(true);
        } else if (hero.armorTier == 4) {
            tvArmorNextDesc.setText("Next: Starlight Blossom Mail (+120 HP, +22 DEF)");
            tvArmorCost.setText("Cost: 460 🌰 | 45 💧");
            btnUpgradeArmor.setEnabled(true);
        } else {
            tvArmorNextDesc.setText("★ Sacred Starlight Blossom Mail (Max Tier)");
            tvArmorCost.setText("MAX LEVEL");
            btnUpgradeArmor.setEnabled(false);
        }

        // Magic
        tvMagicName.setText(hero.getMagicSpellName());
        tvMagicTierStars.setText(getStarString(hero.magicTier));

        if (hero.magicTier == 1) {
            tvMagicStats.setText("Spell: Heal 35 HP + 25 Shield • Cost: 15 MP");
            tvMagicNextDesc.setText("Next: Solar Flare (48 Radiant DMG, +15 Max MP)");
            tvMagicCost.setText("Cost: 55 🌰 | 10 💧");
            btnUpgradeMagic.setEnabled(true);
        } else if (hero.magicTier == 2) {
            tvMagicStats.setText("Spell: 48 Radiant AoE DMG • Cost: 20 MP");
            tvMagicNextDesc.setText("Next: Bramble Entangle (75 Thorn DMG, +15 Max MP)");
            tvMagicCost.setText("Cost: 130 🌰 | 22 💧");
            btnUpgradeMagic.setEnabled(true);
        } else if (hero.magicTier == 3) {
            tvMagicStats.setText("Spell: 75 Thorn Root DMG • Cost: 25 MP");
            tvMagicNextDesc.setText("Next: Firefly Swarm (120 Starlight DMG, +15 Max MP)");
            tvMagicCost.setText("Cost: 310 🌰 | 40 💧");
            btnUpgradeMagic.setEnabled(true);
        } else {
            tvMagicStats.setText("Spell: 120 Starlight Swarm DMG • Cost: 30 MP");
            tvMagicNextDesc.setText("★ Celestial Firefly Swarm (Max Tier)");
            tvMagicCost.setText("MAX LEVEL");
            btnUpgradeMagic.setEnabled(false);
        }
    }

    private String getStarString(int tier) {
        StringBuilder sb = new StringBuilder("Tier ");
        switch (tier) {
            case 1: sb.append("I ★"); break;
            case 2: sb.append("II ★★"); break;
            case 3: sb.append("III ★★★"); break;
            case 4: sb.append("IV ★★★★"); break;
            case 5: sb.append("V ★★★★★"); break;
            default: sb.append(tier).append(" ★"); break;
        }
        return sb.toString();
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

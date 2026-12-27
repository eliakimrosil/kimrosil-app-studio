package com.kimrosil.sproutknightrpg;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * SQLite Local Persistence for SproutKnight RPG.
 * Manages Hero Stats, Equipment Tiers, Upgrade Trees, and Bestiary records.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "sprout_knight_rpg.db";
    private static final int DATABASE_VERSION = 2;

    public static final String TABLE_HERO = "hero_stats";
    public static final String TABLE_COMBAT_LOGS = "combat_logs";

    public static class CombatLogEntry {
        public int id;
        public String title;
        public String details;
        public String timestamp;

        public CombatLogEntry(int id, String title, String details, String timestamp) {
            this.id = id;
            this.title = title;
            this.details = details;
            this.timestamp = timestamp;
        }
    }

    public static class HeroStats {
        public int level;
        public int exp;
        public int goldAcorns;
        public int dewdrops;
        public int currentHp;
        public int maxHp;
        public int currentMp;
        public int maxMp;
        public int potions;
        public int weaponTier; // 1 to 5
        public int armorTier;  // 1 to 5
        public int magicTier;  // 1 to 4
        public int battlesWon;

        public int getEffectiveAttack() {
            int base = 10 + (level * 3);
            switch (weaponTier) {
                case 1: return base + 12; // Acorn Dagger
                case 2: return base + 24; // Bramble Thornblade
                case 3: return base + 42; // Pinecone Mace
                case 4: return base + 68; // Dewdrop Rapier
                case 5: return base + 105; // Sunblossom Claymore
                default: return base + 12;
            }
        }

        public int getCritRatePercent() {
            switch (weaponTier) {
                case 1: return 5;
                case 2: return 9;
                case 3: return 14;
                case 4: return 20;
                case 5: return 30;
                default: return 5;
            }
        }

        public int getEffectiveDefense() {
            int base = 3 + level;
            switch (armorTier) {
                case 1: return base + 4;  // Cloverleaf Tunic
                case 2: return base + 12; // Walnut Shell Plate
                case 3: return base + 24; // Silk Moth Cloak
                case 4: return base + 40; // Ancient Barkguard
                case 5: return base + 62; // Starlight Blossom Mail
                default: return base + 4;
            }
        }

        public int getEffectiveMaxHp() {
            int base = 80 + (level * 15);
            switch (armorTier) {
                case 1: return base;
                case 2: return base + 45;
                case 3: return base + 100;
                case 4: return base + 180;
                case 5: return base + 300;
                default: return base;
            }
        }

        public String getWeaponName() {
            switch (weaponTier) {
                case 1: return "Acorn Dagger";
                case 2: return "Bramble Thornblade";
                case 3: return "Pinecone Mace";
                case 4: return "Dewdrop Rapier";
                case 5: return "Sunblossom Claymore";
                default: return "Acorn Dagger";
            }
        }

        public String getArmorName() {
            switch (armorTier) {
                case 1: return "Cloverleaf Tunic";
                case 2: return "Walnut Shell Plate";
                case 3: return "Silk Moth Cloak";
                case 4: return "Ancient Barkguard";
                case 5: return "Starlight Blossom Mail";
                default: return "Cloverleaf Tunic";
            }
        }

        public String getMagicSpellName() {
            switch (magicTier) {
                case 1: return "Dew Shield";
                case 2: return "Solar Flare";
                case 3: return "Bramble Root";
                case 4: return "Star Swarm";
                default: return "Dew Shield";
            }
        }

        public int getSpellCost() {
            switch (magicTier) {
                case 1: return 15;
                case 2: return 25;
                case 3: return 35;
                case 4: return 50;
                default: return 15;
            }
        }
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_HERO + " (" +
                "id INTEGER PRIMARY KEY," +
                "level INTEGER DEFAULT 1," +
                "exp INTEGER DEFAULT 0," +
                "gold_acorns INTEGER DEFAULT 60," +
                "dewdrops INTEGER DEFAULT 15," +
                "current_hp INTEGER DEFAULT 100," +
                "max_hp INTEGER DEFAULT 100," +
                "current_mp INTEGER DEFAULT 45," +
                "max_mp INTEGER DEFAULT 45," +
                "potions INTEGER DEFAULT 3," +
                "weapon_tier INTEGER DEFAULT 1," +
                "armor_tier INTEGER DEFAULT 1," +
                "magic_tier INTEGER DEFAULT 1," +
                "battles_won INTEGER DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_COMBAT_LOGS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "details TEXT NOT NULL," +
                "timestamp TEXT NOT NULL)");

        ContentValues cv = new ContentValues();
        cv.put("id", 1);
        cv.put("level", 1);
        cv.put("exp", 0);
        cv.put("gold_acorns", 60);
        cv.put("dewdrops", 15);
        cv.put("current_hp", 100);
        cv.put("max_hp", 100);
        cv.put("current_mp", 45);
        cv.put("max_mp", 45);
        cv.put("potions", 3);
        cv.put("weapon_tier", 1);
        cv.put("armor_tier", 1);
        cv.put("magic_tier", 1);
        cv.put("battles_won", 0);
        db.insert(TABLE_HERO, null, cv);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_COMBAT_LOGS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "details TEXT NOT NULL," +
                "timestamp TEXT NOT NULL)");
    }

    public HeroStats getHeroStats() {
        HeroStats stats = new HeroStats();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM " + TABLE_HERO + " WHERE id = 1", null);
        if (c != null && c.moveToFirst()) {
            stats.level = c.getInt(c.getColumnIndexOrThrow("level"));
            stats.exp = c.getInt(c.getColumnIndexOrThrow("exp"));
            stats.goldAcorns = c.getInt(c.getColumnIndexOrThrow("gold_acorns"));
            stats.dewdrops = c.getInt(c.getColumnIndexOrThrow("dewdrops"));
            stats.currentHp = c.getInt(c.getColumnIndexOrThrow("current_hp"));
            stats.maxHp = c.getInt(c.getColumnIndexOrThrow("max_hp"));
            stats.currentMp = c.getInt(c.getColumnIndexOrThrow("current_mp"));
            stats.maxMp = c.getInt(c.getColumnIndexOrThrow("max_mp"));
            stats.potions = c.getInt(c.getColumnIndexOrThrow("potions"));
            stats.weaponTier = c.getInt(c.getColumnIndexOrThrow("weapon_tier"));
            stats.armorTier = c.getInt(c.getColumnIndexOrThrow("armor_tier"));
            stats.magicTier = c.getInt(c.getColumnIndexOrThrow("magic_tier"));
            stats.battlesWon = c.getInt(c.getColumnIndexOrThrow("battles_won"));
            c.close();
        }

        int effMax = stats.getEffectiveMaxHp();
        if (stats.maxHp != effMax) {
            stats.maxHp = effMax;
            stats.currentHp = Math.min(stats.currentHp, effMax);
            saveHeroStats(stats);
        }

        return stats;
    }

    public void saveHeroStats(HeroStats stats) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("level", stats.level);
        cv.put("exp", stats.exp);
        cv.put("gold_acorns", stats.goldAcorns);
        cv.put("dewdrops", stats.dewdrops);
        cv.put("current_hp", stats.currentHp);
        cv.put("max_hp", stats.maxHp);
        cv.put("current_mp", stats.currentMp);
        cv.put("max_mp", stats.maxMp);
        cv.put("potions", stats.potions);
        cv.put("weapon_tier", stats.weaponTier);
        cv.put("armor_tier", stats.armorTier);
        cv.put("magic_tier", stats.magicTier);
        cv.put("battles_won", stats.battlesWon);
        db.update(TABLE_HERO, cv, "id = 1", null);
    }

    public void logCombatEvent(String title, String details) {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put("title", title);
            cv.put("details", details);
            String time = new SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(new Date());
            cv.put("timestamp", time);
            db.insert(TABLE_COMBAT_LOGS, null, cv);
        } catch (Exception ignored) {}
    }

    public List<CombatLogEntry> getAllCombatLogs() {
        List<CombatLogEntry> list = new ArrayList<>();
        try {
            SQLiteDatabase db = this.getReadableDatabase();
            Cursor c = db.rawQuery("SELECT id, title, details, timestamp FROM " + TABLE_COMBAT_LOGS + " ORDER BY id DESC LIMIT 50", null);
            if (c != null) {
                while (c.moveToNext()) {
                    list.add(new CombatLogEntry(
                            c.getInt(0),
                            c.getString(1),
                            c.getString(2),
                            c.getString(3)
                    ));
                }
                c.close();
            }
        } catch (Exception ignored) {}
        return list;
    }

    public void clearCombatLogs() {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            db.delete(TABLE_COMBAT_LOGS, null, null);
        } catch (Exception ignored) {}
    }

    public boolean upgradeWeapon() {
        HeroStats stats = getHeroStats();
        if (stats.weaponTier >= 5) return false;

        int costGold = 0;
        int costDew = 0;
        switch (stats.weaponTier) {
            case 1: costGold = 45; costDew = 6; break;
            case 2: costGold = 110; costDew = 14; break;
            case 3: costGold = 240; costDew = 28; break;
            case 4: costGold = 500; costDew = 50; break;
        }

        if (stats.goldAcorns >= costGold && stats.dewdrops >= costDew) {
            stats.goldAcorns -= costGold;
            stats.dewdrops -= costDew;
            stats.weaponTier++;
            saveHeroStats(stats);
            logCombatEvent("Blade Reforged", "Upgraded weapon to " + stats.getWeaponName());
            return true;
        }
        return false;
    }

    public boolean upgradeArmor() {
        HeroStats stats = getHeroStats();
        if (stats.armorTier >= 5) return false;

        int costGold = 0;
        int costDew = 0;
        switch (stats.armorTier) {
            case 1: costGold = 40; costDew = 5; break;
            case 2: costGold = 95; costDew = 12; break;
            case 3: costGold = 210; costDew = 24; break;
            case 4: costGold = 460; costDew = 45; break;
        }

        if (stats.goldAcorns >= costGold && stats.dewdrops >= costDew) {
            stats.goldAcorns -= costGold;
            stats.dewdrops -= costDew;
            stats.armorTier++;
            stats.maxHp = stats.getEffectiveMaxHp();
            stats.currentHp = stats.maxHp;
            saveHeroStats(stats);
            logCombatEvent("Armor Re-woven", "Upgraded defense gear to " + stats.getArmorName());
            return true;
        }
        return false;
    }

    public boolean upgradeMagic() {
        HeroStats stats = getHeroStats();
        if (stats.magicTier >= 4) return false;

        int costGold = 0;
        int costDew = 0;
        switch (stats.magicTier) {
            case 1: costGold = 55; costDew = 10; break;
            case 2: costGold = 130; costDew = 22; break;
            case 3: costGold = 310; costDew = 40; break;
        }

        if (stats.goldAcorns >= costGold && stats.dewdrops >= costDew) {
            stats.goldAcorns -= costGold;
            stats.dewdrops -= costDew;
            stats.magicTier++;
            stats.maxMp += 15;
            stats.currentMp = stats.maxMp;
            saveHeroStats(stats);
            logCombatEvent("Altar Infused", "Unlocked new spell tier: " + stats.getMagicSpellName());
            return true;
        }
        return false;
    }

    public void awardBattleLoot(int expGained, int goldGained, int dewGained) {
        HeroStats stats = getHeroStats();
        stats.goldAcorns += goldGained;
        stats.dewdrops += dewGained;
        stats.exp += expGained;
        stats.battlesWon++;

        int expNeeded = stats.level * 80;
        if (stats.exp >= expNeeded) {
            stats.level++;
            stats.exp -= expNeeded;
            stats.maxHp = stats.getEffectiveMaxHp();
            stats.currentHp = stats.maxHp;
            stats.maxMp += 10;
            stats.currentMp = stats.maxMp;
            stats.potions += 1;
            logCombatEvent("Level Up! Lv." + stats.level, "Reached Lv. " + stats.level + "! Max HP & MP increased.");
        }
        saveHeroStats(stats);
    }

    public void restCampfire() {
        HeroStats stats = getHeroStats();
        stats.currentHp = stats.getEffectiveMaxHp();
        stats.currentMp = stats.maxMp;
        saveHeroStats(stats);
        logCombatEvent("Campfire Rest", "Restored all HP and MP at the soothing campfire sanctuary.");
    }
}

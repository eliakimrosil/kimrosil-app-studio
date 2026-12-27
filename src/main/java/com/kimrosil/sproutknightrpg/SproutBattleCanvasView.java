package com.kimrosil.sproutknightrpg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * 60FPS Hardware-Accelerated 2D Action Fighting Arena for SproutKnight RPG.
 * Features real-time hero kinematics, horizontal movement, vertical jump,
 * i-frame dodge rolling, 3-hit combo attack chain, precision parry window,
 * real-time telegraphing enemy AI, projectiles, and spatial hitboxes.
 */
public class SproutBattleCanvasView extends View {

    public interface BattleListener {
        void onHeroActionDone();
        void onEnemyActionDone();
        void onMonsterDefeated();
        void onHeroDamaged(int damage);
        void onEnemyDamaged(int currentHp, int maxHp);
        void onCombatLog(String message);
        void onUltEnergyChanged(float energyPercent);
        void onPoiseChanged(float currentPoise, float maxPoise);
        void onComboStreakChanged(int streakCount);
        void onLootCollected(int lootType, int amount);
        void onWispHealTriggered(int healAmount);
    }

    public enum ActionState {
        IDLE,
        PATROL_CHASE,
        ATTACKING,
        BLOCKING,
        ROLLING,
        CASTING,
        ULTIMATE,
        DIVE_SLAM,
        HURT,
        TELEGRAPH,
        LUNGE,
        BOSS_SLAM,
        STUCK,
        FEINT,
        RECOVERY,
        STUNNED,
        VICTORY,
        DEFEATED
    }

    public static class Monster {
        public String name;
        public int maxHp;
        public int currentHp;
        public int attack;
        public int goldDrop;
        public int dewDrop;
        public int expDrop;
        public int typeId; // 0=Slime, 1=Shroom, 2=Bandit, 3=Treant, 4=Golem, 5=SporeSovereign, 6=ShadowOwl
        public boolean isBoss = false;
        public String bossTitle = "";
        public boolean isEnraged = false;
        public int attackPattern = 0; // 0=Lunge, 1=Ground Slam, 2=Thorn Volley

        // Phase 5 Poise System & Tactical AI
        public float maxPoise;
        public float currentPoise;
        public boolean isPoiseBroken = false;
        public float poiseRecoveryTimer = 0f;
        public boolean isArmoredFront = false;
        public boolean isUnblockableNext = false;
        public float slimeLeapTimer = 0f;
        public float slimeStartX = 0f;
        public float slimeTargetX = 0f;

        public Monster(String name, int hp, int atk, int gold, int dew, int exp, int type) {
            this.name = name;
            this.maxHp = hp;
            this.currentHp = hp;
            this.attack = atk;
            this.goldDrop = gold;
            this.dewDrop = dew;
            this.expDrop = exp;
            this.typeId = type;

            this.maxPoise = 70f + (type * 25f);
            this.currentPoise = this.maxPoise;
            this.isArmoredFront = (type == 3);
        }
    }

    private BattleListener battleListener;
    private ProceduralRpgAudio audio;
    private boolean isNightMode = false;
    private final Random random = new Random();

    // Arena dimensions & ground
    private float groundY = 0f;
    private boolean initializedPositions = false;

    // Hero Kinematics & Fighting States
    private float heroX = 0f;
    private float heroY = 0f;
    private float heroVy = 0f;
    private float moveInput = 0f;
    private boolean facingRight = true;
    private ActionState heroState = ActionState.IDLE;
    private int heroWeaponTier = 1;
    private int heroArmorTier = 1;

    // Hero Combat Abilities
    private boolean isRolling = false;
    private float rollTimer = 0f;
    private float rollIframeTimer = 0f;
    private boolean isGuarding = false;
    private float parryWindowTimer = 0f;
    private int comboStep = 0; // 0=None, 1=Leaf Slash, 2=Acorn Jab, 3=Thorn Finisher
    private float comboTimer = 0f;
    private float heroAttackAnimTimer = 0f;

    // Enemy AI & States
    private Monster currentEnemy;
    private float enemyX = 0f;
    private float enemyY = 0f;
    private ActionState enemyState = ActionState.IDLE;
    private float enemyAiTimer = 0f;
    private float enemyStunTimer = 0f;
    private boolean enemyFacingRight = false;
    private float enemyHurtTimer = 0f;

    // Screen shake & visual juice
    private float screenShakeTimer = 0f;
    private float screenShakeIntensity = 0f;

    // Encounter progression & Boss tracking
    private int encounterCount = 0;

    // MOBA Ultimate Energy & Hit-Stop Impact
    private float ultEnergy = 0f; // 0 to 100%
    private float ultAnimTimer = 0f;
    private float hitStopTimer = 0f;

    // Phase 5: High-Skill Mechanics (Witch-Time Slow-Mo, Hit Streaks & Tactical Hazards)
    private float slowMoTimer = 0f;
    private float slowMoFactor = 1.0f;
    private boolean guaranteedCritNext = false;
    private float guaranteedCritTimer = 0f;
    private int comboStreak = 0;
    private float comboStreakTimer = 0f;
    private int maxComboStreakInBattle = 0;
    private int heroBaseAtkCached = 35;

    // Collections
    private final List<FloatingCombatText> combatTexts = new ArrayList<>();
    private final List<CombatParticle> particles = new ArrayList<>();
    private final List<MagicProjectile> projectiles = new ArrayList<>();
    private final List<ShockwaveRing> shockwaves = new ArrayList<>();
    private final List<GroundShockwaveHazard> shockwaveHazards = new ArrayList<>();
    private final List<ThornDartHazard> thornHazards = new ArrayList<>();
    private final List<UltSolarBlade> ultBlades = new ArrayList<>();
    private final List<HeroGhostEcho> ghostEchoes = new ArrayList<>();
    private final List<ToxicSporeHazard> sporeHazards = new ArrayList<>();
    private final List<AcornShurikenHazard> shurikenHazards = new ArrayList<>();
    private final List<BriarSpikeHazard> briarHazards = new ArrayList<>();

    // Phase 6: Pippin the Forest Wisp Companion & Bouncing Ground Loot
    private float wispX = 0f;
    private float wispY = 0f;
    private float wispHoverTimer = 0f;
    private float wispBlinkTimer = 0f;
    private float wispHealCooldown = 0f; // 24.0s recharge
    private float wispZapCooldown = 4.0f; // 13.5s recharge
    private float wispHealAnimTimer = 0f;
    private float wispZapAnimTimer = 0f;
    private float wispZapTargetX = 0f;
    private float wispZapTargetY = 0f;
    private int heroCurrentHp = 100;
    private int heroMaxHp = 100;

    private final List<DroppedLoot> droppedLoots = new ArrayList<>();
    private final List<WispSparkleParticle> wispSparkles = new ArrayList<>();

    // Lifecycle and safe update deferral
    private boolean isUpdating = false;
    private boolean pendingMonsterSpawn = false;
    private int pendingHeroLevel = 1;

    // Paints
    private Paint paint;
    private Paint textPaint;

    // Timing
    private long lastTime = 0;
    private float idleTime = 0;

    // Direct touch gesture tracking
    private float touchStartX = 0f;
    private float touchStartY = 0f;
    private long touchStartTime = 0;

    public SproutBattleCanvasView(Context context) {
        super(context);
        init();
    }

    public SproutBattleCanvasView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SproutBattleCanvasView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(38f);
        textPaint.setFakeBoldText(true);

        spawnNextMonster(1);
    }

    public void setAudio(ProceduralRpgAudio a) {
        this.audio = a;
    }

    public void setBattleListener(BattleListener listener) {
        this.battleListener = listener;
    }

    public void setNightMode(boolean night) {
        this.isNightMode = night;
        invalidate();
    }

    public void setHeroTiers(int weaponTier, int armorTier) {
        this.heroWeaponTier = weaponTier;
        this.heroArmorTier = armorTier;
        invalidate();
    }

    public Monster getCurrentEnemy() {
        return currentEnemy;
    }

    public void spawnNextMonster(int heroLevel) {
        if (isUpdating) {
            pendingMonsterSpawn = true;
            pendingHeroLevel = heroLevel;
            return;
        }
        encounterCount++;
        shockwaveHazards.clear();
        thornHazards.clear();
        ultBlades.clear();
        sporeHazards.clear();
        shurikenHazards.clear();
        briarHazards.clear();
        ghostEchoes.clear();
        comboStreak = 0;
        maxComboStreakInBattle = 0;

        // Auto-collect any remaining dropped loot before clearing
        for (DroppedLoot loot : droppedLoots) {
            if (!loot.collected && battleListener != null) {
                battleListener.onLootCollected(loot.type, loot.value);
            }
        }
        droppedLoots.clear();

        boolean isBossEncounter = (encounterCount % 5 == 0);
        int scale = heroLevel;

        if (isBossEncounter) {
            int bossIndex = ((encounterCount / 5) - 1) % 3;
            if (bossIndex == 0) {
                // Boss 1: Bramble King Golem (Oak & Stone Titan)
                currentEnemy = new Monster("Bramble King Golem", 560 + (scale * 85), 44 + (scale * 8), 340 + scale * 55, 75 + scale * 14, 380 + scale * 55, 4);
                currentEnemy.isBoss = true;
                currentEnemy.bossTitle = "Titan of Oak & Stone";
                currentEnemy.maxPoise = 260 + scale * 30;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
            } else if (bossIndex == 1) {
                // Boss 2: Spore Sovereign Monarch (Toxic Mushroom Overlord)
                currentEnemy = new Monster("Spore Sovereign Monarch", 720 + (scale * 95), 52 + (scale * 9), 450 + scale * 70, 110 + scale * 18, 520 + scale * 65, 5);
                currentEnemy.isBoss = true;
                currentEnemy.bossTitle = "Toxic Forest Monarch";
                currentEnemy.maxPoise = 300 + scale * 35;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
            } else {
                // Boss 3: Shadow Thorn Owl (Apex Night Hunter)
                currentEnemy = new Monster("Shadow Thorn Owl", 900 + (scale * 110), 60 + (scale * 10), 600 + scale * 90, 150 + scale * 25, 680 + scale * 80, 6);
                currentEnemy.isBoss = true;
                currentEnemy.bossTitle = "Apex Nocturnal Hunter";
                currentEnemy.maxPoise = 340 + scale * 40;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
            }
        } else {
            int r = random.nextInt(4);
            if (r == 0) {
                currentEnemy = new Monster("Mossy Slime", 75 + (scale * 22), 14 + (scale * 3), 22 + scale * 5, 5 + scale, 30 + scale * 8, 0);
                currentEnemy.maxPoise = 65 + scale * 8;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
            } else if (r == 1) {
                currentEnemy = new Monster("Grumble Shroom", 120 + (scale * 30), 20 + (scale * 4), 40 + scale * 8, 8 + scale * 2, 55 + scale * 12, 1);
                currentEnemy.maxPoise = 90 + scale * 12;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
            } else if (r == 2) {
                currentEnemy = new Monster("Acorn Bandit", 180 + (scale * 38), 28 + (scale * 5), 68 + scale * 14, 15 + scale * 3, 90 + scale * 16, 2);
                currentEnemy.maxPoise = 115 + scale * 15;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
            } else {
                currentEnemy = new Monster("Elder Bramble Treant", 310 + (scale * 55), 40 + (scale * 7), 140 + scale * 28, 30 + scale * 6, 180 + scale * 28, 3);
                currentEnemy.maxPoise = 180 + scale * 25;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
                currentEnemy.isArmoredFront = true;
            }
        }

        enemyState = ActionState.IDLE;
        enemyAiTimer = 1.0f;
        enemyStunTimer = 0f;
        resetArenaPositions();
        if (battleListener != null && currentEnemy != null) {
            battleListener.onPoiseChanged(currentEnemy.currentPoise, currentEnemy.maxPoise);
            battleListener.onComboStreakChanged(0);
        }
        invalidate();
    }

    public void addUltEnergy(float amount) {
        ultEnergy = Math.max(0f, Math.min(100f, ultEnergy + amount));
        if (battleListener != null) {
            battleListener.onUltEnergyChanged(ultEnergy);
        }
    }

    public float getUltEnergy() {
        return ultEnergy;
    }

    public boolean isUltReady() {
        return ultEnergy >= 100f;
    }

    public void triggerHeroUltimate(int heroBaseAtk) {
        if (ultEnergy < 100f) return;
        ultEnergy = 0f;
        if (battleListener != null) {
            battleListener.onUltEnergyChanged(0f);
        }

        heroState = ActionState.ULTIMATE;
        ultAnimTimer = 1.1f;
        hitStopTimer = 0.12f; // 120ms freeze frame
        screenShakeTimer = 0.55f;
        screenShakeIntensity = 24f;

        if (audio != null) {
            audio.playUltimateCast();
        }

        // Spawn orbiting solar blades
        ultBlades.clear();
        for (int i = 0; i < 8; i++) {
            float angle = (float) (i * Math.PI / 4.0);
            ultBlades.add(new UltSolarBlade(angle, 70f + (i % 2) * 25f, (i % 2 == 0 ? 12f : -10f), (i % 2 == 0 ? Color.parseColor("#FEF08A") : Color.parseColor("#F59E0B"))));
        }

        shockwaves.add(new ShockwaveRing(heroX, heroY, Color.parseColor("#FEF08A")));
        spawnSparks(heroX, heroY, 36, Color.parseColor("#FBBF24"));
        spawnLeafDust(heroX, heroY, 20);

        if (currentEnemy != null && currentEnemy.currentHp > 0) {
            int ultDmg = (int) (heroBaseAtk * 3.5f) + 110;
            applyDamageToEnemy(ultDmg, true, 3);
            addCombatText(heroX, heroY - 55f, "VERDANT SUNBURST CYCLONE! ⚡", Color.parseColor("#FEF08A"), 44f);
        }
    }

    public void resetArenaPositions() {
        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) {
            groundY = (h > w) ? h * 0.58f : h * 0.54f;
            heroX = w * 0.25f;
            heroY = groundY;
            heroVy = 0f;
            facingRight = true;
            isRolling = false;
            rollIframeTimer = 0f;

            enemyX = w * 0.75f;
            enemyY = groundY;
            enemyFacingRight = false;
            heroState = ActionState.IDLE;
            wispX = heroX - 45f;
            wispY = heroY - 45f;
        }
    }

    public void updateHeroHp(int currentHp, int maxHp) {
        this.heroCurrentHp = currentHp;
        this.heroMaxHp = maxHp;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0 && (!initializedPositions || oldw != w || oldh != h)) {
            groundY = (h > w) ? h * 0.58f : h * 0.54f;
            heroX = w * 0.25f;
            heroY = groundY;
            enemyX = w * 0.75f;
            enemyY = groundY;
            wispX = heroX - 45f;
            wispY = heroY - 45f;
            initializedPositions = true;
        }
    }

    public float getHeroX() { return heroX; }
    public float getHeroY() { return heroY; }
    public float getEnemyX() { return enemyX; }
    public float getEnemyY() { return enemyY; }

    public float getSpriteScale() {
        float density = getResources().getDisplayMetrics().density;
        return Math.max(1.0f, Math.min(2.2f, density * 0.72f));
    }

    // --- Hero Movement & Fighting Inputs ---

    public void setMoveInput(float dir) {
        this.moveInput = Math.max(-1f, Math.min(1f, dir));
        if (dir > 0) facingRight = true;
        else if (dir < 0) facingRight = false;
    }

    public void triggerJump() {
        if (heroY >= groundY - 4f && !isRolling) {
            heroVy = -480f;
            if (audio != null) {
                audio.playDodgeWhoosh();
            }
            spawnLeafDust(heroX, heroY, 6);
        }
    }

    public void triggerDodgeRoll() {
        if (!isRolling) {
            isRolling = true;
            rollTimer = 0.35f;
            rollIframeTimer = 0.35f;
            heroState = ActionState.ROLLING;

            // Check for Perfect Dodge timing (enemy attacking or hazards nearby)
            boolean nearHazard = false;
            float scale = getSpriteScale();
            if (currentEnemy != null && (enemyState == ActionState.LUNGE || enemyState == ActionState.BOSS_SLAM || enemyState == ActionState.TELEGRAPH)) {
                if (Math.abs(heroX - enemyX) < 180f * scale) {
                    nearHazard = true;
                }
            }
            for (ThornDartHazard t : thornHazards) {
                if (Math.abs(t.x - heroX) < 110f) nearHazard = true;
            }
            for (AcornShurikenHazard s : shurikenHazards) {
                if (Math.abs(s.x - heroX) < 110f) nearHazard = true;
            }
            for (GroundShockwaveHazard g : shockwaveHazards) {
                if (Math.abs(g.x - heroX) < 110f) nearHazard = true;
            }

            if (nearHazard) {
                // WITCH TIME / PERFECT DODGE!
                slowMoTimer = 0.65f;
                slowMoFactor = 0.35f;
                guaranteedCritNext = true;
                guaranteedCritTimer = 2.2f;
                addUltEnergy(25f);
                if (audio != null) {
                    audio.playPerfectDodge();
                }
                addCombatText(heroX, heroY - 45f, "⚡ PERFECT DODGE!", Color.parseColor("#00E5FF"), 44f);
                shockwaves.add(new ShockwaveRing(heroX, heroY, Color.parseColor("#00E5FF")));
                spawnSparks(heroX, heroY, 20, Color.parseColor("#38BDF8"));
                ghostEchoes.add(new HeroGhostEcho(heroX, heroY, facingRight, Color.parseColor("#00E5FF")));
            } else {
                if (audio != null) {
                    audio.playDodgeWhoosh();
                }
                addCombatText(heroX, heroY - 40f, "ROLL! 💨", Color.parseColor("#34D399"), 34f);
            }
            spawnLeafDust(heroX, heroY, 10);
        }
    }

    public void startGuard() {
        isGuarding = true;
        parryWindowTimer = 0.22f; // 220ms Perfect Parry Window
        heroState = ActionState.BLOCKING;
        if (audio != null) {
            audio.playShieldBlock();
        }
        addCombatText(heroX, heroY - 35f, "PARRY STANCE", Color.parseColor("#38BDF8"), 32f);
        spawnSparks(heroX, heroY, 8, Color.parseColor("#38BDF8"));
    }

    public void stopGuard() {
        isGuarding = false;
        parryWindowTimer = 0f;
        if (heroState == ActionState.BLOCKING) {
            heroState = ActionState.IDLE;
        }
    }

    public void triggerHeroGuard() {
        startGuard();
        postDelayed(new Runnable() {
            @Override
            public void run() {
                stopGuard();
                if (battleListener != null) {
                    battleListener.onHeroActionDone();
                }
            }
        }, 300);
    }

    /**
     * Executes real-time 3-hit combo chain:
     * Hit 1: Leaf Slash (1.0x) -> Hit 2: Acorn Jab (1.25x) -> Hit 3: Thorn Finisher (1.8x + screen shake).
     */
    public void triggerHeroAttackCombo(final int baseDamage, final int weaponTier, final boolean isCrit) {
        if (isRolling) return;
        heroBaseAtkCached = baseDamage;

        // Aerial Dive Slam if hero is airborne
        if (heroY < groundY - 20f) {
            heroState = ActionState.DIVE_SLAM;
            heroVy = 950f; // Rapid downward plunge!
            isRolling = false;
            heroAttackAnimTimer = 0.35f;
            if (audio != null) {
                audio.playSlash();
            }
            addCombatText(heroX, heroY - 35f, "⚔️ DIVE SLAM!", Color.parseColor("#38BDF8"), 40f);
            spawnSparks(heroX, heroY, 14, Color.parseColor("#00E5FF"));
            return;
        }

        // Guaranteed critical hit check (from Perfect Dodge / Witch Time)
        boolean effectiveCrit = isCrit;
        if (guaranteedCritNext) {
            effectiveCrit = true;
            guaranteedCritNext = false;
            guaranteedCritTimer = 0f;
        }

        // Advance combo chain
        if (comboTimer > 0f) {
            comboStep = (comboStep % 3) + 1;
        } else {
            comboStep = 1;
        }
        comboTimer = 0.90f; // Window to connect next strike in chain
        heroAttackAnimTimer = 0.20f;
        heroState = ActionState.ATTACKING;

        // Step forward slightly with momentum
        float lungeStep = (facingRight ? 1f : -1f) * (comboStep == 3 ? 35f : 18f);
        heroX = Math.max(getWidth() * 0.08f, Math.min(getWidth() * 0.92f, heroX + lungeStep));

        float mult = (comboStep == 1) ? 1.0f : (comboStep == 2 ? 1.25f : 1.80f);
        final int dmg = Math.max(1, (int) (baseDamage * mult));

        if (comboStep == 3) {
            if (audio != null) audio.playHeavyHit();
            screenShakeTimer = 0.24f;
            screenShakeIntensity = 16f;
        } else {
            if (audio != null) audio.playSlash();
        }

        // Check spatial proximity and reach
        float scale = getSpriteScale();
        float reach = 115f * scale;
        float dist = Math.abs(heroX - enemyX);
        boolean isFacingEnemy = (heroX <= enemyX && facingRight) || (heroX >= enemyX && !facingRight);

        if (dist <= reach && isFacingEnemy && currentEnemy != null && currentEnemy.currentHp > 0) {
            applyDamageToEnemy(dmg, effectiveCrit, comboStep);
        } else {
            // Whiffed strike
            addCombatText(heroX + (facingRight ? 40f : -40f), heroY - 30f, "SWISH", Color.parseColor("#94A3B8"), 26f);
            spawnLeafDust(heroX + (facingRight ? 30f : -30f), heroY, 4);
        }
    }

    public void triggerHeroAttack(final int damage, final boolean isCrit) {
        triggerHeroAttackCombo(damage, heroWeaponTier, isCrit);
    }

    public void drainEnemyPoise(float amount) {
        if (currentEnemy == null || currentEnemy.currentHp <= 0 || currentEnemy.isPoiseBroken) return;
        currentEnemy.currentPoise = Math.max(0f, currentEnemy.currentPoise - amount);
        currentEnemy.poiseRecoveryTimer = 3.0f;

        if (battleListener != null) {
            battleListener.onPoiseChanged(currentEnemy.currentPoise, currentEnemy.maxPoise);
        }

        if (currentEnemy.currentPoise <= 0f) {
            currentEnemy.isPoiseBroken = true;
            enemyState = ActionState.STUNNED;
            enemyStunTimer = 2.4f;
            if (audio != null) {
                audio.playPoiseBreak();
            }
            screenShakeTimer = 0.35f;
            screenShakeIntensity = 20f;
            shockwaves.add(new ShockwaveRing(enemyX, enemyY, Color.parseColor("#F59E0B")));
            spawnSparks(enemyX, enemyY, 32, Color.parseColor("#FEF08A"));
            addCombatText(enemyX, enemyY - 55f, "💫 POISE BROKEN!", Color.parseColor("#F59E0B"), 46f);
            if (battleListener != null) {
                battleListener.onCombatLog("💥 POISE BROKEN! " + currentEnemy.name + " is staggered! Strike for 2x Execution Critical!");
            }
            spawnDroppedLoot(enemyX, enemyY, 2);
        }
    }

    public int getMaxComboStreak() {
        return maxComboStreakInBattle;
    }

    private void applyDamageToEnemy(int dmg, boolean isCrit, int comboHit) {
        if (currentEnemy == null || currentEnemy.currentHp <= 0) return;

        // 1. Backstab check
        boolean isBackstab = (enemyFacingRight && heroX < enemyX) || (!enemyFacingRight && heroX > enemyX);
        if (isBackstab) {
            dmg = (int) (dmg * 1.60f);
            if (audio != null) {
                audio.playBackstab();
            }
            addCombatText(enemyX, enemyY - 45f, "🗡️ BACKSTAB!", Color.parseColor("#F59E0B"), 44f);
            spawnSparks(enemyX, enemyY, 20, Color.parseColor("#FEF08A"));
        }

        // 2. Frontal Armor check (Treant)
        if (currentEnemy.isArmoredFront && !isBackstab) {
            dmg = Math.max(1, (int) (dmg * 0.60f));
            addCombatText(enemyX, enemyY - 35f, "ARMORED! -40%", Color.parseColor("#94A3B8"), 30f);
        }

        // 3. Poise Broken Execution Critical
        if (currentEnemy.isPoiseBroken) {
            dmg = (int) (dmg * 2.0f);
            addCombatText(enemyX, enemyY - 55f, "💥 EXECUTION CRIT!", Color.parseColor("#EF4444"), 48f);
            screenShakeTimer = 0.25f;
            screenShakeIntensity = 18f;
        }

        // 4. Drain Poise
        float poiseDrain = (comboHit == 4) ? 50f : ((comboHit == 3) ? 35f : ((comboHit == 2) ? 20f : 12f));
        drainEnemyPoise(poiseDrain);

        // 5. Update Hit Streak
        comboStreak++;
        comboStreakTimer = 2.4f;
        if (comboStreak > maxComboStreakInBattle) {
            maxComboStreakInBattle = comboStreak;
        }
        if (battleListener != null) {
            battleListener.onComboStreakChanged(comboStreak);
        }

        currentEnemy.currentHp = Math.max(0, currentEnemy.currentHp - dmg);
        enemyState = ActionState.HURT;
        enemyHurtTimer = 0.18f;

        // Enemy knockback away from hero
        float knockback = (comboHit == 3 || comboHit == 4) ? 45f : 20f;
        enemyX += (heroX < enemyX ? knockback : -knockback);
        enemyX = Math.max(getWidth() * 0.08f, Math.min(getWidth() * 0.92f, enemyX));

        if (comboHit == 3 || comboHit == 4) {
            hitStopTimer = 0.06f; // 60ms visceral hit-stop impact
            addUltEnergy(15f);
        } else {
            addUltEnergy(6f);
        }

        if (isCrit || isBackstab) {
            if (random.nextFloat() < 0.45f) {
                spawnDroppedLoot(enemyX, enemyY, 1);
            }
        }

        String label = (comboHit == 4) ? "CRATER DIVE! -" + dmg : ((comboHit == 3) ? "FINISHER! -" + dmg : (comboHit == 2 ? "COMBO 2x! -" + dmg : (isCrit ? "CRIT! -" + dmg : "-" + dmg)));
        int textColor = (comboHit == 4) ? Color.parseColor("#38BDF8") : ((comboHit == 3) ? Color.parseColor("#F59E0B") : (isCrit ? Color.parseColor("#FBBF24") : Color.parseColor("#EF4444")));
        float textSize = (comboHit == 4) ? 48f : ((comboHit == 3) ? 46f : (isCrit ? 42f : 36f));

        addCombatText(enemyX, enemyY - 20f, label, textColor, textSize);
        spawnSparks(enemyX, enemyY, ((comboHit == 3 || comboHit == 4) ? 24 : (isCrit ? 16 : 8)), textColor);

        if (battleListener != null) {
            battleListener.onEnemyDamaged(currentEnemy.currentHp, currentEnemy.maxHp);
        }

        if (currentEnemy.currentHp <= 0) {
            enemyState = ActionState.DEFEATED;
            heroState = ActionState.VICTORY;
            if (audio != null) {
                audio.playVictory();
                audio.playCoinPickup();
            }
            shockwaves.add(new ShockwaveRing(enemyX, enemyY, Color.parseColor("#F59E0B")));
            spawnSparks(enemyX, enemyY, 32, Color.parseColor("#FBBF24"));
            if (battleListener != null) {
                battleListener.onMonsterDefeated();
            }
            spawnDroppedLoot(enemyX, enemyY, 6);
        }
    }

    public void triggerHeroMagic(final int magicTier, final int damage, final int healAmount) {
        heroState = ActionState.CASTING;
        if (audio != null) {
            audio.playMagicCast();
        }

        if (healAmount > 0) {
            addCombatText(heroX, heroY - 45f, "+" + healAmount + " HP", Color.parseColor("#22C55E"), 40f);
            spawnSparks(heroX, heroY, 18, Color.parseColor("#4ADE80"));
        }

        if (damage > 0) {
            float pVx = (facingRight ? 1f : -1f) * 600f;
            projectiles.add(new MagicProjectile(heroX, heroY - 15f, pVx, 0f, damage, magicTier));
        }

        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (heroState == ActionState.CASTING) {
                    heroState = ActionState.IDLE;
                }
            }
        }, 220);
    }

    public void triggerEnemyAttack(final int damage, final boolean isGuarding) {
        // Fallback method for backward compatibility
        if (currentEnemy == null || currentEnemy.currentHp <= 0) return;
        enemyState = ActionState.LUNGE;
        enemyAiTimer = 0.25f;
    }

    // --- Combat Text & Particles ---

    public void addCombatText(float x, float y, String text, int color, float size) {
        combatTexts.add(new FloatingCombatText(x, y, text, color, size));
    }

    public void spawnSparks(float x, float y, int count, int color) {
        for (int i = 0; i < count; i++) {
            particles.add(new CombatParticle(x, y, color));
        }
    }

    public void spawnLeafDust(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            particles.add(new LeafParticle(x, y + 25f));
        }
    }

    // --- Direct Touch Gestures ---

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchStartX = x;
                touchStartY = y;
                touchStartTime = SystemClock.uptimeMillis();
                // Move towards touch side
                if (x < heroX - 40f) {
                    setMoveInput(-1f);
                } else if (x > heroX + 40f) {
                    setMoveInput(1f);
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                if (x < heroX - 30f) {
                    setMoveInput(-1f);
                } else if (x > heroX + 30f) {
                    setMoveInput(1f);
                } else {
                    setMoveInput(0f);
                }
                return true;

            case MotionEvent.ACTION_UP:
                setMoveInput(0f);
                long duration = SystemClock.uptimeMillis() - touchStartTime;
                float dy = y - touchStartY;
                float dx = x - touchStartX;

                // Swipe Up -> Jump
                if (dy < -60f && Math.abs(dy) > Math.abs(dx)) {
                    triggerJump();
                }
                // Fast horizontal swipe -> Dodge Roll
                else if (Math.abs(dx) > 70f && duration < 250) {
                    if (dx > 0) facingRight = true;
                    else facingRight = false;
                    triggerDodgeRoll();
                }
                // Quick tap near enemy -> Strike
                else if (duration < 220 && Math.abs(dx) < 30f && Math.abs(dy) < 30f) {
                    if (Math.abs(x - enemyX) < 140f) {
                        triggerHeroAttackCombo(35, heroWeaponTier, false);
                    }
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                setMoveInput(0f);
                return true;
        }
        return super.onTouchEvent(event);
    }

    // --- Main 60 FPS Loop ---

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        long now = SystemClock.uptimeMillis();
        float dt = (lastTime == 0) ? 0.016f : Math.min(0.05f, (now - lastTime) / 1000f);
        lastTime = now;
        idleTime += dt * 3.5f;

        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        // Ensure positions initialized
        if (!initializedPositions) {
            groundY = (h > w) ? h * 0.58f : h * 0.54f;
            heroX = w * 0.25f;
            heroY = groundY;
            enemyX = w * 0.75f;
            enemyY = groundY;
            initializedPositions = true;
        }

        // Slow-mo and timer updates
        if (slowMoTimer > 0f) {
            slowMoTimer -= dt;
            if (slowMoTimer <= 0f) {
                slowMoFactor = 1.0f;
            }
        }
        if (guaranteedCritTimer > 0f) {
            guaranteedCritTimer -= dt;
            if (guaranteedCritTimer <= 0f) {
                guaranteedCritNext = false;
            }
        }
        if (comboStreakTimer > 0f) {
            comboStreakTimer -= dt;
            if (comboStreakTimer <= 0f && comboStreak > 0) {
                comboStreak = 0;
                if (battleListener != null) {
                    battleListener.onComboStreakChanged(0);
                }
            }
        }

        float worldDt = (slowMoTimer > 0f) ? dt * slowMoFactor : dt;

        // Update ghost echoes
        Iterator<HeroGhostEcho> echoIter = ghostEchoes.iterator();
        while (echoIter.hasNext()) {
            HeroGhostEcho echo = echoIter.next();
            echo.update(dt);
            if (echo.isDead()) echoIter.remove();
        }

        isUpdating = true;
        try {
            if (hitStopTimer > 0f) {
                hitStopTimer -= dt;
                // Freeze world updates during hit-stop crunch!
            } else {
                // --- 1. Hero Physics & Kinematics Update ---
                updateHeroPhysics(dt, w);

                // --- 2. Enemy AI State Machine Update ---
                updateEnemyAI(worldDt, w);

                // --- 3. Magic Projectiles Update ---
                updateProjectiles(worldDt);

                // --- 4. Boss AoE Hazards Update ---
                updateHazards(worldDt);

                // --- 5. Ultimate Solar Blades Update ---
                updateUltBlades(dt);

                // --- 6. Pippin the Forest Wisp AI Update ---
                updatePippinWisp(dt, w);

                // --- 7. Bouncing Ground Loot & Magnetism Update ---
                updateDroppedLoots(dt);
            }
        } finally {
            isUpdating = false;
        }

        if (pendingMonsterSpawn) {
            pendingMonsterSpawn = false;
            spawnNextMonster(pendingHeroLevel);
        }

        // --- Screen Shake Handling ---
        canvas.save();
        if (screenShakeTimer > 0f) {
            screenShakeTimer -= dt;
            float shakeX = (random.nextFloat() * 2f - 1f) * screenShakeIntensity;
            float shakeY = (random.nextFloat() * 2f - 1f) * screenShakeIntensity;
            canvas.translate(shakeX, shakeY);
        }

        // --- Render Scene ---
        drawForestBackdrop(canvas, w, h);
        drawShockwaves(canvas);
        drawGroundShockwaves(canvas);
        drawBriarHazards(canvas);
        drawSporeHazards(canvas);
        drawGhostEchoes(canvas);
        drawHero(canvas, heroX, heroY, dt);
        if (currentEnemy != null) {
            drawEnemy(canvas, enemyX, enemyY, dt);
        }
        drawProjectiles(canvas);
        drawThornDarts(canvas);
        drawShurikenHazards(canvas);
        drawUltimateVFX(canvas, heroX, heroY, dt);
        drawDroppedLoot(canvas);
        drawPippinWisp(canvas, dt);
        drawPippinVFX(canvas, dt);
        drawParticles(canvas, dt);
        drawCombatTexts(canvas, dt);
        drawComboBanner(canvas, w);

        canvas.restore();

        postInvalidateOnAnimation();
    }

    private void updateHeroPhysics(float dt, int w) {
        // Horizontal walk
        if (!isRolling) {
            float speed = 250f * dt;
            heroX += moveInput * speed;
            heroX = Math.max(w * 0.08f, Math.min(w * 0.92f, heroX));
        }

        // Jump & Gravity
        heroY += heroVy * dt;
        heroVy += 1150f * dt; // Gravity
        if (heroY >= groundY) {
            heroY = groundY;
            heroVy = 0f;
            if (heroState == ActionState.DIVE_SLAM) {
                heroState = ActionState.IDLE;
                if (audio != null) {
                    audio.playDiveSlam();
                }
                screenShakeTimer = 0.35f;
                screenShakeIntensity = 22f;
                shockwaves.add(new ShockwaveRing(heroX, groundY, Color.parseColor("#00E5FF")));
                spawnSparks(heroX, groundY, 26, Color.parseColor("#38BDF8"));
                spawnLeafDust(heroX, groundY, 14);

                // Dive Slam Crater AOE impact on enemy
                float scale = getSpriteScale();
                if (currentEnemy != null && currentEnemy.currentHp > 0) {
                    float dist = Math.abs(heroX - enemyX);
                    if (dist < 160f * scale) {
                        int diveDmg = (int) (heroBaseAtkCached * 1.6f);
                        applyDamageToEnemy(diveDmg, true, 4);
                    }
                }
            }
        }

        // Roll timer & i-frames
        if (isRolling) {
            rollTimer -= dt;
            rollIframeTimer -= dt;
            float rollSpeed = (facingRight ? 1f : -1f) * 380f * dt;
            heroX += rollSpeed;
            heroX = Math.max(w * 0.08f, Math.min(w * 0.92f, heroX));
            spawnLeafDust(heroX, heroY, 1);
            if (rollTimer <= 0f) {
                isRolling = false;
                if (heroState == ActionState.ROLLING) {
                    heroState = ActionState.IDLE;
                }
            }
        }

        // Parry Window
        if (parryWindowTimer > 0f) {
            parryWindowTimer -= dt;
        }

        // Combo chain decay timer
        if (comboTimer > 0f) {
            comboTimer -= dt;
            if (comboTimer <= 0f) {
                comboStep = 0;
            }
        }

        // Attack animation reset
        if (heroAttackAnimTimer > 0f) {
            heroAttackAnimTimer -= dt;
            if (heroAttackAnimTimer <= 0f && (heroState == ActionState.ATTACKING || heroState == ActionState.DIVE_SLAM)) {
                heroState = ActionState.IDLE;
            }
        }
    }

    private void updateEnemyAI(float dt, int w) {
        if (currentEnemy == null || currentEnemy.currentHp <= 0) return;

        // Facing direction towards hero
        enemyFacingRight = (enemyX < heroX);

        if (enemyHurtTimer > 0f) {
            enemyHurtTimer -= dt;
            if (enemyHurtTimer <= 0f && enemyState == ActionState.HURT) {
                enemyState = ActionState.IDLE;
            }
            return;
        }

        // Natural poise recovery
        if (!currentEnemy.isPoiseBroken) {
            if (currentEnemy.poiseRecoveryTimer > 0f) {
                currentEnemy.poiseRecoveryTimer -= dt;
            } else if (currentEnemy.currentPoise < currentEnemy.maxPoise) {
                currentEnemy.currentPoise = Math.min(currentEnemy.maxPoise, currentEnemy.currentPoise + dt * 18f);
                if (battleListener != null) {
                    battleListener.onPoiseChanged(currentEnemy.currentPoise, currentEnemy.maxPoise);
                }
            }
        } else {
            if (enemyState != ActionState.STUNNED) {
                currentEnemy.isPoiseBroken = false;
                currentEnemy.currentPoise = currentEnemy.maxPoise;
                if (battleListener != null) {
                    battleListener.onPoiseChanged(currentEnemy.currentPoise, currentEnemy.maxPoise);
                }
            }
        }

        if (enemyState == ActionState.STUNNED) {
            enemyStunTimer -= dt;
            if (enemyStunTimer <= 0f) {
                enemyState = ActionState.IDLE;
                enemyAiTimer = 0.5f;
                addCombatText(enemyX, enemyY - 40f, "RECOVERED!", Color.parseColor("#38BDF8"), 28f);
            }
            return;
        }

        if (enemyState == ActionState.STUCK) {
            enemyAiTimer -= dt;
            if (enemyAiTimer <= 0f) {
                enemyState = ActionState.IDLE;
                enemyAiTimer = 0.5f;
            }
            return;
        }

        if (enemyState == ActionState.FEINT) {
            enemyAiTimer -= dt;
            if (enemyAiTimer <= 0f) {
                enemyState = ActionState.PATROL_CHASE;
            }
            return;
        }

        if (currentEnemy.isBoss && currentEnemy.currentHp <= (int)(currentEnemy.maxHp * 0.35f) && !currentEnemy.isEnraged) {
            currentEnemy.isEnraged = true;
            addCombatText(enemyX, enemyY - 60f, "ENRAGED! 💢", Color.parseColor("#EF4444"), 42f);
            screenShakeTimer = 0.35f;
            screenShakeIntensity = 18f;
        }

        float spdMult = currentEnemy.isEnraged ? 1.35f : 1.0f;
        float dist = Math.abs(heroX - enemyX);
        float scale = getSpriteScale();
        float attackRange = (currentEnemy.isBoss ? 115f : 95f) * scale;

        switch (enemyState) {
            case IDLE:
            case PATROL_CHASE:
                // Specific Monster Special Move Checks
                if (currentEnemy.typeId == 0) {
                    // Slime parabolic leap
                    currentEnemy.slimeLeapTimer -= dt;
                    if (currentEnemy.slimeLeapTimer <= 0f) {
                        currentEnemy.slimeLeapTimer = 3.4f;
                        enemyState = ActionState.TELEGRAPH;
                        enemyAiTimer = 0.50f;
                        addCombatText(enemyX, enemyY - 45f, "⚠ SLIME POUNCE! 🫧", Color.parseColor("#34D399"), 34f);
                        return;
                    }
                } else if (currentEnemy.typeId == 2 && dist < 130f * scale && random.nextFloat() < 0.25f) {
                    // Acorn Bandit Feint Backstep + Shuriken Volley
                    enemyState = ActionState.FEINT;
                    enemyAiTimer = 0.35f;
                    float feintDir = (enemyX > heroX ? 1f : -1f);
                    enemyX += feintDir * 75f;
                    enemyX = Math.max(w * 0.08f, Math.min(w * 0.92f, enemyX));
                    addCombatText(enemyX, enemyY - 40f, "FEINT! 💨", Color.parseColor("#F59E0B"), 34f);
                    shurikenHazards.add(new AcornShurikenHazard(enemyX, groundY - 18f, (enemyX > heroX ? -460f : 460f), 0f, currentEnemy.attack - 2));
                    shurikenHazards.add(new AcornShurikenHazard(enemyX, groundY - 38f, (enemyX > heroX ? -400f : 400f), 0f, currentEnemy.attack - 2));
                    return;
                } else if (currentEnemy.typeId == 3 && random.nextFloat() < 0.22f) {
                    // Elder Bramble Treant Briar Surge
                    enemyState = ActionState.TELEGRAPH;
                    enemyAiTimer = 0.60f;
                    addCombatText(enemyX, enemyY - 50f, "⚠ BRIAR SURGE! 🌿", Color.parseColor("#15803D"), 36f);
                    return;
                }

                if (dist > attackRange) {
                    // Close distance
                    float chaseSpeed = (enemyX > heroX ? -1f : 1f) * 65f * spdMult * dt;
                    enemyX += chaseSpeed;
                    enemyX = Math.max(w * 0.08f, Math.min(w * 0.92f, enemyX));
                } else {
                    // In range -> Windup attack
                    if (currentEnemy.isBoss) {
                        currentEnemy.attackPattern = (currentEnemy.attackPattern + 1) % 3;
                        if (currentEnemy.attackPattern == 1) {
                            // Pattern 1: Ground Slam
                            enemyState = ActionState.BOSS_SLAM;
                            enemyAiTimer = 0.70f / spdMult;
                            addCombatText(enemyX, enemyY - 55f, "⚠ SLAM! JUMP! ⬆", Color.parseColor("#EF4444"), 38f);
                        } else if (currentEnemy.attackPattern == 2) {
                            // Pattern 2: Thorn Volley
                            enemyState = ActionState.TELEGRAPH;
                            enemyAiTimer = 0.55f / spdMult;
                            addCombatText(enemyX, enemyY - 55f, "⚠ VOLLEY! PARRY! 🛡️", Color.parseColor("#F59E0B"), 36f);
                        } else {
                            // Pattern 0: Melee Lunge (chance for Unblockable)
                            currentEnemy.isUnblockableNext = (random.nextFloat() < 0.40f);
                            enemyState = ActionState.TELEGRAPH;
                            enemyAiTimer = 0.50f / spdMult;
                            if (currentEnemy.isUnblockableNext) {
                                addCombatText(enemyX, enemyY - 65f, "⚠ UNBLOCKABLE! ⚔️", Color.parseColor("#EF4444"), 42f);
                            }
                        }
                    } else {
                        enemyState = ActionState.TELEGRAPH;
                        enemyAiTimer = 0.55f;
                    }
                }
                break;

            case BOSS_SLAM:
                enemyAiTimer -= dt;
                float slamTotal = 0.70f / spdMult;
                float slamProgress = Math.max(0f, Math.min(1f, 1f - (enemyAiTimer / slamTotal)));
                enemyY = groundY - (float) Math.sin(slamProgress * Math.PI) * 115f;
                if (enemyAiTimer <= 0f) {
                    enemyY = groundY;
                    if (audio != null) {
                        audio.playGroundSlam();
                    }
                    screenShakeTimer = 0.35f;
                    screenShakeIntensity = 20f;
                    shockwaves.add(new ShockwaveRing(enemyX, groundY, Color.parseColor("#EF4444")));
                    spawnSparks(enemyX, groundY, 20, Color.parseColor("#F59E0B"));
                    shockwaveHazards.add(new GroundShockwaveHazard(enemyX, (enemyX > heroX ? -340f : 340f), currentEnemy.attack + 12));
                    enemyState = ActionState.RECOVERY;
                    enemyAiTimer = 0.65f / spdMult;
                }
                break;

            case TELEGRAPH:
                enemyAiTimer -= dt;
                if (enemyAiTimer <= 0f) {
                    if (currentEnemy.isBoss && currentEnemy.attackPattern == 2) {
                        // Launch Thorn Volley
                        float dir = (enemyX > heroX ? -1f : 1f);
                        thornHazards.add(new ThornDartHazard(enemyX, groundY - 15f, dir * 460f, 0f, currentEnemy.attack - 4));
                        thornHazards.add(new ThornDartHazard(enemyX + dir * 18f, groundY - 35f, dir * 400f, 0f, currentEnemy.attack - 4));
                        spawnSparks(enemyX, groundY - 20f, 10, Color.parseColor("#22C55E"));
                        enemyState = ActionState.RECOVERY;
                        enemyAiTimer = 0.65f / spdMult;
                    } else if (currentEnemy.typeId == 3) {
                        // Treant Briar Surge under hero
                        briarHazards.add(new BriarSpikeHazard(heroX, groundY, currentEnemy.attack + 6));
                        screenShakeTimer = 0.25f;
                        screenShakeIntensity = 14f;
                        enemyState = ActionState.RECOVERY;
                        enemyAiTimer = 0.70f / spdMult;
                    } else {
                        // Launch real-time lunge
                        enemyState = ActionState.LUNGE;
                        enemyAiTimer = (currentEnemy.typeId == 0 ? 0.35f : 0.20f);
                        float lungeDir = (enemyX > heroX) ? -1f : 1f;
                        enemyX += lungeDir * (currentEnemy.isBoss ? 45f : (currentEnemy.typeId == 0 ? 75f : 35f));

                        if (currentEnemy.typeId == 1) {
                            // Shroom spawns toxic spores
                            float sDir = (enemyX > heroX ? -1f : 1f);
                            sporeHazards.add(new ToxicSporeHazard(enemyX, groundY - 25f, sDir * (80f + random.nextFloat() * 60f), -30f, currentEnemy.attack / 3 + 2));
                            sporeHazards.add(new ToxicSporeHazard(enemyX, groundY - 50f, sDir * (40f + random.nextFloat() * 50f), -15f, currentEnemy.attack / 3 + 2));
                            addCombatText(enemyX, enemyY - 45f, "TOXIC SPORES! 🍄", Color.parseColor("#C084FC"), 34f);
                        }

                        checkEnemyHitOnHero();
                    }
                }
                break;

            case LUNGE:
                enemyAiTimer -= dt;
                if (enemyAiTimer <= 0f) {
                    if (currentEnemy.typeId == 0) {
                        // Slime gets stuck in puddle after leap!
                        enemyState = ActionState.STUCK;
                        enemyAiTimer = 1.25f;
                        addCombatText(enemyX, enemyY - 35f, "STUCK! 🫧", Color.parseColor("#6EE7B7"), 34f);
                    } else {
                        enemyState = ActionState.RECOVERY;
                        enemyAiTimer = 0.65f / spdMult; // Vulnerable window for player to punish!
                    }
                }
                break;

            case RECOVERY:
                enemyAiTimer -= dt;
                if (enemyAiTimer <= 0f) {
                    enemyState = ActionState.PATROL_CHASE;
                }
                break;

            default:
                break;
        }
    }

    private void checkEnemyHitOnHero() {
        float dist = Math.abs(heroX - enemyX);
        float scale = getSpriteScale();
        if (dist > 115f * scale) return; // Whiffed out of range

        // 1. Invulnerability check (Dodge Roll i-frame)
        if (rollIframeTimer > 0f) {
            addCombatText(heroX, heroY - 35f, "DODGED! 💨", Color.parseColor("#10B981"), 36f);
            spawnLeafDust(heroX, heroY, 8);
            addUltEnergy(20f);
            return;
        }

        // 2. High-skill Perfect Parry Window check
        if (parryWindowTimer > 0f) {
            if (audio != null) {
                audio.playParry();
            }
            hitStopTimer = 0.12f; // 120ms freeze frame on perfect parry!
            screenShakeTimer = 0.30f;
            screenShakeIntensity = 18f;
            addUltEnergy(30f);

            shockwaves.add(new ShockwaveRing(heroX, heroY, Color.parseColor("#00E5FF")));
            spawnSparks(heroX, heroY, 20, Color.parseColor("#38BDF8"));

            // Drain 50% enemy poise on perfect parry!
            if (currentEnemy != null) {
                drainEnemyPoise(currentEnemy.maxPoise * 0.50f);
            }

            // Enemy stunned for 1.6 seconds!
            enemyState = ActionState.STUNNED;
            enemyStunTimer = 1.6f;
            enemyX += (enemyX > heroX ? 35f : -35f); // Knocked back

            addCombatText(heroX, heroY - 45f, "⚡ PERFECT PARRY!", Color.parseColor("#F59E0B"), 44f);
            addCombatText(enemyX, enemyY - 30f, "STUNNED!", Color.parseColor("#EF4444"), 36f);

            if (battleListener != null && currentEnemy != null) {
                battleListener.onCombatLog("⚡ PERFECT PARRY! Stunned " + currentEnemy.name + " & drained 50% poise!");
            }
            return;
        }

        // 3. Unblockable Boss Attack Guard Crush check
        if (currentEnemy != null && currentEnemy.isUnblockableNext) {
            currentEnemy.isUnblockableNext = false;
            int crushDmg = (int) (currentEnemy.attack * 0.85f);
            if (audio != null) {
                audio.playPoiseBreak();
            }
            heroState = ActionState.HURT;
            screenShakeTimer = 0.35f;
            screenShakeIntensity = 22f;
            heroX += (enemyX < heroX ? 35f : -35f);
            if (comboStreak > 0) {
                comboStreak = 0;
                if (battleListener != null) battleListener.onComboStreakChanged(0);
            }
            addCombatText(heroX, heroY - 45f, "💔 GUARD CRUSHED! -" + crushDmg, Color.parseColor("#EF4444"), 44f);
            spawnSparks(heroX, heroY, 22, Color.parseColor("#F87171"));
            if (battleListener != null) {
                battleListener.onHeroDamaged(crushDmg);
            }
            return;
        }

        // 4. Normal Guard (Shield Block)
        if (isGuarding) {
            int blockDmg = Math.max(1, (int) (currentEnemy.attack * 0.30f));
            if (audio != null) {
                audio.playShieldBlock();
            }
            addCombatText(heroX, heroY - 30f, "BLOCKED! -" + blockDmg, Color.parseColor("#38BDF8"), 34f);
            spawnSparks(heroX, heroY, 10, Color.parseColor("#38BDF8"));
            addUltEnergy(8f);
            if (battleListener != null) {
                battleListener.onHeroDamaged(blockDmg);
            }
            return;
        }

        // 5. Full Hit
        int fullDmg = currentEnemy.attack;
        if (audio != null) {
            audio.playSlash();
        }
        heroState = ActionState.HURT;
        screenShakeTimer = 0.20f;
        screenShakeIntensity = 10f;
        heroX += (enemyX < heroX ? 25f : -25f);
        addUltEnergy(10f);

        // Reset hit streak on unblocked hit
        if (comboStreak > 0) {
            comboStreak = 0;
            if (battleListener != null) {
                battleListener.onComboStreakChanged(0);
            }
        }

        addCombatText(heroX, heroY - 30f, "-" + fullDmg, Color.parseColor("#EF4444"), 38f);
        spawnSparks(heroX, heroY, 12, Color.parseColor("#F87171"));

        if (battleListener != null) {
            battleListener.onHeroDamaged(fullDmg);
        }
    }

    private void updateProjectiles(float dt) {
        Iterator<MagicProjectile> iter = projectiles.iterator();
        while (iter.hasNext()) {
            MagicProjectile p = iter.next();
            p.update(dt);

            // Check collision with enemy
            if (currentEnemy != null && currentEnemy.currentHp > 0) {
                if (Math.abs(p.x - enemyX) < 45f && Math.abs(p.y - enemyY) < 55f) {
                    applyDamageToEnemy(p.damage, false, 2);
                    shockwaves.add(new ShockwaveRing(p.x, p.y, Color.parseColor("#38BDF8")));
                    spawnSparks(p.x, p.y, 16, Color.parseColor("#60A5FA"));
                    iter.remove();
                    continue;
                }
            }

            if (p.x < -50 || p.x > getWidth() + 50) {
                iter.remove();
            }
        }
    }

    // --- Drawing Routines ---

    private void drawForestBackdrop(Canvas canvas, int w, int h) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(isNightMode ? Color.parseColor("#0C1810") : Color.parseColor("#EBF3EB"));
        canvas.drawRect(0, 0, w, h, paint);

        float groundTop = (h > w) ? h * 0.44f : h * 0.48f;
        paint.setColor(isNightMode ? Color.parseColor("#142B1C") : Color.parseColor("#D4E7D4"));
        RectF groundRect = new RectF(-40, groundTop, w + 40, h + 60);
        canvas.drawOval(groundRect, paint);

        paint.setColor(isNightMode ? Color.parseColor("#225434") : Color.parseColor("#A3D9A5"));
        canvas.drawCircle(w * 0.20f, groundTop + (h - groundTop) * 0.35f, 16f, paint);
        canvas.drawCircle(w * 0.82f, groundTop + (h - groundTop) * 0.30f, 22f, paint);
        canvas.drawCircle(w * 0.50f, groundTop + (h - groundTop) * 0.45f, 14f, paint);

        if (!isNightMode) {
            // Solar Canopy God Rays
            paint.setColor(Color.parseColor("#FEF08A"));
            paint.setAlpha(28);
            Path ray1 = new Path();
            ray1.moveTo(w * 0.12f, 0);
            ray1.lineTo(w * 0.32f, 0);
            ray1.lineTo(w * 0.52f, h);
            ray1.lineTo(w * 0.28f, h);
            ray1.close();
            canvas.drawPath(ray1, paint);

            Path ray2 = new Path();
            ray2.moveTo(w * 0.58f, 0);
            ray2.lineTo(w * 0.76f, 0);
            ray2.lineTo(w * 0.94f, h);
            ray2.lineTo(w * 0.72f, h);
            ray2.close();
            canvas.drawPath(ray2, paint);
            paint.setAlpha(255);
        } else {
            // Nighttime Bioluminescent Floating Spores
            paint.setColor(Color.parseColor("#34D399"));
            for (int i = 0; i < 5; i++) {
                float sporePhase = idleTime * 0.8f + (i * 1.25f);
                float sx = (w * (0.15f + (i * 0.18f))) + (float) Math.sin(sporePhase) * 18f;
                float sy = (h * 0.30f + (i * 45f)) + (float) Math.cos(sporePhase * 1.3f) * 14f;
                paint.setAlpha((int) (Math.abs(Math.sin(sporePhase)) * 180 + 40));
                canvas.drawCircle(sx, sy, 3.5f, paint);
            }
            paint.setAlpha(255);
        }
    }

    private void drawHero(Canvas canvas, float cx, float cy, float dt) {
        float bob = (isRolling || heroY < groundY - 2f) ? 0f : (float) Math.sin(idleTime) * 4f;
        float drawX = cx;
        float drawY = cy + bob;

        canvas.save();
        canvas.translate(drawX, drawY);

        float scale = getSpriteScale();
        // Flip horizontally based on facing direction
        canvas.scale(facingRight ? scale : -scale, scale);

        // Ground shadow
        paint.setColor(Color.parseColor("#000000"));
        paint.setAlpha(45);
        canvas.drawOval(new RectF(-36, 32, 36, 46), paint);
        paint.setAlpha(255);

        // Rolling squash & spin
        if (isRolling) {
            float rollDeg = (rollTimer / 0.35f) * 360f;
            canvas.rotate(facingRight ? -rollDeg : rollDeg, 0, 10);
        }

        // Knight Body
        paint.setColor(Color.parseColor("#22C55E"));
        canvas.drawCircle(0, 0, 32f, paint);

        // Cream belly
        paint.setColor(Color.parseColor("#DCFCE7"));
        canvas.drawCircle(0, 6f, 18f, paint);

        // Helmet Visor
        paint.setColor(Color.parseColor("#475569"));
        RectF visorRect = new RectF(-26, -24, 26, 4);
        canvas.drawRoundRect(visorRect, 10f, 10f, paint);

        paint.setColor(Color.parseColor("#F59E0B"));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        canvas.drawRoundRect(visorRect, 10f, 10f, paint);
        paint.setStyle(Paint.Style.FILL);

        // Glowing eyes in visor
        paint.setColor(Color.parseColor("#FEF08A"));
        canvas.drawCircle(-10, -10, 4.5f, paint);
        canvas.drawCircle(10, -10, 4.5f, paint);

        // Sprout Plume on Helmet Top
        float leafSway = (float) Math.sin(idleTime * 1.5f) * 6f;
        paint.setColor(Color.parseColor("#16A34A"));
        Path leafPath = new Path();
        leafPath.moveTo(0, -24);
        leafPath.cubicTo(12 + leafSway, -44, 24 + leafSway, -40, 20 + leafSway, -30);
        leafPath.cubicTo(14 + leafSway, -24, 6, -22, 0, -24);
        canvas.drawPath(leafPath, paint);

        // Acorn Shield (Left Arm)
        float shieldX = -26f;
        float shieldY = 4f;
        if (isGuarding) {
            shieldX = -10f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(parryWindowTimer > 0f ? Color.parseColor("#00E5FF") : Color.parseColor("#38BDF8"));
            paint.setStrokeWidth(parryWindowTimer > 0f ? 6f : 4f);
            canvas.drawCircle(0, 0, 46f, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        paint.setColor(Color.parseColor("#78350F"));
        RectF shieldRect = new RectF(shieldX - 16, shieldY - 20, shieldX + 16, shieldY + 22);
        canvas.drawRoundRect(shieldRect, 14f, 14f, paint);
        paint.setColor(Color.parseColor("#451A03"));
        RectF capRect = new RectF(shieldX - 16, shieldY - 20, shieldX + 16, shieldY - 6);
        canvas.drawRoundRect(capRect, 6f, 6f, paint);

        // Weapon (Right Arm)
        float swordX = 28f;
        float swordY = -6f;
        paint.setColor(heroWeaponTier >= 4 ? Color.parseColor("#FBBF24") : Color.parseColor("#E2E8F0"));
        RectF bladeRect = new RectF(swordX, swordY - 28, swordX + 7, swordY + 12);
        canvas.drawRoundRect(bladeRect, 3f, 3f, paint);
        paint.setColor(Color.parseColor("#D97706"));
        canvas.drawRect(swordX - 4, swordY + 4, swordX + 11, swordY + 8, paint);

        // Dynamic Slash Arcs during combo attacks
        if (heroState == ActionState.ATTACKING) {
            paint.setStyle(Paint.Style.STROKE);
            if (comboStep == 3) {
                paint.setColor(Color.parseColor("#F59E0B"));
                paint.setStrokeWidth(8f);
                canvas.drawArc(new RectF(10, -55, 95, 35), -50, 120, false, paint);
            } else if (comboStep == 2) {
                paint.setColor(Color.parseColor("#38BDF8"));
                paint.setStrokeWidth(6f);
                canvas.drawArc(new RectF(15, -45, 85, 25), -20, 80, false, paint);
            } else {
                paint.setColor(Color.parseColor("#22C55E"));
                paint.setStrokeWidth(5f);
                canvas.drawArc(new RectF(10, -40, 80, 30), -30, 90, false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        canvas.restore();
    }

    private void drawEnemy(Canvas canvas, float cx, float cy, float dt) {
        canvas.save();

        // Telegraph Warning Indicator
        if (enemyState == ActionState.TELEGRAPH) {
            float warnScale = getSpriteScale();
            paint.setColor(Color.parseColor("#EF4444"));
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy - (65f * warnScale), 14f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(20f);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("!", cx, cy - (58f * warnScale), paint);

            // Vibration twitch during windup
            cx += (random.nextFloat() * 6f - 3f);
        }

        // Stunned Dizzy Stars
        if (enemyState == ActionState.STUNNED) {
            drawDizzyStars(canvas, cx, cy - 65f);
        }

        if (currentEnemy.typeId == 0) {
            drawMossySlime(canvas, cx, cy);
        } else if (currentEnemy.typeId == 1) {
            drawGrumbleShroom(canvas, cx, cy);
        } else if (currentEnemy.typeId == 2) {
            drawAcornBandit(canvas, cx, cy);
        } else if (currentEnemy.typeId == 3) {
            drawElderTreant(canvas, cx, cy);
        } else if (currentEnemy.typeId == 4) {
            drawBrambleGolem(canvas, cx, cy);
        } else if (currentEnemy.typeId == 5) {
            drawSporeSovereign(canvas, cx, cy);
        } else {
            drawShadowOwl(canvas, cx, cy);
        }

        // Boss Crown & Enrage Badge
        if (currentEnemy.isBoss) {
            paint.setColor(Color.parseColor("#FEF08A"));
            paint.setTextSize(22f);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("👑 BOSS", cx, cy - 80f, paint);
            if (currentEnemy.isEnraged) {
                paint.setColor(Color.parseColor("#EF4444"));
                paint.setTextSize(17f);
                canvas.drawText("🔥 ENRAGED", cx, cy - 104f, paint);
            }
        }

        // Bespoke Posture / Poise Bar
        drawPoiseBar(canvas, cx, cy, getSpriteScale());

        canvas.restore();
    }

    private void drawPoiseBar(Canvas canvas, float cx, float cy, float scale) {
        if (currentEnemy == null || currentEnemy.currentHp <= 0) return;
        float barWidth = (currentEnemy.isBoss ? 96f : 70f) * scale;
        float barHeight = 8f;
        float barY = cy - (currentEnemy.isBoss ? 116f : 62f) * scale;

        // Background
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#1E293B"));
        RectF bgRect = new RectF(cx - barWidth / 2f, barY, cx + barWidth / 2f, barY + barHeight);
        canvas.drawRoundRect(bgRect, 4f, 4f, paint);

        // Fill
        float pct = Math.max(0f, Math.min(1f, currentEnemy.currentPoise / Math.max(1f, currentEnemy.maxPoise)));
        paint.setColor(currentEnemy.isPoiseBroken ? Color.parseColor("#EF4444") : Color.parseColor("#F59E0B"));
        RectF fillRect = new RectF(cx - barWidth / 2f, barY, cx - barWidth / 2f + (barWidth * pct), barY + barHeight);
        canvas.drawRoundRect(fillRect, 4f, 4f, paint);

        // Outline
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.parseColor("#0F172A"));
        paint.setStrokeWidth(1.5f);
        canvas.drawRoundRect(bgRect, 4f, 4f, paint);
        paint.setStyle(Paint.Style.FILL);

        // Text label
        paint.setTextSize(12f);
        paint.setFakeBoldText(true);
        paint.setColor(currentEnemy.isPoiseBroken ? Color.parseColor("#EF4444") : (isNightMode ? Color.parseColor("#FEF08A") : Color.parseColor("#78350F")));
        paint.setTextAlign(Paint.Align.CENTER);
        String poiseLabel = currentEnemy.isPoiseBroken ? "💫 STAGGERED!" : "POISE";
        canvas.drawText(poiseLabel, cx, barY - 4f, paint);
        paint.setFakeBoldText(false);
    }

    private void drawDizzyStars(Canvas canvas, float cx, float cy) {
        float angle = idleTime * 5f;
        for (int i = 0; i < 3; i++) {
            float starAngle = angle + (i * 2.094f);
            float sx = cx + (float) Math.cos(starAngle) * 28f;
            float sy = cy + (float) Math.sin(starAngle) * 10f;
            paint.setColor(Color.parseColor("#FBBF24"));
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(sx, sy, 4.5f, paint);
        }
    }

    private void drawMossySlime(Canvas canvas, float cx, float cy) {
        float squish = (float) Math.sin(idleTime * 1.8f) * 0.12f;
        float rx = 36f * (1f + squish);
        float ry = 30f * (1f - squish);
        float drawX = (enemyState == ActionState.HURT) ? cx + (enemyFacingRight ? -20f : 20f) : cx;
        float drawY = cy + 10f;

        canvas.save();
        canvas.translate(drawX, drawY);
        float scale = getSpriteScale();
        canvas.scale(enemyFacingRight ? -scale : scale, scale);

        // Shadow
        paint.setColor(Color.parseColor("#000000"));
        paint.setAlpha(40);
        canvas.drawOval(new RectF(-rx, 22, rx, 34), paint);
        paint.setAlpha(255);

        // Slime Body
        paint.setColor(Color.parseColor("#10B981"));
        RectF body = new RectF(-rx, -ry, rx, ry);
        canvas.drawRoundRect(body, rx, ry, paint);

        // Inner Core Glow
        paint.setColor(Color.parseColor("#6EE7B7"));
        canvas.drawCircle(0, 2, 14f, paint);

        // Cute Chibi Eyes
        paint.setColor(Color.parseColor("#064E3B"));
        canvas.drawCircle(-12, -4, 4f, paint);
        canvas.drawCircle(12, -4, 4f, paint);
        paint.setColor(Color.parseColor("#FFFFFF"));
        canvas.drawCircle(-10, -6, 1.8f, paint);
        canvas.drawCircle(14, -6, 1.8f, paint);

        // Rosy Cheeks
        paint.setColor(Color.parseColor("#F472B6"));
        paint.setAlpha(180);
        canvas.drawCircle(-18, 4, 3.5f, paint);
        canvas.drawCircle(18, 4, 3.5f, paint);
        paint.setAlpha(255);

        // Flower on Head
        paint.setColor(Color.parseColor("#F43F5E"));
        canvas.drawCircle(0, -ry - 4, 6f, paint);

        canvas.restore();
    }

    private void drawGrumbleShroom(Canvas canvas, float cx, float cy) {
        float bob = (float) Math.sin(idleTime) * 3f;
        float drawX = (enemyState == ActionState.HURT) ? cx + (enemyFacingRight ? -20f : 20f) : cx;
        float drawY = cy + bob;

        canvas.save();
        canvas.translate(drawX, drawY);
        float scale = getSpriteScale();
        canvas.scale(enemyFacingRight ? -scale : scale, scale);

        // Cap
        paint.setColor(Color.parseColor("#EF4444"));
        RectF cap = new RectF(-38, -34, 38, 4);
        canvas.drawArc(cap, 180, 180, true, paint);

        // White Spots
        paint.setColor(Color.parseColor("#FFFFFF"));
        canvas.drawCircle(-16, -20, 5f, paint);
        canvas.drawCircle(14, -22, 6f, paint);
        canvas.drawCircle(0, -28, 4f, paint);

        // Stem Body
        paint.setColor(Color.parseColor("#FDE047"));
        RectF stem = new RectF(-20, -2, 20, 28);
        canvas.drawRoundRect(stem, 10f, 10f, paint);

        // Grumpy Brow & Eyes
        paint.setColor(Color.parseColor("#78350F"));
        paint.setStrokeWidth(2.5f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(-14, 6, -6, 10, paint);
        canvas.drawLine(14, 6, 6, 10, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(-10, 12, 3f, paint);
        canvas.drawCircle(10, 12, 3f, paint);

        canvas.restore();
    }

    private void drawAcornBandit(Canvas canvas, float cx, float cy) {
        float bob = (float) Math.sin(idleTime * 1.4f) * 4f;
        float drawX = (enemyState == ActionState.HURT) ? cx + (enemyFacingRight ? -25f : 25f) : cx;
        float drawY = cy + bob;

        canvas.save();
        canvas.translate(drawX, drawY);
        float scale = getSpriteScale();
        canvas.scale(enemyFacingRight ? -scale : scale, scale);

        // Squirrel Tail
        paint.setColor(Color.parseColor("#D97706"));
        canvas.drawCircle(32, -6, 22f, paint);

        // Squirrel Body
        paint.setColor(Color.parseColor("#B45309"));
        canvas.drawCircle(0, 4, 26f, paint);

        // Leaf Bandit Mask
        paint.setColor(Color.parseColor("#15803D"));
        RectF mask = new RectF(-22, -12, 22, 4);
        canvas.drawRoundRect(mask, 6f, 6f, paint);

        // Eyes in Mask
        paint.setColor(Color.parseColor("#FEF08A"));
        canvas.drawCircle(-8, -4, 3.5f, paint);
        canvas.drawCircle(8, -4, 3.5f, paint);

        // Acorn Helmet
        paint.setColor(Color.parseColor("#78350F"));
        canvas.drawArc(new RectF(-18, -32, 18, -4), 180, 180, true, paint);

        canvas.restore();
    }

    private void drawElderTreant(Canvas canvas, float cx, float cy) {
        float bob = (float) Math.sin(idleTime * 0.8f) * 3f;
        float drawX = (enemyState == ActionState.HURT) ? cx + (enemyFacingRight ? -30f : 30f) : cx;
        float drawY = cy + bob - 10f;

        canvas.save();
        canvas.translate(drawX, drawY);
        float scale = getSpriteScale();
        canvas.scale(enemyFacingRight ? -scale : scale, scale);

        // Ancient Bark Body
        paint.setColor(Color.parseColor("#451A03"));
        RectF trunk = new RectF(-40, -45, 40, 45);
        canvas.drawRoundRect(trunk, 18f, 18f, paint);

        // Branch Antlers
        paint.setColor(Color.parseColor("#78350F"));
        paint.setStrokeWidth(5f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(-24, -45, -42, -75, paint);
        canvas.drawLine(24, -45, 42, -75, paint);
        paint.setStyle(Paint.Style.FILL);

        // Antler Leaf Clusters
        paint.setColor(Color.parseColor("#22C55E"));
        canvas.drawCircle(-42, -75, 12f, paint);
        canvas.drawCircle(42, -75, 12f, paint);

        // Glowing Tree Eyes
        paint.setColor(Color.parseColor("#38BDF8"));
        canvas.drawCircle(-14, -14, 5f, paint);
        canvas.drawCircle(14, -14, 5f, paint);

        // Leafy Beard
        paint.setColor(Color.parseColor("#16A34A"));
        Path beard = new Path();
        beard.moveTo(-20, 10);
        beard.lineTo(0, 38);
        beard.lineTo(20, 10);
        canvas.drawPath(beard, paint);

        canvas.restore();
    }

    private void drawBrambleGolem(Canvas canvas, float cx, float cy) {
        float bob = (float) Math.sin(idleTime * 0.7f) * 2f;
        float drawX = (enemyState == ActionState.HURT) ? cx + (enemyFacingRight ? -30f : 30f) : cx;
        float drawY = cy + bob - 15f;

        canvas.save();
        canvas.translate(drawX, drawY);
        float scale = getSpriteScale() * 1.25f;
        canvas.scale(enemyFacingRight ? -scale : scale, scale);

        // Heavy Stone Shadow
        paint.setColor(Color.parseColor("#000000"));
        paint.setAlpha(55);
        canvas.drawOval(new RectF(-48, 38, 48, 54), paint);
        paint.setAlpha(255);

        // Massive Granite Torso
        paint.setColor(Color.parseColor("#334155"));
        RectF torso = new RectF(-46, -42, 46, 42);
        canvas.drawRoundRect(torso, 16f, 16f, paint);

        // Mossy Overgrowth Vines
        paint.setColor(Color.parseColor("#15803D"));
        paint.setStrokeWidth(4.5f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(-36, -20, 20, 30, paint);
        canvas.drawLine(36, -15, -20, 32, paint);
        paint.setStyle(Paint.Style.FILL);

        // Stone Horns / Antlers
        paint.setColor(Color.parseColor("#475569"));
        Path leftHorn = new Path();
        leftHorn.moveTo(-25, -42);
        leftHorn.lineTo(-48, -75);
        leftHorn.lineTo(-18, -55);
        leftHorn.close();
        canvas.drawPath(leftHorn, paint);

        Path rightHorn = new Path();
        rightHorn.moveTo(25, -42);
        rightHorn.lineTo(48, -75);
        rightHorn.lineTo(18, -55);
        rightHorn.close();
        canvas.drawPath(rightHorn, paint);

        // Glowing Rune Eyes
        paint.setColor(currentEnemy.isEnraged ? Color.parseColor("#EF4444") : Color.parseColor("#F59E0B"));
        canvas.drawCircle(-16, -10, 6f, paint);
        canvas.drawCircle(16, -10, 6f, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(-16, -10, 2.5f, paint);
        canvas.drawCircle(16, -10, 2.5f, paint);

        canvas.restore();
    }

    private void drawSporeSovereign(Canvas canvas, float cx, float cy) {
        float bob = (float) Math.sin(idleTime * 1.1f) * 4f;
        float drawX = (enemyState == ActionState.HURT) ? cx + (enemyFacingRight ? -25f : 25f) : cx;
        float drawY = cy + bob - 12f;

        canvas.save();
        canvas.translate(drawX, drawY);
        float scale = getSpriteScale() * 1.20f;
        canvas.scale(enemyFacingRight ? -scale : scale, scale);

        // Royal Amethyst Cap
        paint.setColor(Color.parseColor("#7E22CE"));
        RectF cap = new RectF(-48, -44, 48, 6);
        canvas.drawArc(cap, 180, 180, true, paint);

        // Gold Sovereign Crown Rim
        paint.setColor(Color.parseColor("#FEF08A"));
        paint.setStrokeWidth(3.5f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(-46, 6, 46, 6, paint);
        paint.setStyle(Paint.Style.FILL);

        // Glowing Spore Spots
        paint.setColor(Color.parseColor("#C084FC"));
        canvas.drawCircle(-24, -26, 7f, paint);
        canvas.drawCircle(22, -28, 8f, paint);
        canvas.drawCircle(0, -36, 5f, paint);

        // Toxic Stem Body
        paint.setColor(Color.parseColor("#581C87"));
        RectF stem = new RectF(-26, 6, 26, 42);
        canvas.drawRoundRect(stem, 12f, 12f, paint);

        // Glowing Monarch Eyes
        paint.setColor(currentEnemy.isEnraged ? Color.parseColor("#EF4444") : Color.parseColor("#FBBF24"));
        canvas.drawCircle(-14, 20, 5f, paint);
        canvas.drawCircle(14, 20, 5f, paint);

        canvas.restore();
    }

    private void drawShadowOwl(Canvas canvas, float cx, float cy) {
        float flap = (float) Math.sin(idleTime * 2.2f) * 6f;
        float drawX = (enemyState == ActionState.HURT) ? cx + (enemyFacingRight ? -25f : 25f) : cx;
        float drawY = cy + flap - 24f;

        canvas.save();
        canvas.translate(drawX, drawY);
        float scale = getSpriteScale() * 1.20f;
        canvas.scale(enemyFacingRight ? -scale : scale, scale);

        // Feathery Wings
        paint.setColor(Color.parseColor("#1E293B"));
        canvas.drawOval(new RectF(-56, -20, -18, 30), paint);
        canvas.drawOval(new RectF(18, -20, 56, 30), paint);

        // Obsidian Body
        paint.setColor(Color.parseColor("#0F172A"));
        canvas.drawCircle(0, 0, 32f, paint);

        // Raptor Talons
        paint.setColor(Color.parseColor("#F59E0B"));
        paint.setStrokeWidth(3f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(-12, 30, -18, 42, paint);
        canvas.drawLine(-12, 30, -6, 42, paint);
        canvas.drawLine(12, 30, 6, 42, paint);
        canvas.drawLine(12, 30, 18, 42, paint);
        paint.setStyle(Paint.Style.FILL);

        // Intense Owl Eyes
        paint.setColor(currentEnemy.isEnraged ? Color.parseColor("#EF4444") : Color.parseColor("#FBBF24"));
        canvas.drawCircle(-12, -4, 8f, paint);
        canvas.drawCircle(12, -4, 8f, paint);
        paint.setColor(Color.BLACK);
        canvas.drawCircle(-12, -4, 4f, paint);
        canvas.drawCircle(12, -4, 4f, paint);

        // Beak
        paint.setColor(Color.parseColor("#F59E0B"));
        Path beak = new Path();
        beak.moveTo(-5, 4);
        beak.lineTo(0, 16);
        beak.lineTo(5, 4);
        beak.close();
        canvas.drawPath(beak, paint);

        canvas.restore();
    }

    private void updateHazards(float dt) {
        // 1. Ground Shockwaves
        Iterator<GroundShockwaveHazard> shockIter = shockwaveHazards.iterator();
        while (shockIter.hasNext()) {
            GroundShockwaveHazard h = shockIter.next();
            h.update(dt);

            // Collision check with Hero
            if (h.active && Math.abs(h.x - heroX) < 42f) {
                if (heroY >= groundY - 18f) {
                    // Hero on ground -> Hit!
                    h.active = false;
                    heroState = ActionState.HURT;
                    screenShakeTimer = 0.25f;
                    screenShakeIntensity = 14f;
                    int dmg = h.damage;
                    addCombatText(heroX, heroY - 35f, "SLAM HIT! -" + dmg, Color.parseColor("#EF4444"), 38f);
                    spawnSparks(heroX, heroY, 14, Color.parseColor("#F87171"));
                    addUltEnergy(10f);
                    if (battleListener != null) {
                        battleListener.onHeroDamaged(dmg);
                    }
                } else {
                    // Hero is in the air via Jump!
                    h.active = false;
                    addCombatText(heroX, heroY - 45f, "JUMP DODGE! ⬆", Color.parseColor("#38BDF8"), 40f);
                    spawnLeafDust(heroX, heroY, 6);
                    addUltEnergy(20f);
                }
            }

            if (h.isDead() || h.x < -60 || h.x > getWidth() + 60) {
                shockIter.remove();
            }
        }

        // 2. Thorn Darts
        Iterator<ThornDartHazard> thornIter = thornHazards.iterator();
        while (thornIter.hasNext()) {
            ThornDartHazard t = thornIter.next();
            t.update(dt);

            if (t.active && !t.reflected && Math.abs(t.x - heroX) < 45f && Math.abs(t.y - heroY) < 55f) {
                if (parryWindowTimer > 0f) {
                    // Perfect Parry Reflection!
                    t.reflected = true;
                    t.vx = -t.vx * 1.6f;
                    if (audio != null) audio.playReflectDing();
                    screenShakeTimer = 0.20f;
                    screenShakeIntensity = 12f;
                    addCombatText(heroX, heroY - 45f, "THORN REFLECTED! ⚡", Color.parseColor("#F59E0B"), 40f);
                    spawnSparks(heroX, heroY, 16, Color.parseColor("#FDE047"));
                    addUltEnergy(25f);
                } else if (rollIframeTimer > 0f) {
                    // Dodge Roll through it!
                    t.active = false;
                    addCombatText(heroX, heroY - 35f, "DODGED! 💨", Color.parseColor("#10B981"), 34f);
                    addUltEnergy(15f);
                } else if (isGuarding) {
                    // Normal block
                    t.active = false;
                    int blockDmg = Math.max(1, t.damage / 3);
                    if (audio != null) audio.playShieldBlock();
                    addCombatText(heroX, heroY - 30f, "BLOCKED! -" + blockDmg, Color.parseColor("#38BDF8"), 32f);
                    if (battleListener != null) battleListener.onHeroDamaged(blockDmg);
                } else {
                    // Direct hit
                    t.active = false;
                    heroState = ActionState.HURT;
                    addCombatText(heroX, heroY - 30f, "-" + t.damage, Color.parseColor("#EF4444"), 36f);
                    spawnSparks(heroX, heroY, 10, Color.parseColor("#F87171"));
                    addUltEnergy(10f);
                    if (battleListener != null) battleListener.onHeroDamaged(t.damage);
                }
            } else if (t.active && t.reflected && currentEnemy != null && currentEnemy.currentHp > 0 && Math.abs(t.x - enemyX) < 50f) {
                // Reflected thorn hits the Boss!
                t.active = false;
                int reflectDmg = t.damage * 2;
                applyDamageToEnemy(reflectDmg, true, 2);
                enemyState = ActionState.STUNNED;
                enemyStunTimer = 1.3f;
                addCombatText(enemyX, enemyY - 45f, "BOSS PUNISHED! -" + reflectDmg, Color.parseColor("#F59E0B"), 42f);
                shockwaves.add(new ShockwaveRing(enemyX, enemyY, Color.parseColor("#F59E0B")));
            }

            if (t.isDead() || t.x < -60 || t.x > getWidth() + 60) {
                thornIter.remove();
            }
        }

        // 3. Toxic Spores (Grumble Shroom)
        Iterator<ToxicSporeHazard> sporeIter = sporeHazards.iterator();
        while (sporeIter.hasNext()) {
            ToxicSporeHazard s = sporeIter.next();
            s.update(dt);

            if (s.active && Math.abs(s.x - heroX) < 32f && Math.abs(s.y - heroY) < 36f) {
                if (rollIframeTimer > 0f) {
                    addCombatText(heroX, heroY - 35f, "SPORE DODGED! 💨", Color.parseColor("#34D399"), 30f);
                } else {
                    s.active = false;
                    int sporeDmg = s.damage;
                    addCombatText(heroX, heroY - 35f, "POISON! -" + sporeDmg, Color.parseColor("#A855F7"), 34f);
                    spawnSparks(heroX, heroY, 8, Color.parseColor("#C084FC"));
                    if (battleListener != null) {
                        battleListener.onHeroDamaged(sporeDmg);
                    }
                }
            }

            if (s.isDead() || s.x < -40 || s.x > getWidth() + 40) {
                sporeIter.remove();
            }
        }

        // 4. Acorn Shurikens (Bandit)
        Iterator<AcornShurikenHazard> shurikenIter = shurikenHazards.iterator();
        while (shurikenIter.hasNext()) {
            AcornShurikenHazard k = shurikenIter.next();
            k.update(dt);

            if (k.active && !k.reflected && Math.abs(k.x - heroX) < 42f && Math.abs(k.y - heroY) < 48f) {
                if (parryWindowTimer > 0f) {
                    k.reflected = true;
                    k.vx = -k.vx * 1.5f;
                    if (audio != null) audio.playReflectDing();
                    addCombatText(heroX, heroY - 40f, "SHURIKEN DEFLECTED! ⚡", Color.parseColor("#00E5FF"), 38f);
                    spawnSparks(heroX, heroY, 14, Color.parseColor("#38BDF8"));
                    addUltEnergy(25f);
                } else if (rollIframeTimer > 0f) {
                    k.active = false;
                    addCombatText(heroX, heroY - 35f, "DODGED! 💨", Color.parseColor("#10B981"), 34f);
                    addUltEnergy(15f);
                } else if (isGuarding) {
                    k.active = false;
                    int bDmg = Math.max(1, k.damage / 3);
                    if (audio != null) audio.playShieldBlock();
                    addCombatText(heroX, heroY - 30f, "BLOCKED! -" + bDmg, Color.parseColor("#38BDF8"), 30f);
                    if (battleListener != null) battleListener.onHeroDamaged(bDmg);
                } else {
                    k.active = false;
                    heroState = ActionState.HURT;
                    if (comboStreak > 0) {
                        comboStreak = 0;
                        if (battleListener != null) battleListener.onComboStreakChanged(0);
                    }
                    addCombatText(heroX, heroY - 30f, "-" + k.damage, Color.parseColor("#EF4444"), 36f);
                    spawnSparks(heroX, heroY, 10, Color.parseColor("#F87171"));
                    if (battleListener != null) battleListener.onHeroDamaged(k.damage);
                }
            } else if (k.active && k.reflected && currentEnemy != null && currentEnemy.currentHp > 0 && Math.abs(k.x - enemyX) < 45f) {
                k.active = false;
                int reflectDmg = k.damage * 2;
                applyDamageToEnemy(reflectDmg, true, 2);
                enemyState = ActionState.STUNNED;
                enemyStunTimer = 1.2f;
                addCombatText(enemyX, enemyY - 45f, "COUNTERED! -" + reflectDmg, Color.parseColor("#F59E0B"), 40f);
            }

            if (k.isDead() || k.x < -60 || k.x > getWidth() + 60) {
                shurikenIter.remove();
            }
        }

        // 5. Briar Spikes (Treant)
        Iterator<BriarSpikeHazard> briarIter = briarHazards.iterator();
        while (briarIter.hasNext()) {
            BriarSpikeHazard b = briarIter.next();
            b.update(dt);

            if (b.active && b.erupted && Math.abs(b.x - heroX) < 32f) {
                if (heroY < groundY - 24f) {
                    // Airborne jump dodge!
                    b.active = false;
                    addCombatText(heroX, heroY - 45f, "BRIAR JUMP DODGE! ⬆", Color.parseColor("#38BDF8"), 38f);
                    addUltEnergy(20f);
                } else if (rollIframeTimer > 0f) {
                    b.active = false;
                    addCombatText(heroX, heroY - 35f, "ROLL DODGE! 💨", Color.parseColor("#10B981"), 34f);
                    addUltEnergy(15f);
                } else {
                    b.active = false;
                    heroState = ActionState.HURT;
                    if (comboStreak > 0) {
                        comboStreak = 0;
                        if (battleListener != null) battleListener.onComboStreakChanged(0);
                    }
                    addCombatText(heroX, heroY - 35f, "BRIAR PIERCE! -" + b.damage, Color.parseColor("#EF4444"), 38f);
                    spawnSparks(heroX, heroY, 14, Color.parseColor("#EF4444"));
                    if (battleListener != null) battleListener.onHeroDamaged(b.damage);
                }
            }

            if (b.isDead()) {
                briarIter.remove();
            }
        }
    }

    private void drawBriarHazards(Canvas canvas) {
        for (BriarSpikeHazard b : briarHazards) {
            b.draw(canvas, paint);
        }
    }

    private void drawSporeHazards(Canvas canvas) {
        for (ToxicSporeHazard s : sporeHazards) {
            s.draw(canvas, paint);
        }
    }

    private void drawShurikenHazards(Canvas canvas) {
        for (AcornShurikenHazard k : shurikenHazards) {
            k.draw(canvas, paint);
        }
    }

    private void drawGhostEchoes(Canvas canvas) {
        float scale = getSpriteScale();
        for (HeroGhostEcho echo : ghostEchoes) {
            echo.draw(canvas, paint, scale);
        }
    }

    private void updateUltBlades(float dt) {
        if (ultAnimTimer > 0f) {
            ultAnimTimer -= dt;
            for (UltSolarBlade b : ultBlades) {
                b.update(dt);
            }
            if (ultAnimTimer <= 0f && heroState == ActionState.ULTIMATE) {
                heroState = ActionState.IDLE;
                ultBlades.clear();
            }
        }
    }

    private void drawGroundShockwaves(Canvas canvas) {
        for (GroundShockwaveHazard h : shockwaveHazards) {
            h.draw(canvas, paint, groundY);
        }
    }

    private void drawThornDarts(Canvas canvas) {
        for (ThornDartHazard t : thornHazards) {
            t.draw(canvas, paint);
        }
    }

    private void drawUltimateVFX(Canvas canvas, float cx, float cy, float dt) {
        if (ultAnimTimer > 0f) {
            for (UltSolarBlade b : ultBlades) {
                b.draw(canvas, paint, cx, cy);
            }
        }
    }

    private void drawProjectiles(Canvas canvas) {
        for (MagicProjectile p : projectiles) {
            paint.setColor(p.magicTier >= 3 ? Color.parseColor("#A855F7") : Color.parseColor("#38BDF8"));
            canvas.drawCircle(p.x, p.y, 10f, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(p.x, p.y, 5f, paint);
        }
    }

    private void drawShockwaves(Canvas canvas) {
        Iterator<ShockwaveRing> iter = shockwaves.iterator();
        while (iter.hasNext()) {
            ShockwaveRing s = iter.next();
            s.update(0.016f);
            if (s.isDead()) {
                iter.remove();
            } else {
                s.draw(canvas, paint);
            }
        }
    }

    private void drawParticles(Canvas canvas, float dt) {
        Iterator<CombatParticle> pIter = particles.iterator();
        while (pIter.hasNext()) {
            CombatParticle p = pIter.next();
            p.update(dt);
            if (p.isDead()) {
                pIter.remove();
            } else {
                p.draw(canvas, paint);
            }
        }
    }

    private void drawCombatTexts(Canvas canvas, float dt) {
        Iterator<FloatingCombatText> tIter = combatTexts.iterator();
        while (tIter.hasNext()) {
            FloatingCombatText txt = tIter.next();
            txt.update(dt);
            if (txt.isDead()) {
                tIter.remove();
            } else {
                txt.draw(canvas, textPaint);
            }
        }
    }

    private void drawComboBanner(Canvas canvas, int w) {
        if (comboTimer > 0f && comboStep > 1) {
            textPaint.setTextSize(26f);
            textPaint.setColor(comboStep == 3 ? (isNightMode ? Color.parseColor("#F59E0B") : Color.parseColor("#B45309")) : (isNightMode ? Color.parseColor("#38BDF8") : Color.parseColor("#0284C7")));
            textPaint.setAlpha((int) (Math.min(1f, comboTimer * 1.5f) * 255));
            String banner = (comboStep == 3) ? "⚔️ 3-HIT THORN FINISHER!" : "⚔️ 2-HIT ACORN JAB!";
            canvas.drawText(banner, w * 0.5f, 40f, textPaint);
        }

        if (comboStreak >= 3) {
            textPaint.setTextSize(28f);
            String rank = comboStreak >= 10 ? "⭐ S-RANK " + comboStreak + "x COMBO!" : (comboStreak >= 6 ? "⚡ A-RANK " + comboStreak + "x COMBO!" : "🔥 " + comboStreak + "x COMBO!");
            int color = comboStreak >= 10 ? (isNightMode ? Color.parseColor("#FEF08A") : Color.parseColor("#B45309")) : (comboStreak >= 6 ? (isNightMode ? Color.parseColor("#F59E0B") : Color.parseColor("#C2410C")) : (isNightMode ? Color.parseColor("#38BDF8") : Color.parseColor("#0284C7")));
            textPaint.setColor(color);
            textPaint.setAlpha(240);
            canvas.drawText(rank, w * 0.5f, 72f, textPaint);
        }
    }

    // --- Sub-classes ---

    private static class MagicProjectile {
        float x, y, vx, vy;
        int damage;
        int magicTier;

        MagicProjectile(float x, float y, float vx, float vy, int dmg, int tier) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.damage = dmg;
            this.magicTier = tier;
        }

        void update(float dt) {
            x += vx * dt;
            y += vy * dt;
        }
    }

    private static class ShockwaveRing {
        float x, y;
        float radius = 10f;
        int color;
        float alpha = 1f;

        ShockwaveRing(float x, float y, int c) {
            this.x = x;
            this.y = y;
            this.color = c;
        }

        void update(float dt) {
            radius += dt * 260f;
            alpha -= dt * 3.2f;
        }

        boolean isDead() { return alpha <= 0f; }

        void draw(Canvas canvas, Paint paint) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
            paint.setStrokeWidth(6f * alpha);
            paint.setAlpha((int) (Math.max(0, alpha) * 255));
            canvas.drawCircle(x, y, radius, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private static class FloatingCombatText {
        float x, y;
        String text;
        int color;
        float size;
        float alpha = 1f;

        FloatingCombatText(float x, float y, String t, int c, float s) {
            this.x = x;
            this.y = y;
            this.text = t;
            this.color = c;
            this.size = s;
        }

        void update(float dt) {
            y -= dt * 65f;
            alpha -= dt * 1.4f;
        }

        boolean isDead() { return alpha <= 0f; }

        void draw(Canvas canvas, Paint paint) {
            paint.setColor(color);
            paint.setAlpha((int) (Math.max(0, alpha) * 255));
            paint.setTextSize(size);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(text, x, y, paint);
        }
    }

    private static class CombatParticle {
        float x, y, vx, vy;
        int color;
        float life = 1f;

        CombatParticle(float x, float y, int c) {
            this.x = x;
            this.y = y;
            this.color = c;
            float angle = (float) (Math.random() * Math.PI * 2);
            float speed = 80f + (float) Math.random() * 140f;
            this.vx = (float) Math.cos(angle) * speed;
            this.vy = (float) Math.sin(angle) * speed;
        }

        void update(float dt) {
            x += vx * dt;
            y += vy * dt;
            life -= dt * 2.5f;
        }

        boolean isDead() { return life <= 0f; }

        void draw(Canvas canvas, Paint paint) {
            paint.setColor(color);
            paint.setAlpha((int) (Math.max(0, life) * 255));
            canvas.drawCircle(x, y, 4f + life * 3f, paint);
        }
    }

    private static class LeafParticle extends CombatParticle {
        LeafParticle(float x, float y) {
            super(x, y, Color.parseColor("#22C55E"));
            this.vx = (float) (Math.random() * 80f - 40f);
            this.vy = (float) (Math.random() * -50f - 20f);
            this.life = 0.8f;
        }

        @Override
        void draw(Canvas canvas, Paint paint) {
            paint.setColor(Color.parseColor("#4ADE80"));
            paint.setAlpha((int) (Math.max(0, life) * 255));
            canvas.drawOval(new RectF(x - 5, y - 3, x + 5, y + 3), paint);
        }
    }

    private static class GroundShockwaveHazard {
        float x;
        float vx;
        int damage;
        boolean active = true;
        float life = 1.6f;

        GroundShockwaveHazard(float x, float vx, int dmg) {
            this.x = x;
            this.vx = vx;
            this.damage = dmg;
        }

        void update(float dt) {
            x += vx * dt;
            life -= dt;
        }

        boolean isDead() { return !active || life <= 0f; }

        void draw(Canvas canvas, Paint paint, float groundY) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(Color.parseColor("#F59E0B"));
            paint.setStrokeWidth(5.5f);
            paint.setAlpha(220);
            RectF arc = new RectF(x - 26f, groundY - 24f, x + 26f, groundY + 10f);
            canvas.drawArc(arc, 180, 180, false, paint);
            paint.setColor(Color.parseColor("#EF4444"));
            paint.setStrokeWidth(3f);
            canvas.drawArc(new RectF(x - 14f, groundY - 14f, x + 14f, groundY + 6f), 180, 180, false, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private static class ThornDartHazard {
        float x, y;
        float vx, vy;
        int damage;
        boolean active = true;
        boolean reflected = false;
        float life = 2.2f;

        ThornDartHazard(float x, float y, float vx, float vy, int dmg) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.damage = dmg;
        }

        void update(float dt) {
            x += vx * dt;
            y += vy * dt;
            life -= dt;
        }

        boolean isDead() { return !active || life <= 0f; }

        void draw(Canvas canvas, Paint paint) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(reflected ? Color.parseColor("#38BDF8") : Color.parseColor("#15803D"));
            canvas.drawCircle(x, y, 7f, paint);
            paint.setColor(reflected ? Color.parseColor("#FEF08A") : Color.parseColor("#86EFAC"));
            canvas.drawCircle(x, y, 3.5f, paint);
        }
    }

    private static class UltSolarBlade {
        float angle;
        float dist;
        float rotSpeed;
        int color;

        UltSolarBlade(float angle, float dist, float speed, int color) {
            this.angle = angle;
            this.dist = dist;
            this.rotSpeed = speed;
            this.color = color;
        }

        void update(float dt) {
            angle += rotSpeed * dt;
        }

        void draw(Canvas canvas, Paint paint, float cx, float cy) {
            float bx = cx + (float) Math.cos(angle) * dist;
            float by = cy + (float) Math.sin(angle) * dist * 0.65f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawCircle(bx, by, 9f, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(bx, by, 4f, paint);
        }
    }

    private static class HeroGhostEcho {
        float x, y;
        boolean facingRight;
        int color;
        float alpha = 0.70f;

        HeroGhostEcho(float x, float y, boolean facingRight, int color) {
            this.x = x;
            this.y = y;
            this.facingRight = facingRight;
            this.color = color;
        }

        void update(float dt) {
            alpha -= dt * 1.5f;
        }

        boolean isDead() { return alpha <= 0f; }

        void draw(Canvas canvas, Paint paint, float spriteScale) {
            canvas.save();
            canvas.translate(x, y);
            canvas.scale(facingRight ? spriteScale : -spriteScale, spriteScale);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            paint.setAlpha((int) (Math.max(0, alpha) * 140));
            canvas.drawCircle(0, 0, 32f, paint);
            canvas.drawRoundRect(new RectF(-26, -24, 26, 4), 10f, 10f, paint);
            paint.setAlpha(255);
            canvas.restore();
        }
    }

    private static class ToxicSporeHazard {
        float x, y;
        float vx, vy;
        int damage;
        boolean active = true;
        float life = 4.0f;
        float pulsePhase = 0f;

        ToxicSporeHazard(float x, float y, float vx, float vy, int damage) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.damage = damage;
            this.pulsePhase = (float) (Math.random() * Math.PI * 2);
        }

        void update(float dt) {
            x += vx * dt;
            y += vy * dt;
            pulsePhase += dt * 4f;
            life -= dt;
            vx *= (1f - dt * 0.4f);
            vy = (float) Math.sin(pulsePhase) * 20f;
        }

        boolean isDead() { return !active || life <= 0f; }

        void draw(Canvas canvas, Paint paint) {
            float r = 12f + (float) Math.sin(pulsePhase) * 3f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.parseColor("#A855F7"));
            paint.setAlpha(170);
            canvas.drawCircle(x, y, r, paint);
            paint.setColor(Color.parseColor("#D8B4FE"));
            paint.setAlpha(240);
            canvas.drawCircle(x, y, r * 0.5f, paint);
            paint.setAlpha(255);
        }
    }

    private static class AcornShurikenHazard {
        float x, y;
        float vx, vy;
        int damage;
        boolean active = true;
        boolean reflected = false;
        float rot = 0f;
        float life = 2.5f;

        AcornShurikenHazard(float x, float y, float vx, float vy, int damage) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.damage = damage;
        }

        void update(float dt) {
            x += vx * dt;
            y += vy * dt;
            rot += (reflected ? -900f : 900f) * dt;
            life -= dt;
        }

        boolean isDead() { return !active || life <= 0f; }

        void draw(Canvas canvas, Paint paint) {
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(rot);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(reflected ? Color.parseColor("#38BDF8") : Color.parseColor("#B45309"));
            canvas.drawRect(-12f, -4f, 12f, 4f, paint);
            canvas.drawRect(-4f, -12f, 4f, 12f, paint);
            paint.setColor(reflected ? Color.parseColor("#FEF08A") : Color.parseColor("#FDE68A"));
            canvas.drawCircle(0, 0, 4f, paint);
            canvas.restore();
        }
    }

    private static class BriarSpikeHazard {
        float x;
        float groundY;
        int damage;
        boolean active = true;
        float timer = 0.55f;
        float spikeHeight = 0f;
        boolean erupted = false;
        float life = 1.3f;

        BriarSpikeHazard(float x, float groundY, int damage) {
            this.x = x;
            this.groundY = groundY;
            this.damage = damage;
        }

        void update(float dt) {
            if (timer > 0f) {
                timer -= dt;
                if (timer <= 0f) {
                    erupted = true;
                    spikeHeight = 48f;
                }
            } else {
                life -= dt;
                if (life < 0.3f) {
                    spikeHeight = (life / 0.3f) * 48f;
                }
            }
        }

        boolean isDead() { return !active || life <= 0f; }

        void draw(Canvas canvas, Paint paint) {
            if (!erupted) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.parseColor("#EF4444"));
                paint.setAlpha(190);
                canvas.drawOval(new RectF(x - 22f, groundY - 4f, x + 22f, groundY + 4f), paint);
                paint.setAlpha(255);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.parseColor("#3F2108"));
                Path spike = new Path();
                spike.moveTo(x - 18f, groundY);
                spike.lineTo(x, groundY - spikeHeight);
                spike.lineTo(x + 18f, groundY);
                spike.close();
                canvas.drawPath(spike, paint);

                paint.setColor(Color.parseColor("#15803D"));
                Path spine = new Path();
                spine.moveTo(x - 7f, groundY);
                spine.lineTo(x, groundY - spikeHeight * 0.75f);
                spine.lineTo(x + 7f, groundY);
                spine.close();
                canvas.drawPath(spine, paint);
            }
        }
    }

    // --- Phase 6: Pippin the Forest Wisp Companion & Bouncing Ground Loot Methods ---

    private void updatePippinWisp(float dt, int w) {
        float scale = (w > 0) ? (w / 1080f) : 1.0f;
        wispHoverTimer += dt;
        wispBlinkTimer += dt;
        if (wispBlinkTimer > 4.5f) {
            wispBlinkTimer = 0f;
        }

        // Decay timers
        if (wispHealCooldown > 0f) wispHealCooldown -= dt;
        if (wispZapCooldown > 0f) wispZapCooldown -= dt;
        if (wispHealAnimTimer > 0f) wispHealAnimTimer -= dt;
        if (wispZapAnimTimer > 0f) wispZapAnimTimer -= dt;

        // Sparkle motes behind Pippin
        if (random.nextFloat() < 0.28f) {
            int sparkColor = isNightMode ? Color.parseColor("#38BDF8") : Color.parseColor("#86EFAC");
            float svx = (random.nextFloat() * 20f - 10f);
            float svy = (random.nextFloat() * 10f + 10f);
            wispSparkles.add(new WispSparkleParticle(wispX, wispY, svx, svy, sparkColor, 4f * scale));
        }

        // Update sparkle motes
        Iterator<WispSparkleParticle> sparkIter = wispSparkles.iterator();
        while (sparkIter.hasNext()) {
            WispSparkleParticle sp = sparkIter.next();
            sp.x += sp.vx * dt;
            sp.y += sp.vy * dt;
            sp.life += dt;
            if (sp.life >= sp.maxLife) {
                sparkIter.remove();
            }
        }

        // 1. Triage Emergency Heal Trigger (Hero HP <= 35%)
        if (heroCurrentHp > 0 && heroCurrentHp <= (int) (heroMaxHp * 0.35f) && wispHealCooldown <= 0f) {
            wispHealCooldown = 24.0f;
            wispHealAnimTimer = 0.8f;
            int healAmount = Math.max(35, (int) (heroMaxHp * 0.25f));
            heroCurrentHp = Math.min(heroMaxHp, heroCurrentHp + healAmount);
            if (audio != null) {
                audio.playWispHeal();
            }
            shockwaves.add(new ShockwaveRing(heroX, heroY - 15f * scale, Color.parseColor("#34D399")));
            spawnSparks(heroX, heroY - 20f * scale, 22, Color.parseColor("#6EE7B7"));
            addCombatText(heroX, heroY - 45f * scale, "🌿 PIPPIN'S HEAL! +" + healAmount, Color.parseColor("#34D399"), 44f);
            if (battleListener != null) {
                battleListener.onWispHealTriggered(healAmount);
                battleListener.onCombatLog("✨ Pippin cast Soothing Luminescence! (+" + healAmount + " HP)");
            }
        }

        // 2. Offensive Electric Zap Trigger (Every ~13.5s)
        if (currentEnemy != null && currentEnemy.currentHp > 0 && wispZapCooldown <= 0f && wispHealAnimTimer <= 0f) {
            float dist = Math.abs(enemyX - heroX);
            if (dist < 420f * scale) {
                wispZapCooldown = 13.5f;
                wispZapAnimTimer = 0.22f;
                wispZapTargetX = enemyX;
                wispZapTargetY = enemyY - 25f * scale;

                if (audio != null) {
                    audio.playWispZap();
                }

                int zapDmg = 25 + (heroWeaponTier * 5);
                drainEnemyPoise(28f);
                currentEnemy.currentHp = Math.max(0, currentEnemy.currentHp - zapDmg);
                enemyState = ActionState.HURT;
                enemyHurtTimer = 0.35f;
                enemyStunTimer = 0.55f;

                shockwaves.add(new ShockwaveRing(enemyX, enemyY - 20f * scale, Color.parseColor("#FBBF24")));
                spawnSparks(enemyX, enemyY - 20f * scale, 18, Color.parseColor("#FDE047"));
                addCombatText(enemyX, enemyY - 35f * scale, "⚡ PIPPIN ZAP! -" + zapDmg, Color.parseColor("#F59E0B"), 42f);

                if (battleListener != null) {
                    battleListener.onEnemyDamaged(currentEnemy.currentHp, currentEnemy.maxHp);
                    battleListener.onCombatLog("⚡ Pippin disrupted " + currentEnemy.name + " with Arc Flash! (-" + zapDmg + " HP)");
                }

                if (currentEnemy.currentHp <= 0) {
                    currentEnemy.currentHp = 0;
                    enemyState = ActionState.DEFEATED;
                    heroState = ActionState.VICTORY;
                    if (audio != null) {
                        audio.playVictory();
                        audio.playCoinPickup();
                    }
                    if (battleListener != null) {
                        battleListener.onMonsterDefeated();
                    }
                    spawnDroppedLoot(enemyX, enemyY, 6);
                }
            }
        }

        // 3. Companion Kinematics & Smooth Floating Lerp
        float targetX;
        float targetY;

        if (wispHealAnimTimer > 0f) {
            targetX = heroX;
            targetY = heroY - 22f * scale;
        } else if (wispZapAnimTimer > 0f) {
            targetX = heroX + (facingRight ? 25f : -25f) * scale;
            targetY = heroY - 50f * scale;
        } else {
            float followOffset = (facingRight ? -45f : 45f) * scale;
            targetX = heroX + followOffset;
            float floatBob = (float) Math.sin(wispHoverTimer * 3.6) * 10f * scale;
            targetY = heroY - (48f * scale) + floatBob;
        }

        wispX += (targetX - wispX) * Math.min(1.0f, dt * 6.5f);
        wispY += (targetY - wispY) * Math.min(1.0f, dt * 6.5f);
    }

    private void updateDroppedLoots(float dt) {
        Iterator<DroppedLoot> iter = droppedLoots.iterator();
        while (iter.hasNext()) {
            DroppedLoot loot = iter.next();
            loot.lifeTime += dt;
            loot.rotAngle += loot.rotSpeed * dt;

            float pullTargetX = heroX;
            float pullTargetY = heroY - 12f;
            float dx = pullTargetX - loot.x;
            float dy = pullTargetY - loot.y;
            float dist = (float) Math.hypot(dx, dy);

            // Pippin Magnetism: After 1 bounce or within 340px
            if (loot.bouncesRemaining <= 1 || dist < 340f) {
                loot.magnetized = true;
                if (dist > 1f) {
                    float accel = 850f;
                    loot.vx += (dx / dist) * accel * dt;
                    loot.vy += (dy / dist) * accel * dt;
                }
            } else {
                loot.vy += 850f * dt; // Gravity
                if (loot.y >= groundY) {
                    loot.y = groundY;
                    loot.vy = -loot.vy * 0.55f;
                    loot.vx *= 0.65f;
                    loot.bouncesRemaining--;
                }
            }

            loot.x += loot.vx * dt;
            loot.y += loot.vy * dt;

            // Collect when close to knight
            if (dist < 42f || loot.lifeTime > 8.0f) {
                loot.collected = true;
                if (audio != null) {
                    audio.playLootPickup();
                }
                int sparkCol = (loot.type == 0) ? Color.parseColor("#F59E0B") : ((loot.type == 1) ? Color.parseColor("#38BDF8") : Color.parseColor("#EC4899"));
                spawnSparks(loot.x, loot.y, 10, sparkCol);

                String lootLabel = (loot.type == 0) ? "+" + loot.value + " 🌰" : ((loot.type == 1) ? "+" + loot.value + " 💧" : "+" + loot.value + " 🫐");
                addCombatText(loot.x, loot.y - 15f, lootLabel, sparkCol, 34f);

                if (battleListener != null) {
                    battleListener.onLootCollected(loot.type, loot.value);
                }
                iter.remove();
            }
        }
    }

    public void spawnDroppedLoot(float originX, float originY, int count) {
        for (int i = 0; i < count; i++) {
            float vx = (random.nextFloat() * 260f - 130f);
            float vy = -220f - random.nextFloat() * 160f;
            int type;
            int value;
            float r = random.nextFloat();
            if (r < 0.55f) {
                type = 0; // Acorn
                value = 5 + random.nextInt(12);
            } else if (r < 0.88f) {
                type = 1; // Dewdrop
                value = 2 + random.nextInt(6);
            } else {
                type = 2; // Forest Berry
                value = 1;
            }
            droppedLoots.add(new DroppedLoot(originX, originY - 15f, vx, vy, type, value));
        }
    }

    private void drawDroppedLoot(Canvas canvas) {
        for (DroppedLoot loot : droppedLoots) {
            canvas.save();
            canvas.translate(loot.x, loot.y);
            canvas.rotate(loot.rotAngle);

            if (loot.magnetized) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(isNightMode ? Color.parseColor("#38BDF8") : Color.parseColor("#FEF08A"));
                paint.setAlpha(80);
                canvas.drawCircle(0, 0, 14f, paint);
                paint.setAlpha(255);
            }

            if (loot.type == 0) {
                // Golden Acorn
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.parseColor("#F59E0B"));
                RectF body = new RectF(-7f, -4f, 7f, 9f);
                canvas.drawOval(body, paint);

                paint.setColor(Color.parseColor("#78350F"));
                RectF cap = new RectF(-8f, -9f, 8f, -2f);
                canvas.drawOval(cap, paint);

                paint.setColor(Color.parseColor("#FEF3C7"));
                canvas.drawCircle(-2f, 2f, 2f, paint);
            } else if (loot.type == 1) {
                // Luminous Dewdrop
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.parseColor("#38BDF8"));
                Path drop = new Path();
                drop.moveTo(0, -9f);
                drop.quadTo(8f, 2f, 6f, 7f);
                drop.quadTo(0f, 10f, -6f, 7f);
                drop.quadTo(-8f, 2f, 0, -9f);
                drop.close();
                canvas.drawPath(drop, paint);

                paint.setColor(Color.WHITE);
                canvas.drawCircle(2f, 3f, 1.8f, paint);
            } else {
                // Forest Berry
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.parseColor("#EC4899"));
                canvas.drawCircle(0, 2f, 7.5f, paint);

                paint.setColor(Color.parseColor("#22C55E"));
                canvas.drawRect(-4f, -7f, 4f, -4f, paint);

                paint.setColor(Color.WHITE);
                canvas.drawCircle(-2f, 0f, 1.8f, paint);
            }

            canvas.restore();
        }
    }

    private void drawPippinWisp(Canvas canvas, float dt) {
        float scale = (getWidth() > 0) ? (getWidth() / 1080f) : 1.0f;
        canvas.save();
        canvas.translate(wispX, wispY);

        // 1. Draw trailing sparkles
        paint.setStyle(Paint.Style.FILL);
        for (WispSparkleParticle sp : wispSparkles) {
            float alphaPct = 1.0f - (sp.life / sp.maxLife);
            paint.setColor(sp.color);
            paint.setAlpha((int) (alphaPct * 200));
            canvas.drawCircle(sp.x - wispX, sp.y - wispY, sp.size * alphaPct, paint);
        }
        paint.setAlpha(255);

        // 2. Bioluminescent Glow Halo
        paint.setStyle(Paint.Style.FILL);
        int glowColor = (wispHealAnimTimer > 0f) ? Color.parseColor("#34D399") : (isNightMode ? Color.parseColor("#38BDF8") : Color.parseColor("#FDE047"));
        RadialGradient glowGrad = new RadialGradient(
                0, 0, 28f * scale,
                glowColor, Color.TRANSPARENT,
                Shader.TileMode.CLAMP
        );
        paint.setShader(glowGrad);
        paint.setAlpha(150);
        canvas.drawCircle(0, 0, 28f * scale, paint);
        paint.setShader(null);
        paint.setAlpha(255);

        // 3. Delicate Fluttering Fairy Wings
        float wingFlutter = (float) Math.cos(wispHoverTimer * 16.0) * 26f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setAlpha(170);

        canvas.save();
        canvas.rotate(-20f + wingFlutter, -5f * scale, -4f * scale);
        RectF leftWing = new RectF(-16f * scale, -12f * scale, -2f * scale, 2f * scale);
        canvas.drawOval(leftWing, paint);
        canvas.restore();

        canvas.save();
        canvas.rotate(20f - wingFlutter, 5f * scale, -4f * scale);
        RectF rightWing = new RectF(2f * scale, -12f * scale, 16f * scale, 2f * scale);
        canvas.drawOval(rightWing, paint);
        canvas.restore();

        // 4. Luminous Spherical Wisp Body
        paint.setColor(isNightMode ? Color.parseColor("#E0F2FE") : Color.parseColor("#FEF9C3"));
        canvas.drawCircle(0, 0, 9f * scale, paint);

        paint.setColor(glowColor);
        canvas.drawCircle(0, 0, 6f * scale, paint);

        // 5. Expressive Eyes & Cheeks
        boolean isBlinking = (wispBlinkTimer < 0.14f);
        paint.setColor(Color.parseColor("#0F172A"));
        if (isBlinking) {
            paint.setStrokeWidth(2f * scale);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(-4.5f * scale, 0, -1.5f * scale, 0, paint);
            canvas.drawLine(1.5f * scale, 0, 4.5f * scale, 0, paint);
            paint.setStyle(Paint.Style.FILL);
        } else {
            canvas.drawCircle(-3f * scale, -1f * scale, 1.8f * scale, paint);
            canvas.drawCircle(3f * scale, -1f * scale, 1.8f * scale, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(-2.4f * scale, -1.6f * scale, 0.7f * scale, paint);
            canvas.drawCircle(3.6f * scale, -1.6f * scale, 0.7f * scale, paint);
        }

        // Rosy blush cheeks
        paint.setColor(Color.parseColor("#F472B6"));
        paint.setAlpha(180);
        canvas.drawCircle(-5.2f * scale, 2.2f * scale, 1.4f * scale, paint);
        canvas.drawCircle(5.2f * scale, 2.2f * scale, 1.4f * scale, paint);
        paint.setAlpha(255);

        canvas.restore();
    }

    private void drawPippinVFX(Canvas canvas, float dt) {
        if (wispZapAnimTimer > 0f) {
            float alpha = Math.min(1.0f, wispZapAnimTimer / 0.22f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);

            paint.setColor(Color.parseColor("#F59E0B"));
            paint.setStrokeWidth(6.5f);
            paint.setAlpha((int) (alpha * 180));
            drawJaggedLightning(canvas, wispX, wispY, wispZapTargetX, wispZapTargetY);

            paint.setColor(Color.parseColor("#FEF3C7"));
            paint.setStrokeWidth(2.5f);
            paint.setAlpha((int) (alpha * 255));
            drawJaggedLightning(canvas, wispX, wispY, wispZapTargetX, wispZapTargetY);
            paint.setAlpha(255);
        }
    }

    private void drawJaggedLightning(Canvas canvas, float x1, float y1, float x2, float y2) {
        Path path = new Path();
        path.moveTo(x1, y1);
        int steps = 5;
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            float px = x1 + (x2 - x1) * t;
            float py = y1 + (y2 - y1) * t;
            float perpX = -(y2 - y1) * 0.08f * (float) Math.sin(i * 3.7 + wispHoverTimer * 20.0);
            float perpY = (x2 - x1) * 0.08f * (float) Math.cos(i * 2.9 + wispHoverTimer * 20.0);
            path.lineTo(px + perpX, py + perpY);
        }
        path.lineTo(x2, y2);
        canvas.drawPath(path, paint);
    }

    public static class DroppedLoot {
        public float x;
        public float y;
        public float vx;
        public float vy;
        public int type; // 0 = Acorn, 1 = Dewdrop, 2 = Berry
        public int value;
        public int bouncesRemaining = 2;
        public float lifeTime = 0f;
        public float rotAngle = 0f;
        public float rotSpeed;
        public boolean magnetized = false;
        public boolean collected = false;

        public DroppedLoot(float x, float y, float vx, float vy, int type, int value) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.type = type;
            this.value = value;
            this.rotSpeed = (new Random().nextFloat() * 360f - 180f);
        }
    }

    public static class WispSparkleParticle {
        public float x;
        public float y;
        public float vx;
        public float vy;
        public float life = 0f;
        public float maxLife = 0.45f;
        public int color;
        public float size;

        public WispSparkleParticle(float x, float y, float vx, float vy, int color, float size) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.color = color;
            this.size = size;
        }
    }
}


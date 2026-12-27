package com.kimrosil.sproutknightrpg;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;

import java.util.Random;

/**
 * Pure Java Procedural Audio Synthesizer for SproutKnight.
 * Uses native Android AudioTrack to generate weapon slashes, shield blocks,
 * magic chimes, gold jingles, anvil strikes, and victory fanfares without external audio files.
 */
public class ProceduralRpgAudio {

    private static final String TAG = "ProceduralRpgAudio";
    private static final int SAMPLE_RATE = 22050;

    private boolean isMuted = false;
    private final Random random = new Random();
    private HandlerThread audioThread;
    private Handler audioHandler;

    public ProceduralRpgAudio() {
        try {
            audioThread = new HandlerThread("SproutRpgAudioWorker");
            audioThread.start();
            audioHandler = new Handler(audioThread.getLooper());
        } catch (Exception e) {
            Log.e(TAG, "Failed to start audio worker thread", e);
        }
    }

    public void setMuted(boolean muted) {
        this.isMuted = muted;
    }

    public boolean isMuted() {
        return isMuted;
    }

    public void toggleMute() {
        this.isMuted = !this.isMuted;
    }

    /**
     * Sword slash sound effect: fast frequency sweep with a crisp blade air woosh.
     */
    public void playSlash() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.14f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                float startFreq = 680f + random.nextFloat() * 80f;
                float endFreq = 160f;

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float freq = startFreq + (endFreq - startFreq) * (t / duration);
                    float envelope = (float) Math.exp(-18.0 * t);
                    float noise = (random.nextFloat() * 2f - 1f) * 0.45f;
                    float tone = (float) Math.sin(2.0 * Math.PI * freq * t) * 0.55f;

                    buffer[i] = (short) ((tone + noise) * envelope * 24000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Shield block sound effect: solid wooden/metallic thud with low resonance.
     */
    public void playShieldBlock() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.18f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                float freq = 140f;
                float ringFreq = 420f;

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float envelope = (float) Math.exp(-22.0 * t);
                    float tone = (float) (Math.sin(2.0 * Math.PI * freq * t) * 0.7f +
                            Math.sin(2.0 * Math.PI * ringFreq * t) * 0.3f);
                    float noise = (t < 0.02f) ? (random.nextFloat() * 2f - 1f) * 0.4f : 0f;

                    buffer[i] = (short) ((tone + noise) * envelope * 26000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Magic spell cast: ascending three-tone crystalline chime arpeggio.
     */
    public void playMagicCast() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float[] notes = {523.25f, 659.25f, 783.99f, 1046.50f}; // C5, E5, G5, C6
                float noteDuration = 0.08f;
                int totalSamples = (int) (SAMPLE_RATE * noteDuration * notes.length);
                short[] buffer = new short[totalSamples];

                for (int n = 0; n < notes.length; n++) {
                    float freq = notes[n];
                    int startIdx = (int) (n * noteDuration * SAMPLE_RATE);
                    int noteSamples = (int) (noteDuration * SAMPLE_RATE);

                    for (int i = 0; i < noteSamples; i++) {
                        float t = (float) i / SAMPLE_RATE;
                        float envelope = (float) Math.exp(-8.0 * t);
                        float sample = (float) Math.sin(2.0 * Math.PI * freq * t);
                        buffer[startIdx + i] = (short) (sample * envelope * 22000);
                    }
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Anvil hammer strike: resonant bright iron strike with high harmonic ringing.
     */
    public void playAnvilStrike() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.35f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                float fundamental = 587.33f; // D5
                float ring1 = fundamental * 2.76f;
                float ring2 = fundamental * 5.40f;

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float envelope = (float) Math.exp(-12.0 * t);
                    float strike = (float) (Math.sin(2.0 * Math.PI * fundamental * t) * 0.5f +
                            Math.sin(2.0 * Math.PI * ring1 * t) * 0.3f +
                            Math.sin(2.0 * Math.PI * ring2 * t) * 0.2f);
                    float noise = (t < 0.015f) ? (random.nextFloat() * 2f - 1f) * 0.5f : 0f;

                    buffer[i] = (short) ((strike + noise) * envelope * 25000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Gold acorn coin pickup: twin high bright bells.
     */
    public void playCoinPickup() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float[] notes = {987.77f, 1318.51f}; // B5 -> E6
                float noteDuration = 0.07f;
                int totalSamples = (int) (SAMPLE_RATE * noteDuration * notes.length);
                short[] buffer = new short[totalSamples];

                for (int n = 0; n < notes.length; n++) {
                    float freq = notes[n];
                    int startIdx = (int) (n * noteDuration * SAMPLE_RATE);
                    int noteSamples = (int) (noteDuration * SAMPLE_RATE);

                    for (int i = 0; i < noteSamples; i++) {
                        float t = (float) i / SAMPLE_RATE;
                        float envelope = (float) Math.exp(-14.0 * t);
                        float sample = (float) Math.sin(2.0 * Math.PI * freq * t);
                        buffer[startIdx + i] = (short) (sample * envelope * 22000);
                    }
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Victory fanfare: triumphant brassy major progression.
     */
    public void playVictory() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float[] notes = {523.25f, 659.25f, 783.99f, 1046.50f, 1318.51f};
                float noteDuration = 0.10f;
                int totalSamples = (int) (SAMPLE_RATE * noteDuration * notes.length);
                short[] buffer = new short[totalSamples];

                for (int n = 0; n < notes.length; n++) {
                    float freq = notes[n];
                    int startIdx = (int) (n * noteDuration * SAMPLE_RATE);
                    int noteSamples = (int) (noteDuration * SAMPLE_RATE);

                    for (int i = 0; i < noteSamples; i++) {
                        float t = (float) i / SAMPLE_RATE;
                        float envelope = (n == notes.length - 1) ? (float) Math.exp(-4.0 * t) : (float) Math.exp(-8.0 * t);
                        float sample = (float) Math.sin(2.0 * Math.PI * freq * t);
                        buffer[startIdx + i] = (short) (sample * envelope * 23000);
                    }
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Potion drink: delicate bubbling chime.
     */
    public void playPotionDrink() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.22f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float freq = 340f + (float) Math.sin(t * 40f) * 120f;
                    float envelope = (float) Math.exp(-6.0 * t);
                    buffer[i] = (short) (Math.sin(2.0 * Math.PI * freq * t) * envelope * 20000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Evasive dodge roll: quick airy whoosh sound effect.
     */
    public void playDodgeWhoosh() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.16f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float envelope = (float) (Math.sin(Math.PI * (t / duration))); // smooth arc
                    float noise = (random.nextFloat() * 2f - 1f);
                    float filterFreq = 400f + 800f * (1f - (t / duration));
                    float sweep = (float) Math.sin(2.0 * Math.PI * filterFreq * t);
                    buffer[i] = (short) ((noise * 0.7f + sweep * 0.3f) * envelope * 22000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Perfect parry sound effect: crystal-clear high resonant metallic clang / bell.
     */
    public void playParry() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.30f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                float fundamental = 1174.66f; // D6
                float overtone1 = 2349.32f;   // D7
                float overtone2 = 3520.00f;   // A7

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float envFast = (float) Math.exp(-24.0 * t);
                    float envSlow = (float) Math.exp(-9.0 * t);
                    float tone = (float) (Math.sin(2.0 * Math.PI * fundamental * t) * 0.55f * envSlow +
                            Math.sin(2.0 * Math.PI * overtone1 * t) * 0.35f * envSlow +
                            Math.sin(2.0 * Math.PI * overtone2 * t) * 0.20f * envFast);
                    float initialClang = (t < 0.012f) ? (random.nextFloat() * 2f - 1f) * 0.6f : 0f;

                    buffer[i] = (short) ((tone + initialClang) * 28000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Heavy hit / combo finisher impact: deep thud with bass resonance and crunch.
     */
    public void playHeavyHit() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.25f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float freq = 120f * (float) Math.exp(-15.0 * t) + 45f;
                    float envelope = (float) Math.exp(-12.0 * t);
                    float tone = (float) Math.sin(2.0 * Math.PI * freq * t);
                    float crunch = (t < 0.04f) ? (random.nextFloat() * 2f - 1f) * 0.65f : 0f;

                    buffer[i] = (short) ((tone * 0.7f + crunch) * envelope * 29000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * MOBA Ultimate Cast: Rising harmonic sweep followed by an explosive celestial solar boom.
     */
    public void playUltimateCast() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.38f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    // Rising sweep into resonant bell boom
                    float sweepFreq = 160f + 640f * (t / duration);
                    float env = (t < 0.12f) ? (t / 0.12f) : (float) Math.exp(-8.0 * (t - 0.12f));
                    float fundamental = (float) Math.sin(2.0 * Math.PI * sweepFreq * t);
                    float harmonic = 0.5f * (float) Math.sin(4.0 * Math.PI * sweepFreq * t);
                    float boom = (t > 0.10f) ? 0.7f * (float) Math.sin(2.0 * Math.PI * 65f * (t - 0.10f)) : 0f;
                    float noise = (t > 0.10f && t < 0.18f) ? (random.nextFloat() * 2f - 1f) * 0.4f : 0f;

                    buffer[i] = (short) ((fundamental + harmonic + boom + noise) * env * 28000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Boss Ground Slam: Deep sub-bass shockwave rumble.
     */
    public void playGroundSlam() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.28f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float freq = 85f * (float) Math.exp(-9.0 * t) + 32f;
                    float env = (float) Math.exp(-7.5 * t);
                    float tone = (float) Math.sin(2.0 * Math.PI * freq * t);
                    float rumble = (random.nextFloat() * 2f - 1f) * 0.5f;

                    buffer[i] = (short) ((tone * 0.75f + rumble * 0.35f) * env * 30000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Boss Thorn Deflection: Crisp metallic/crystal reflect ping on successful parry.
     */
    public void playReflectDing() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.18f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float env = (float) Math.exp(-22.0 * t);
                    float tone1 = (float) Math.sin(2.0 * Math.PI * 1760.0 * t);
                    float tone2 = 0.45f * (float) Math.sin(2.0 * Math.PI * 2640.0 * t);

                    buffer[i] = (short) ((tone1 + tone2) * env * 27000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Aerial Dive Slam: Heavy bass impact and crater shockwave burst.
     */
    public void playDiveSlam() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.28f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                float startFreq = 420f;
                float endFreq = 45f;

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float freq = startFreq + (endFreq - startFreq) * (t / duration);
                    float env = (float) Math.exp(-12.0 * t);
                    float subBass = (float) Math.sin(2.0 * Math.PI * 55.0 * t) * 0.5f;
                    float sweep = (float) Math.sin(2.0 * Math.PI * freq * t) * 0.4f;
                    float rumble = (random.nextFloat() * 2f - 1f) * 0.35f;

                    buffer[i] = (short) ((subBass + sweep + rumble) * env * 29000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Poise Break: Armor/crystal shattering snap indicating enemy staggered state.
     */
    public void playPoiseBreak() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.32f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float env = (float) Math.exp(-15.0 * t);
                    // Dissonant sharp chime shatter
                    float tone1 = (float) Math.sin(2.0 * Math.PI * 1200.0 * t) * 0.4f;
                    float tone2 = (float) Math.sin(2.0 * Math.PI * 1580.0 * t) * 0.35f;
                    float tone3 = (float) Math.sin(2.0 * Math.PI * 2340.0 * t) * 0.25f;
                    float glass = (t < 0.04f) ? (random.nextFloat() * 2f - 1f) * 0.6f : 0f;

                    buffer[i] = (short) ((tone1 + tone2 + tone3 + glass) * env * 28000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Perfect Dodge ("Witch Time"): Ethereal pitch-shifting time-dilation warp chime.
     */
    public void playPerfectDodge() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.35f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float env = (float) Math.exp(-8.0 * t);
                    // Ascending resonant sine pulse with harmonic overtone
                    float freq = 520f + (float) Math.sin(t * 18.0) * 180f;
                    float tone = (float) Math.sin(2.0 * Math.PI * freq * t);
                    float chorus = (float) Math.sin(2.0 * Math.PI * (freq * 1.5f) * t) * 0.35f;

                    buffer[i] = (short) ((tone + chorus) * env * 24000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Backstab Critical: Sharp critical puncture chord with high tactile presence.
     */
    public void playBackstab() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.22f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float env = (float) Math.exp(-18.0 * t);
                    float tone1 = (float) Math.sin(2.0 * Math.PI * 980.0 * t) * 0.6f;
                    float tone2 = (float) Math.sin(2.0 * Math.PI * 1470.0 * t) * 0.4f;
                    float crack = (t < 0.015f) ? (random.nextFloat() * 2f - 1f) * 0.7f : 0f;

                    buffer[i] = (short) ((tone1 + tone2 + crack) * env * 28000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Pippin's playful chirp: Dual-tone ascending bell chime.
     */
    public void playWispChirp() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.16f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float freq = (t < 0.08f) ? 880f : 1320f;
                    float env = (t < 0.08f) ? (float) Math.exp(-22.0 * t) : (float) Math.exp(-22.0 * (t - 0.08f));
                    float tone = (float) Math.sin(2.0 * Math.PI * freq * t);
                    buffer[i] = (short) (tone * env * 22000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Pippin's Healing Aura: Warm tripartite celestial chord (C5 + E5 + G5) with gentle decay.
     */
    public void playWispHeal() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.38f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float env = (float) Math.exp(-6.5 * t);
                    float tone1 = (float) Math.sin(2.0 * Math.PI * 523.25 * t) * 0.4f;
                    float tone2 = (float) Math.sin(2.0 * Math.PI * 659.25 * t) * 0.35f;
                    float tone3 = (float) Math.sin(2.0 * Math.PI * 783.99 * t) * 0.25f;
                    float shimmer = (float) Math.sin(2.0 * Math.PI * 1046.5 * t) * 0.15f * (float) Math.sin(2.0 * Math.PI * 8.0 * t);

                    buffer[i] = (short) ((tone1 + tone2 + tone3 + shimmer) * env * 26000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Pippin's Electric Spark Zap: High frequency electrostatic burst with quick crackle.
     */
    public void playWispZap() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.15f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float env = (float) Math.exp(-24.0 * t);
                    float freq = 1200f + (float) Math.sin(2.0 * Math.PI * 80.0 * t) * 400f;
                    float tone = (float) Math.sin(2.0 * Math.PI * freq * t) * 0.6f;
                    float crackle = (random.nextFloat() * 2f - 1f) * 0.4f;

                    buffer[i] = (short) ((tone + crackle) * env * 27000);
                }
                playPcm(buffer);
            }
        });
    }

    /**
     * Pippin Loot Magnet Pickup: Crisp sparkling glass chime ping.
     */
    public void playLootPickup() {
        if (isMuted || audioHandler == null) return;
        audioHandler.post(new Runnable() {
            @Override
            public void run() {
                float duration = 0.12f;
                int numSamples = (int) (SAMPLE_RATE * duration);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    float t = (float) i / SAMPLE_RATE;
                    float env = (float) Math.exp(-32.0 * t);
                    float freq = 1046.5f + (t * 2200f);
                    float tone = (float) Math.sin(2.0 * Math.PI * freq * t);

                    buffer[i] = (short) (tone * env * 24000);
                }
                playPcm(buffer);
            }
        });
    }

    private void playPcm(short[] pcm) {
        AudioTrack track = null;
        try {
            track = new AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    pcm.length * 2,
                    AudioTrack.MODE_STATIC
            );
            if (track.getState() == AudioTrack.STATE_INITIALIZED) {
                track.write(pcm, 0, pcm.length);
                track.play();
                int sleepMs = (pcm.length * 1000) / SAMPLE_RATE + 15;
                try {
                    Thread.sleep(sleepMs);
                } catch (InterruptedException ignored) {}
            }
        } catch (Exception e) {
            Log.e(TAG, "Audio playback error", e);
        } finally {
            if (track != null) {
                try {
                    track.stop();
                    track.release();
                } catch (Exception ignored) {}
            }
        }
    }

    public void release() {
        if (audioThread != null) {
            audioThread.quitSafely();
            audioThread = null;
            audioHandler = null;
        }
    }
}

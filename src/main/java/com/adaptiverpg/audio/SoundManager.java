package com.adaptiverpg.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.awt.GraphicsEnvironment;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight procedural 8-bit chiptune sound synthesizer using JDK javax.sound.sampled.
 * Runs asynchronously on a single daemon thread and degrades silently when audio hardware
 * is unavailable or headless.
 */
public final class SoundManager {

    private static final float SAMPLE_RATE = 22050f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    private final AtomicBoolean enabled;
    private final ExecutorService executor;
    private final java.util.Random random = new java.util.Random();
    /** Pitch multiplier of the effect being played (only touched by the synth thread). */
    private static double pitch = 1.0;

    public SoundManager(boolean initiallyEnabled) {
        boolean canPlay = initiallyEnabled && !GraphicsEnvironment.isHeadless();
        this.enabled = new AtomicBoolean(canPlay);
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "rpg-sound-synth");
            t.setDaemon(true);
            return t;
        });
    }

    public boolean isEnabled() {
        return enabled.get();
    }

    public void setEnabled(boolean value) {
        enabled.set(value);
    }

    public boolean toggle() {
        boolean next = !enabled.get();
        enabled.set(next);
        if (next) {
            playMenuSelect();
        }
        return next;
    }

    public void playMenuSelect() {
        playAsync(() -> {
            playTone(587.33, 45, 0.20, Wave.SQUARE);
            playTone(880.00, 55, 0.18, Wave.SQUARE);
        });
    }

    public void playStep() {
        playAsync(() -> playTone(165.0, 28, 0.08, Wave.TRIANGLE));
    }

    public void playEncounter() {
        playAsync(() -> {
            double[] notes = new double[][]{
                {329.63, 392.00, 493.88, 659.25, 783.99},
                {783.99, 622.25, 783.99, 622.25, 932.33},
                {220.00, 261.63, 311.13, 369.99, 440.00}
            }[random.nextInt(3)];
            for (double f : notes) {
                playTone(f, 55, 0.22, Wave.SQUARE);
            }
        });
    }

    public void playSlash(boolean critical) {
        playAsync(() -> {
            if (critical) {
                playSweep(900, 260, 70, 0.28, Wave.NOISE);
                playTone(1046.50, 65, 0.25, Wave.SQUARE);
                playTone(1318.51, 95, 0.25, Wave.SQUARE);
            } else {
                playSweep(680, 220, 65, 0.22, Wave.NOISE);
                playTone(440.0, 55, 0.18, Wave.SQUARE);
            }
        });
    }

    public void playFireball() {
        playAsync(() -> {
            playSweep(320, 980, 110, 0.20, Wave.SQUARE);
            playSweep(240, 75, 160, 0.28, Wave.NOISE);
        });
    }

    public void playShield() {
        playAsync(() -> {
            playTone(392.00, 65, 0.18, Wave.TRIANGLE);
            playTone(523.25, 95, 0.20, Wave.TRIANGLE);
        });
    }

    public void playParry() {
        playAsync(() -> {
            playTone(1174.66, 45, 0.26, Wave.SQUARE);
            playTone(1567.98, 90, 0.24, Wave.SQUARE);
        });
    }

    public void playStrikeStageHit(int stageIndex, boolean matchedYellow) {
        playAsync(() -> {
            if (matchedYellow) {
                double[] scale = {523.25, 659.25, 783.99, 1046.50};
                double freq = scale[Math.min(scale.length - 1, Math.max(0, stageIndex))];
                playTone(freq, 55, 0.22, Wave.SQUARE);
            } else {
                playTone(196.00, 45, 0.14, Wave.TRIANGLE);
            }
        });
    }

    public void playEnemyHit() {
        playAsync(() -> {
            playSweep(210, 90, 90, 0.25, Wave.SQUARE);
            playSweep(180, 70, 80, 0.22, Wave.NOISE);
        });
    }

    public void playHeal() {
        playAsync(() -> {
            double[] notes = {523.25, 659.25, 783.99, 1046.50};
            for (double f : notes) {
                playTone(f, 65, 0.18, Wave.TRIANGLE);
            }
        });
    }

    public void playLevelUp() {
        playAsync(() -> {
            double[] notes = {523.25, 659.25, 783.99, 1046.50, 1318.51};
            int[] dur = {70, 70, 70, 90, 180};
            for (int i = 0; i < notes.length; i++) {
                playTone(notes[i], dur[i], 0.22, Wave.SQUARE);
            }
        });
    }

    public void playVictory() {
        playAsync(() -> {
            int pick = random.nextInt(3);
            double[] notes = new double[][]{
                {523.25, 523.25, 523.25, 659.25, 783.99, 1046.50},
                {392.00, 523.25, 659.25, 783.99, 659.25, 1046.50},
                {659.25, 587.33, 659.25, 880.00, 987.77, 1318.51}
            }[pick];
            int[] dur = new int[][]{{80, 80, 80, 120, 100, 220}, {70, 70, 70, 130, 80, 240},
                {90, 70, 90, 110, 110, 250}}[pick];
            for (int i = 0; i < notes.length; i++) {
                playTone(notes[i], dur[i], 0.22, Wave.SQUARE);
            }
        });
    }

    public void playGameOver() {
        playAsync(() -> {
            double[] notes = {392.00, 349.23, 329.63, 261.63};
            int[] dur = {140, 140, 140, 280};
            for (int i = 0; i < notes.length; i++) {
                playTone(notes[i], dur[i], 0.20, Wave.TRIANGLE);
            }
        });
    }

    private void playAsync(Runnable job) {
        if (!enabled.get()) {
            return;
        }
        executor.submit(() -> {
            if (!enabled.get()) {
                return;
            }
            try {
                // Nada tiap efek sedikit berbeda supaya tidak monoton.
                pitch = Math.pow(2.0, (random.nextInt(7) - 3) / 12.0);
                job.run();
            } catch (Throwable ignored) {
                // Never disrupt gameplay if audio subsystem fails.
            }
        });
    }

    private enum Wave {
        SQUARE,
        TRIANGLE,
        NOISE
    }

    private static void playTone(double freqHz, int durationMs, double volume, Wave wave) {
        playSweep(freqHz, freqHz, durationMs, volume, wave);
    }

    private static void playSweep(double startHz, double endHz, int durationMs, double volume, Wave wave) {
        startHz *= pitch;
        endHz *= pitch;
        int samples = (int) ((durationMs / 1000.0) * SAMPLE_RATE);
        if (samples <= 0) {
            return;
        }
        byte[] pcm = new byte[samples * 2];
        double phase = 0.0;
        long noiseSeed = 0x5DEECE66DL;

        for (int i = 0; i < samples; i++) {
            double t = (double) i / samples;
            double freq = startHz + (endHz - startHz) * t;
            double env = Math.min(1.0, (1.0 - t) * 1.4) * Math.min(1.0, t * 20.0);

            double sample;
            switch (wave) {
                case SQUARE -> sample = Math.sin(phase) >= 0 ? 1.0 : -1.0;
                case TRIANGLE -> {
                    double frac = (phase / (2.0 * Math.PI)) % 1.0;
                    sample = 4.0 * Math.abs(frac - 0.5) - 1.0;
                }
                case NOISE -> {
                    noiseSeed = (noiseSeed * 0x5DEECE66DL + 0xBL) & ((1L << 48) - 1);
                    sample = ((noiseSeed >>> 16) / (double) (1L << 31)) - 1.0;
                }
                default -> sample = 0.0;
            }

            short val = (short) (sample * volume * env * 32767.0);
            pcm[i * 2] = (byte) (val & 0xFF);
            pcm[i * 2 + 1] = (byte) ((val >> 8) & 0xFF);

            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
        }

        try (SourceDataLine line = AudioSystem.getSourceDataLine(FORMAT)) {
            line.open(FORMAT, pcm.length);
            line.start();
            line.write(pcm, 0, pcm.length);
            line.drain();
        } catch (LineUnavailableException | SecurityException | IllegalArgumentException ignored) {
            // Audio line unavailable on this system.
        }
    }
}

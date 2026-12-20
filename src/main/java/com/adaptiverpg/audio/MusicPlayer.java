package com.adaptiverpg.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;

/**
 * Looping procedural background music on its own daemon thread. Follows the sound
 * effects switch and stays silent when no audio device is available.
 */
public final class MusicPlayer implements AutoCloseable {

    public enum Track { MENU, DESERT, ICE, VOLCANO, BATTLE, BOSS_DESERT, BOSS_ICE, BOSS_VOLCANO }

    private static final int RATE = 22050;
    private static final int CHUNK = 1024;

    private final BooleanSupplier enabled;
    private static final int VARIANTS = 4;
    private final Map<Track, short[][]> loops = new EnumMap<>(Track.class);
    private volatile Track track;
    private volatile boolean running = true;
    private Thread thread;

    public MusicPlayer(BooleanSupplier enabled) {
        this.enabled = enabled;
    }

    /** Selects the track to loop; null means silence. Cheap to call every frame. */
    public void play(Track next) {
        this.track = next;
        if (thread == null && running && next != null && enabled.getAsBoolean()) {
            thread = new Thread(this::stream, "rpg-music");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private void stream() {
        AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, CHUNK * 8);
            line.start();
            byte[] out = new byte[CHUNK * 2];
            Track current = null;
            int position = 0;
            int variant = 0;
            Random picker = new Random();
            while (running) {
                Track wanted = track;
                if (wanted == null || !enabled.getAsBoolean()) {
                    Thread.sleep(60L);
                    continue;
                }
                if (wanted != current) {
                    current = wanted;
                    position = 0;
                    variant = picker.nextInt(VARIANTS);
                }
                short[][] set = loops.computeIfAbsent(current, t -> new short[VARIANTS][]);
                if (set[variant] == null) {
                    set[variant] = compose(current, variant);
                }
                short[] loop = set[variant];
                for (int i = 0; i < CHUNK; i++) {
                    short v = loop[position];
                    if (++position >= loop.length) {
                        // Satu putaran selesai: ganti ke variasi lain (dipakai mulai chunk berikutnya).
                        position = 0;
                        variant = (variant + 1 + picker.nextInt(VARIANTS - 1)) % VARIANTS;
                        if (set[variant] == null) {
                            set[variant] = compose(current, variant);
                        }
                        loop = set[variant];
                    }
                    out[i * 2] = (byte) v;
                    out[i * 2 + 1] = (byte) (v >> 8);
                }
                line.write(out, 0, out.length);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {
            // Music is optional; never disrupt the game.
        }
    }

    @Override
    public void close() {
        running = false;
        if (thread != null) {
            try {
                thread.join(400L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Builds one seamless 8-bar loop. Notes are semitones relative to A2 (110 Hz). */
    static short[] compose(Track track) {
        return compose(track, 0);
    }

    /** Variant 0 is the original tune; the others change key, tempo, chords and melody. */
    static short[] compose(Track track, int variant) {
        int bpm = switch (track) {
            case MENU -> 84;
            case DESERT -> 104;
            case ICE -> 70;
            case VOLCANO -> 120;
            case BATTLE -> 138;
            case BOSS_DESERT -> 144;
            case BOSS_ICE -> 132;
            case BOSS_VOLCANO -> 168;
        };
        int[] roots = switch (track) {
            case MENU -> new int[]{0, -4, 3, -2, 0, -4, -7, -5};
            case DESERT -> new int[]{-5, -4, -5, -4, 0, -2, -4, -5};
            case ICE -> new int[]{3, -2, 0, -4, 3, 5, -4, -2};
            case VOLCANO -> new int[]{-7, -7, -6, -7, -4, -5, -6, -7};
            case BATTLE -> new int[]{0, 0, -4, -4, -2, -2, -5, -5};
            case BOSS_DESERT -> new int[]{-5, -4, -5, -2, -5, -4, 1, -4};
            case BOSS_ICE -> new int[]{0, -4, -7, -5, 0, 3, -2, -5};
            case BOSS_VOLCANO -> new int[]{-7, -6, -7, -4, -7, -6, -1, -2};
        };
        int key = new int[]{0, 3, -2, 5}[variant];
        bpm = bpm * new int[]{100, 108, 92, 116}[variant] / 100;
        if (variant > 0) {
            int[] original = roots.clone();
            for (int i = 0; i < roots.length; i++) {
                roots[i] = original[(i + variant * 2) % original.length];
            }
        }
        // Eighth-note melody per two bars; -99 is a rest.
        int r = -99;
        int[][] melody = switch (track) {
            case MENU -> new int[][]{{12, r, 19, r, 15, r, r, r, 8, r, 15, r, 12, r, r, r}, {15, r, 22, r, 19, r, r, r, 14, r, 17, r, 10, r, r, r}};
            case DESERT -> new int[][]{{7, 8, 11, r, 12, 11, 8, 7, r, r, 8, 7, 5, r, 7, r}, {12, r, 13, 16, 17, r, 16, 13, 12, r, 11, 8, 7, r, r, r}};
            case ICE -> new int[][]{{27, r, r, 22, r, r, 19, r, 24, r, r, r, 22, r, r, r}, {31, r, r, 27, r, r, 26, r, 22, r, r, r, r, r, r, r}};
            case VOLCANO -> new int[][]{{5, r, 5, 6, r, 5, r, r, 8, r, 6, 5, r, r, 3, r}, {12, r, 11, r, 8, r, 6, r, 5, 6, 5, r, r, r, r, r}};
            case BATTLE -> new int[][]{{12, 12, r, 15, r, 12, 17, r, 15, r, 14, r, 12, r, 10, r}, {8, 8, r, 12, r, 15, r, 17, 19, r, 17, r, 15, r, 14, r}};
            case BOSS_DESERT -> new int[][]{{7, r, 8, 7, r, 7, 13, r, 12, r, 8, 7, r, 5, 7, r}, {19, r, 20, 19, r, 17, 15, r, 14, 13, r, 14, 7, r, r, r}};
            case BOSS_ICE -> new int[][]{{24, 19, 24, r, 22, 19, 22, r, 20, 15, 20, r, 19, r, r, r}, {27, 24, 27, r, 26, 22, 26, r, 24, r, 22, r, 19, r, r, r}};
            case BOSS_VOLCANO -> new int[][]{{5, 5, 6, 5, 11, 5, 6, 5, 12, 5, 11, 5, 8, 6, 5, r}, {17, 18, 17, r, 15, 17, 12, r, 17, 18, 20, 18, 17, 15, 12, r}};
        };
        if (variant > 0) {
            // Melodi baru: acak dari nada pentatonik minor, dengan jeda.
            Random tune = new Random(track.ordinal() * 31L + variant);
            int[] scale = {0, 3, 5, 7, 10, 12, 15, 17};
            int base = track == Track.ICE || track == Track.BOSS_ICE ? 12 : 0;
            for (int[] line : melody) {
                int at = tune.nextInt(4) + 1;
                for (int i = 0; i < line.length; i++) {
                    at = Math.max(0, Math.min(scale.length - 1, at + tune.nextInt(5) - 2));
                    line[i] = tune.nextInt(10) < 4 ? r : base + scale[at];
                }
            }
        }
        boolean fighting = track.ordinal() >= Track.BATTLE.ordinal();

        int eighth = RATE * 60 / bpm / 2;
        double[] mix = new double[eighth * 8 * roots.length];
        Random noise = new Random(track.ordinal() + 7L);

        for (int bar = 0; bar < roots.length; bar++) {
            int root = roots[bar] + key;
            boolean minor = roots[bar] == 0 || roots[bar] == -5 || roots[bar] == -7;
            int[] chord = {0, minor ? 3 : 4, 7, 12};
            for (int step = 0; step < 8; step++) {
                int at = (bar * 8 + step) * eighth;
                if (fighting) {
                    tone(mix, at, eighth * 9 / 10, root - 12 + (step % 4 == 3 ? 12 : 0), 0.20, false, 2.0);
                    tone(mix, at, eighth / 2, root + 12 + chord[step % 3], 0.035, true, 3.0);
                    if (step % 4 == 0) kick(mix, at);
                    if (step % 4 == 2) hit(mix, at, eighth * 3 / 4, 0.14, noise);
                    hit(mix, at, eighth / 6, 0.05, noise);
                } else {
                    // harp-like arpeggio up and down the chord
                    int[] order = new int[][]{{0, 2, 3, 2, 1, 2, 3, 2}, {0, 1, 2, 3, 2, 1, 0, 2},
                        {3, 2, 1, 0, 1, 2, 3, 1}, {0, 2, 1, 3, 0, 2, 1, 3}}[variant];
                    tone(mix, at, eighth * 2, root + 12 + chord[order[step]], 0.075, false, 5.0);
                    if (step == 0) {
                        tone(mix, at, eighth * 8, root - 12, 0.17, false, 0.7);
                        tone(mix, at, eighth * 8, root - 5, 0.07, false, 0.7);
                    }
                    if ((track == Track.DESERT || track == Track.VOLCANO) && step % 2 == 0) kick(mix, at);
                }
                int note = melody[(bar / 2) % melody.length][(bar % 2) * 8 + step];
                if (note != r) {
                    tone(mix, at, eighth * (fighting ? 1 : 3), note + 12 + key, fighting ? 0.09 : 0.07, true, fighting ? 2.0 : 3.0);
                }
            }
            // sparkle accents in the quiet areas
            if (!fighting && bar % 2 == 1) {
                int at = bar * 8 * eighth + noise.nextInt(eighth * 5);
                tone(mix, at, eighth / 3, 43 + noise.nextInt(5), 0.06, false, 6.0);
            }
        }

        // cave echo, wrapped around so the loop has no seam
        int delay = eighth * 3;
        double feedback = fighting ? 0.18 : 0.38;
        double[] echoed = mix.clone();
        for (int tap = 1; tap <= 3; tap++) {
            double gain = Math.pow(feedback, tap);
            for (int i = 0; i < mix.length; i++) {
                echoed[(i + delay * tap) % mix.length] += mix[i] * gain;
            }
        }

        short[] pcm = new short[mix.length];
        for (int i = 0; i < mix.length; i++) {
            // kept well below the sound effects
            pcm[i] = (short) (Math.tanh(echoed[i] * 0.8) * 0.55 * 32767);
        }
        return pcm;
    }

    private static void tone(double[] mix, int at, int length, int semitone, double volume,
                             boolean square, double decay) {
        double step = 110.0 * Math.pow(2.0, semitone / 12.0) / RATE;
        double phase = 0.0;
        for (int i = 0; i < length; i++) {
            double t = (double) i / length;
            double env = Math.min(1.0, i / 120.0) * Math.exp(-decay * t) * Math.min(1.0, (1.0 - t) * 12.0);
            double wave = square ? (phase < 0.5 ? 0.6 : -0.6) : 4.0 * Math.abs(phase - 0.5) - 1.0;
            mix[(at + i) % mix.length] += wave * env * volume;
            phase = (phase + step) % 1.0;
        }
    }

    private static void kick(double[] mix, int at) {
        double phase = 0.0;
        for (int i = 0; i < RATE / 9; i++) {
            double t = i / (RATE / 9.0);
            phase += (110.0 - 70.0 * t) / RATE;
            mix[(at + i) % mix.length] += Math.sin(phase * 2 * Math.PI) * (1 - t) * (1 - t) * 0.28;
        }
    }

    private static void hit(double[] mix, int at, int length, double volume, Random noise) {
        for (int i = 0; i < length; i++) {
            double fade = 1.0 - (double) i / length;
            mix[(at + i) % mix.length] += (noise.nextDouble() * 2 - 1) * fade * fade * volume;
        }
    }
}

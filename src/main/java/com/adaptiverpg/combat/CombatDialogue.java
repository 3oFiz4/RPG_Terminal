package com.adaptiverpg.combat;

import com.adaptiverpg.entities.Enemy;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Combinatorial combat dialogue generator mapping parts of speech
 * (interjections, subjects, verbs, adjectives, objects/nouns, adverbs, and closers)
 * so enemies speak with high variety in mocking, angry, boasting, and reactive tones.
 */
public final class CombatDialogue {

    public enum EnemyMood {
        MOCKING,
        ANGRY,
        BOASTING,
        THREATENING,
        HURT,
        PARRIED,
        PHASE_TWO
    }

    public enum PlayerContext {
        OPENING,
        ATTACK_HIT,
        CRITICAL,
        PARRY_SUCCESS,
        HURT,
        HEAL,
        DEFEND,
        BOSS_PHASE_TWO
    }

    private static final List<String> INTERJECTIONS_MOCKING = List.of(
        "Hah!", "Cih!", "Haha!", "Lucu sekali!", "Serius nih?", "Dasar!", "Hmph!", "Astaga!"
    );
    private static final List<String> INTERJECTIONS_ANGRY = List.of(
        "Kurang ajar!", "Berani sekali!", "Cukup!", "Sialan!", "Awas kau!", "Jangan main-main!", "Grrrh!"
    );
    private static final List<String> INTERJECTIONS_BOASTING = List.of(
        "Lihat ini!", "Saksikan!", "Dengar baik-baik!", "Hahahaha!", "Sudah kubilang!", "Tiada banding!"
    );
    private static final List<String> INTERJECTIONS_HURT = List.of(
        "Argh!", "Cih, lumayan...", "Beraninya!", "Grr!", "Hanya goresan!", "Sakit juga..."
    );

    private static final List<String> ENEMY_SUBJECTS = List.of(
        "Cakarku", "Taringku", "Amarahku", "Bayanganku", "Seranganku", "Kekuatanku", "Bilahku", "Hantamanku"
    );
    private static final List<String> PLAYER_AS_SUBJECT = List.of(
        "Langkahmu", "Gaya bertarungmu", "Tangan gemetarmu", "Nyalimu", "Pertahananmu", "Ayunanmu", "Taktikmu"
    );

    private static final List<String> VERBS_AGGRESSIVE = List.of(
        "akan meremukkan", "siap mencabik", "akan melumat", "bakal mematahkan",
        "akan menghancurkan", "siap melibas", "akan menelan", "bakal merobek"
    );
    private static final List<String> VERBS_MOCKING = List.of(
        "terlihat", "terasa", "sungguh", "cuma tampak", "benar-benar"
    );

    private static final List<String> ADJECTIVES_INSULT = List.of(
        "lemah", "lamban", "ceroboh", "rapuh", "menyedihkan", "tumpul", "kacau", "panik", "sombong", "payah"
    );
    private static final List<String> ADJECTIVES_POWER = List.of(
        "ganas", "mematikan", "tak terbendung", "brutal", "kejam", "buas", "dahsyat", "mengerikan"
    );

    private static final List<String> PLAYER_NOUNS = List.of(
        "pedang tumpulmu", "perisai tipismu", "tulangmu", "harapanmu",
        "jurus murahanmu", "zirah berkaratmu", "mentalmu", "rencanamu"
    );

    private static final List<String> ADVERBS_MANNER = List.of(
        "dengan mudah", "tanpa ampun", "sebelum kau berkedip", "dalam satu ayunan",
        "sampai tak bersisa", "sambil tertawa", "tanpa keringat", "sekarang juga", "di sini juga"
    );

    private static final List<String> CLOSERS_MOCKING = List.of(
        "Cuma segitu?", "Pulang saja sana!", "Jangan menangis ya!",
        "Itu saja kemampuanmu?", "Ayo coba lagi!", "Bikin ngantuk saja."
    );
    private static final List<String> CLOSERS_ANGRY = List.of(
        "Kau akan menyesal!", "Kubuat kau tumbang!", "Jangan harap lolos!",
        "Rasakan balasannya!", "Ini akhir langkahmu!"
    );
    private static final List<String> CLOSERS_BOASTING = List.of(
        "Tak ada yang selamat di sini!", "Labirin ini milikku!",
        "Belum ada yang bisa menahannya!", "Bersiaplah berlutut!"
    );
    private static final List<String> CLOSERS_PARRIED = List.of(
        "Hoki saja itu!", "Jangan harap bisa dua kali!", "Cih, refleks murahan!",
        "Berani menangkis seranganku?!", "Kali ini tidak akan lolos!"
    );

    private static final Map<String, List<String>> BOSS_FLAVOR_SUBJECTS = Map.of(
        "medusa", List.of("Tatapanku", "Ular-ularku", "Kutukan batuku"),
        "hydra", List.of("Tiga kepalaku", "Bisa abadiku", "Rahang beracunku"),
        "minotaur", List.of("Kapak raksasaku", "Tanduk labirinku", "Amukan bantengku"),
        "chimera", List.of("Napas apiku", "Cakar singaku", "Ekor berbisa ini"),
        "cerberus", List.of("Taring nerakaku", "Gonggongan mautku", "Rantai apiku"),
        "cyclops", List.of("Gada batuku", "Satu mataku", "Hantaman raksasaku")
    );

    private static final List<String> PLAYER_OPENERS = List.of(
        "Fokus...", "Tenang...", "Oke,", "Baiklah,", "Hmm,", "Siap..."
    );
    private static final List<String> PLAYER_OPENING_TAILS = List.of(
        "baca polanya dulu!", "jangan sampai lengah!", "cari celah elemennya!",
        "waktunya duel!", "tahan napas, jaga parry!"
    );
    private static final List<String> PLAYER_HIT_LINES = List.of(
        "Masuk telak!", "Kena juga!", "Pertahanannya goyah!", "Lanjut tekan!", "Pas di sasaran!"
    );
    private static final List<String> PLAYER_CRIT_LINES = List.of(
        "PERFECT! Kena titik lemah!", "Rasakan tebasan penuh ini!", "Timing sempurna!", "Telak tanpa ampun!"
    );
    private static final List<String> PLAYER_PARRY_LINES = List.of(
        "Terbaca! Tangkisan pas!", "Terlalu lambat!", "Tidak semudah itu!", "Pola serangannya ketahuan!"
    );
    private static final List<String> PLAYER_HURT_LINES = List.of(
        "Aduh, lumayan sakit...", "Harus lebih jeli parry!", "Tahan... masih kuat!", "Sial, kena juga."
    );
    private static final List<String> PLAYER_HEAL_LINES = List.of(
        "Napas lega, lanjut lagi!", "HP pulih, saatnya balas!", "Belum selesai di sini!"
    );
    private static final List<String> PLAYER_DEFEND_LINES = List.of(
        "Tahan posisi, baca serangannya.", "Siaga penuh di balik perisai!", "Ayo, maju sini!"
    );
    private static final List<String> PLAYER_PHASE2_LINES = List.of(
        "Waduh, polanya berubah!", "Fase 2... harus ganti taktik!", "Jangan spam jurus yang sama!"
    );

    private CombatDialogue() {}

    /**
     * Generates an enemy phrase by combining mapped parts of speech according to mood and enemy archetype.
     */
    public static String generateEnemyLine(Enemy enemy, EnemyMood mood, Random random) {
        Random rng = random != null ? random : new Random();
        EnemyMood effectiveMood = mood != null ? mood : EnemyMood.MOCKING;
        String subject = pickEnemySubject(enemy, rng);
        String playerSubj = pick(PLAYER_AS_SUBJECT, rng);
        String verbAgg = pick(VERBS_AGGRESSIVE, rng);
        String verbMock = pick(VERBS_MOCKING, rng);
        String adjInsult = pick(ADJECTIVES_INSULT, rng);
        String adjPower = pick(ADJECTIVES_POWER, rng);
        String noun = pick(PLAYER_NOUNS, rng);
        String adverb = pick(ADVERBS_MANNER, rng);

        return switch (effectiveMood) {
            case MOCKING -> switch (rng.nextInt(4)) {
                case 0 -> pick(INTERJECTIONS_MOCKING, rng) + " " + playerSubj + " " + verbMock + " " + adjInsult + ". " + pick(CLOSERS_MOCKING, rng);
                case 1 -> pick(INTERJECTIONS_MOCKING, rng) + " " + subject + " " + verbAgg + " " + noun + " " + adverb + "!";
                case 2 -> playerSubj + " yang " + adjInsult + " itu mau melawan aku? " + pick(CLOSERS_MOCKING, rng);
                default -> pick(INTERJECTIONS_MOCKING, rng) + " Kau kira " + noun + " bisa bertahan " + adverb + "?";
            };
            case ANGRY -> switch (rng.nextInt(3)) {
                case 0 -> pick(INTERJECTIONS_ANGRY, rng) + " " + subject + " " + verbAgg + " " + noun + " " + adverb + "!";
                case 1 -> pick(INTERJECTIONS_ANGRY, rng) + " " + subject + " yang " + adjPower + " ini siap menghabisimu!";
                default -> pick(INTERJECTIONS_ANGRY, rng) + " " + pick(CLOSERS_ANGRY, rng);
            };
            case BOASTING -> switch (rng.nextInt(3)) {
                case 0 -> pick(INTERJECTIONS_BOASTING, rng) + " " + subject + " jauh lebih " + adjPower + " dari " + noun + "!";
                case 1 -> pick(INTERJECTIONS_BOASTING, rng) + " " + subject + " " + verbAgg + " siapa pun " + adverb + "!";
                default -> subject + " ini " + adjPower + "! " + pick(CLOSERS_BOASTING, rng);
            };
            case THREATENING -> switch (rng.nextInt(3)) {
                case 0 -> subject + " " + verbAgg + " " + noun + " " + adverb + ".";
                case 1 -> "Bersiaplah! " + subject + " yang " + adjPower + " " + verbAgg + " " + noun + "!";
                default -> pick(INTERJECTIONS_MOCKING, rng) + " " + pick(CLOSERS_ANGRY, rng);
            };
            case HURT -> switch (rng.nextInt(3)) {
                case 0 -> pick(INTERJECTIONS_HURT, rng) + " " + pick(CLOSERS_ANGRY, rng);
                case 1 -> pick(INTERJECTIONS_HURT, rng) + " " + subject + " akan membalasnya " + adverb + "!";
                default -> pick(INTERJECTIONS_ANGRY, rng) + " Hanya karena " + noun + " itu mengenai aku?!";
            };
            case PARRIED -> switch (rng.nextInt(2)) {
                case 0 -> pick(INTERJECTIONS_ANGRY, rng) + " " + pick(CLOSERS_PARRIED, rng);
                default -> pick(INTERJECTIONS_MOCKING, rng) + " " + pick(CLOSERS_PARRIED, rng);
            };
            case PHASE_TWO -> switch (rng.nextInt(3)) {
                case 0 -> pick(INTERJECTIONS_ANGRY, rng) + " Cukup main-main! " + subject + " sekarang " + adjPower + "!";
                case 1 -> "Polamu sudah kubaca! " + subject + " " + verbAgg + " " + noun + " " + adverb + "!";
                default -> pick(INTERJECTIONS_BOASTING, rng) + " Fase sebenarnya dimulai—rasakan " + subject.toLowerCase() + "!";
            };
        };
    }

    public static String generatePlayerLine(PlayerContext context, Random random) {
        Random rng = random != null ? random : new Random();
        PlayerContext ctx = context != null ? context : PlayerContext.OPENING;
        return switch (ctx) {
            case OPENING -> pick(PLAYER_OPENERS, rng) + " " + pick(PLAYER_OPENING_TAILS, rng);
            case ATTACK_HIT -> pick(PLAYER_HIT_LINES, rng);
            case CRITICAL -> pick(PLAYER_CRIT_LINES, rng);
            case PARRY_SUCCESS -> pick(PLAYER_PARRY_LINES, rng);
            case HURT -> pick(PLAYER_HURT_LINES, rng);
            case HEAL -> pick(PLAYER_HEAL_LINES, rng);
            case DEFEND -> pick(PLAYER_DEFEND_LINES, rng);
            case BOSS_PHASE_TWO -> pick(PLAYER_PHASE2_LINES, rng);
        };
    }

    public static EnemyMood randomOpeningMood(Enemy enemy, Random random) {
        Random rng = random != null ? random : new Random();
        if (enemy != null && enemy.isBoss()) {
            return switch (rng.nextInt(3)) {
                case 0 -> EnemyMood.BOASTING;
                case 1 -> EnemyMood.THREATENING;
                default -> EnemyMood.MOCKING;
            };
        }
        return switch (rng.nextInt(4)) {
            case 0 -> EnemyMood.MOCKING;
            case 1 -> EnemyMood.BOASTING;
            case 2 -> EnemyMood.ANGRY;
            default -> EnemyMood.THREATENING;
        };
    }

    private static String pickEnemySubject(Enemy enemy, Random rng) {
        if (enemy != null && enemy.getArchetypeId() != null) {
            List<String> bossSubjects = BOSS_FLAVOR_SUBJECTS.get(enemy.getArchetypeId());
            if (bossSubjects != null && rng.nextBoolean()) {
                return pick(bossSubjects, rng);
            }
        }
        return pick(ENEMY_SUBJECTS, rng);
    }

    private static String pick(List<String> items, Random rng) {
        return items.get(rng.nextInt(items.size()));
    }
}

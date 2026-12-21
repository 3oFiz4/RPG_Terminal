package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyProfile;
import com.adaptiverpg.analytics.DifficultyTier;
import com.adaptiverpg.analytics.PlayerSkillModel;

import java.util.Objects;

/**
 * Direktur Dunia Adaptif: mengubah estimasi kemampuan Bayesian menjadi arahan
 * pembangkitan dungeon dan ekonomi jarahan secara dinamis.
 *
 * - Pemain kesulitan (Noob/Amateur atau HP rendah): lebih banyak Kuil Pemulihan & Peti, lebih sedikit musuh.
 * - Pemain seimbang (Skilled/Pro): tata letak dungeon standar.
 * - Pemain mahir/Apollyon (Advanced..Apollyon): ruangan penyergapan elit & ekonomi peti lebih ketat.
 */
public final class AdaptiveWorldDirector {

    public enum DirectiveMode {
        BANTUAN_PEMULA("Bantuan Pemula"),
        SEIMBANG("Seimbang"),
        TEKANAN_TAKTIS("Tekanan Taktis"),
        UJIAN_APOLLYON("Ujian Apollyon");

        private final String displayName;

        DirectiveMode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() { return displayName; }
    }

    public record DirectorPlan(
        DirectiveMode mode,
        String summary,
        int shrineCount,
        int chestCount,
        int baseEnemyCamps,
        boolean eliteAmbushRooms,
        double lootGoldMultiplier,
        int bonusRecoveryPotions
    ) {
        public static DirectorPlan balanced() {
            return new DirectorPlan(
                DirectiveMode.SEIMBANG,
                "Dungeon seimbang: 1 Kuil, 3 Peti, patroli standar.",
                1, 3, 5, false, 1.0, 0
            );
        }
    }

    /**
     * Menghitung arahan dunia berdasarkan profil kesulitan Bayesian, model skill, dan kondisi pemain.
     */
    public DirectorPlan evaluate(
        DifficultyProfile profile,
        PlayerSkillModel skillModel,
        double playerHpRatio,
        int recentDefeats
    ) {
        Objects.requireNonNull(profile);
        Objects.requireNonNull(skillModel);

        DifficultyTier tier = profile.getTier();
        double skill = skillModel.getExpectedSkillScore();
        boolean struggling = tier == DifficultyTier.NOOB
            || tier == DifficultyTier.AMATEUR
            || recentDefeats >= 1
            || (playerHpRatio < 0.40 && skill < 0.45);

        if (struggling) {
            return new DirectorPlan(
                DirectiveMode.BANTUAN_PEMULA,
                "Mode Bantuan: +Kuil Pemulihan (2-3), +Peti Harta (4), patroli lebih renggang.",
                3,
                4,
                3,
                false,
                1.10,
                1
            );
        }

        if (tier == DifficultyTier.DEMONIC || tier == DifficultyTier.APOLLYON) {
            return new DirectorPlan(
                DirectiveMode.UJIAN_APOLLYON,
                "Ujian Apollyon: Ruang Penyergapan Elit aktif, Kuil langka, ekonomi peti ketat.",
                0,
                2,
                8,
                true,
                0.85,
                0
            );
        }

        if (tier == DifficultyTier.ADVANCED || tier == DifficultyTier.EXTREME) {
            return new DirectorPlan(
                DirectiveMode.TEKANAN_TAKTIS,
                "Tekanan Taktis: Penyergapan Elit di sekitar bos & peti, peti lebih terbatas.",
                1,
                2,
                7,
                true,
                0.92,
                0
            );
        }

        return DirectorPlan.balanced();
    }
}

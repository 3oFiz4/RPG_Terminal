package com.adaptiverpg.ai;

import com.adaptiverpg.combat.CombatActionType;

/**
 * Sikap adaptif bos pada Fase 2 (saat HP <= 50%) untuk menangkal pola aksi
 * yang paling sering digunakan pemain selama Fase 1.
 */
public enum BossPhaseStance {
    COUNTER_STRIKE(
        "Sikap Tangkisan Balik",
        "Serang Fisik",
        "Memantulkan 15% serangan fisik & memperkuat refleks tangkis"
    ),
    ARCANE_DISRUPT(
        "Sikap Pemecah Sihir",
        "Jurus / Sihir",
        "Memprioritaskan Gangguan Sihir & menguras ekstra MP setiap serangan"
    ),
    GUARD_CRUSHER(
        "Sikap Penghancur Perisai",
        "Bertahan",
        "Memprioritaskan Penghancur Perisai & meningkatkan ATK +22%"
    ),
    BLOOD_PRESSURE(
        "Sikap Tekanan Darah",
        "Ramuan",
        "Menekan pemulihan ramuan (-35%) & menyerang agresif bertubi-tubi"
    );

    private final String displayName;
    private final String counteredLabel;
    private final String description;

    BossPhaseStance(String displayName, String counteredLabel, String description) {
        this.displayName = displayName;
        this.counteredLabel = counteredLabel;
        this.description = description;
    }

    public String getDisplayName() { return displayName; }
    public String getCounteredLabel() { return counteredLabel; }
    public String getDescription() { return description; }

    public static BossPhaseStance fromDominantAction(CombatActionType action) {
        if (action == null) {
            return COUNTER_STRIKE;
        }
        return switch (action) {
            case ABILITY -> ARCANE_DISRUPT;
            case DEFEND -> GUARD_CRUSHER;
            case ITEM -> BLOOD_PRESSURE;
            case ATTACK, FLEE -> COUNTER_STRIKE;
        };
    }
}

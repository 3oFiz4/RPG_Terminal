package com.adaptiverpg.combat;

/**
 * Efek status berbasis elemen yang dapat aktif pada entitas selama pertarungan.
 */
public enum StatusEffect {
    BURN("TERBAKAR", "Bakar", "Kerusakan api berkelanjutan tiap giliran", 3, 1),
    FREEZE("BEKU", "Beku", "Membekukan musuh sehingga melewatkan/memperlambat giliran", 1, 1),
    POISON("RACUN", "Racun", "Kerusakan racun menumpuk hingga 4 lapis tiap giliran", 4, 4),
    SHOCK("KEJUT", "Kejut", "Mengganggu refleks tangkis musuh & berpeluang melumpuhkan", 2, 1),
    VOID("HAMPA", "Hampa", "Merobek pertahanan (DEF -35%) selama durasi aktif", 3, 1);

    private final String badge;
    private final String displayName;
    private final String description;
    private final int defaultDuration;
    private final int maxStacks;

    StatusEffect(String badge, String displayName, String description, int defaultDuration, int maxStacks) {
        this.badge = badge;
        this.displayName = displayName;
        this.description = description;
        this.defaultDuration = defaultDuration;
        this.maxStacks = maxStacks;
    }

    public String getBadge() { return badge; }
    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
    public int getDefaultDuration() { return defaultDuration; }
    public int getMaxStacks() { return maxStacks; }
}

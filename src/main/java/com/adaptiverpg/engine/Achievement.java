package com.adaptiverpg.engine;

/**
 * Daftar pencapaian (achievements) yang dapat dibuka selama petualangan.
 */
public enum Achievement {
    DARAH_PERTAMA("Darah Pertama", "Kalahkan musuh pertamamu dalam pertarungan."),
    PENAKLUK_BOS("Penakluk Bos", "Kalahkan bos mitologi pertamamu."),
    PEMECAH_FASE("Pemecah Fase", "Tumbangkan bos setelah melewati Fase 2 Adaptif."),
    AHLI_TANGKIS("Ahli Tangkis", "Berhasil melakukan 5 kali parry sempurna."),
    PAKAR_ELEMEN("Pakar Elemen", "Serang kelemahan elemen musuh 5 kali (1.5x)."),
    KOLEKTOR_PET("Kolektor Pet", "Tetaskan seluruh 6 jenis pet pendamping (6/6)."),
    KOLEKTOR_SENJATA("Kolektor Senjata", "Temukan minimal 8 jenis senjata berbeda."),
    PENJELAJAH_DALAM("Penjelajah Dalam", "Capai Stage 4 atau lebih dalam di dungeon."),
    PENYINTAS_APOLLYON("Penyintas Apollyon", "Menangkan pertarungan pada tingkat Demonic/Apollyon."),
    JUARA_LABIRIN("Juara Labirin", "Kalahkan Minotaur atau seluruh 6 bos mitologi.");

    private final String title;
    private final String description;

    Achievement(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
}

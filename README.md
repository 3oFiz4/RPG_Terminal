# Adaptive Terminal RPG — Mythic Labyrinth (Java 21 + Lanterna)

RPG berbasis terminal dengan sistem pertarungan bergiliran interaktif (*interactive turn-based*), dilengkapi layar ekstra lebar **148x42**, font **JetBrainsMono NF Thin** dengan grafis pixel-art dinamis, dunia **8 tema bioma tanpa batas** yang dibangkitkan secara prosedural, **6 Bos Mitologi multi-fase adaptif**, sistem **Pet & Toko**, **elemen & efek status**, **musik latar BGM & SFX chiptune 8-bit**, **Direktur Dunia Adaptif**, **Dasbor Telemetri Bayesian**, **Bestiari & Kodeks Koleksi**, serta **Mode Arcade (*Reruntuhan Bara*)**.

## Fitur Utama

### Visual Pixel-Art, Dunia & Eksplorasi
- **Renderer Pixel-Art Layar Lebar (148x42 + JetBrainsMono NFM Thin)**: `ScreenBuffer` beresolusi awal **148x42** dengan *double-buffering*, *delta cell diffing*, `PixelCanvas` setengah-blok warna penuh, serta 3 mode rendering (`COLORED_BLOCKS`, `HALF_BLOCKS`, `PLAIN_ASCII`).
- **Tampilan Dungeon Dinamis & Kamera Mengikuti Hero (`DungeonView`)**: Pencahayaan obor dinding yang berkedip, bayangan jarak gelap, *minimap* langsung, tampilan bos ukuran penuh di peta, serta sprite hero (`HeroLook`) yang berubah otomatis sesuai level zirah dan jenis senjata yang sedang dipakai (15 gaya senjata).
- **Dunia 8 Tema Bioma & Stage Prosedural Tanpa Batas**:
  - Menjelajahi 8 tema bioma: **Gurun Pasir**, **Negeri Es**, **Gunung Api**, **Hutan Racun**, **Kuburan Terkutuk**, **Gua Kristal**, **Istana Petir**, dan **Dimensi Hampa**.
  - Stage setelah 3 peta utama dibangkitkan secara prosedural dengan *seed* deterministik sehingga penyimpanan (*save/load*) tetap konsisten, dan kekuatan musuh ikut meningkat semakin dalam stage.
- **Animasi Pertarungan, Layar Kemenangan & Kekalahan**: Efek tebasan berbeda untuk tiap jenis senjata (`WeaponFx`), partikel elemen (`CombatFx`), *screen shake*, efek *dissolve* saat musuh tumbang, layar **VICTORY** beranimasi kembang api (`VictoryFx`), dan layar **GAME OVER** (`DefeatFx`).
- **Kontrol Keyboard & Klik Mouse**: Mendukung navigasi tombol keyboard sekaligus tombol UI yang dapat diklik langsung dengan mouse.

### Pertarungan Interaktif, Elemen & Bos Adaptif
- **Pertarungan Interaktif Multi-Tahap & Duel Slider Musuh**:
  - **Multi-Stage Strike Sliders**: Serangan pemain memunculkan **1 hingga 4 slider berurutan** dengan posisi zona **KUNING (Yellow Bar)** yang dinamis. Jika **semua tahap mengenai zona Kuning**, serangan menjadi **PERFECT ATTACK!** (`1.50x–1.65x` + Critical Terjamin).
  - **Slider & Parry Milik Musuh**: Musuh memiliki slider serangan dan refleks parry sendiri yang ditampilkan di layar sesuai tingkat kesulitan Bayesian.
  - **Reactive Parry Slider**: Saat musuh menyerang balik, tekan `[SPACE]` tepat di atas **zona Kuning** untuk melakukan **PARRY** (`-40%` damage masuk).
- **Sistem Kelemahan/Ketahanan Elemen Bioma & Efek Status**:
  - Setiap musuh bioma memiliki afinitas elemen dengan pengali **1.5× (Sangat Efektif)** dan **0.7× (Kurang Efektif)** — misalnya elemen **API** menghasilkan **1.5×** terhadap musuh di **Negeri Es**, dan **ES** menghasilkan **1.5×** terhadap musuh di **Gunung Api**.
  - **5 Efek Status Berbasis Elemen**:
    - **Bakar (`BURN`)**: Kerusakan api berkelanjutan (*DoT*) tiap giliran.
    - **Beku (`FREEZE`)**: Membekukan musuh sehingga melewatkan gilirannya.
    - **Racun (`POISON`)**: Kerusakan racun bertumpuk (*stacking DoT*) hingga 4 lapis.
    - **Kejut (`SHOCK`)**: Melemahkan tangkisan musuh, memperlebar zona parry pemain, dan berpeluang melumpuhkan musuh.
    - **Hampa (`VOID`)**: Merobek pertahanan musuh (`DEF -35%`).
- **6 Bos Mitologi Multi-Fase Adaptif**:
  - Hadapi **Medusa**, **Hydra**, **Minotaur**, **Chimera**, **Cerberus**, dan **Cyclops**, masing-masing menjatuhkan senjata legendaris dan **8 jurus warisan bos** (*Tebasan Api, Badai Es, Meteor Dewa, Ledakan Racun, Sabit Maut, Hujan Kristal, Petir Langit, Nova Hampa*).
  - **Fase 2 Adaptif (HP ≤ 50%)**: Bos memasuki **Fase 2**, berganti elemen, dan memilih sikap penangkal sesuai aksi Fase 1 yang paling sering kamu gunakan:
    - *Sikap Tangkisan Balik* (menangkal spam **Serang**: memantulkan 15% damage fisik & menaikkan peluang tangkis bos).
    - *Sikap Pemecah Sihir* (menangkal spam **Jurus**: memprioritaskan *Gangguan Sihir* & menguras ekstra MP).
    - *Sikap Penghancur Perisai* (menangkal spam **Bertahan**: memprioritaskan *Penghancur Perisai* & ATK `+22%`).
    - *Sikap Tekanan Darah* (menangkal spam **Ramuan**: mengurangi pemulihan ramuan `-35%` & menyerang agresif).

### Bayesian Adaptif, Direktur Dunia, Telemetri & Koleksi
- **Kurva Bayesian Terkalibrasi Lebih Cerdas (8 Tingkat: *Noob* → *Apollyon*)**:
  - Tempo klik cepat kini **disaring oleh kualitas tempur** (efisiensi kerusakan, akurasi slider, dan ketepatan keputusan) serta diberi bobot *tempering* dan *warmup* awal agar bermain sedikit lebih cepat tidak langsung melambungkan kesulitan secara prematur.
  - Dilengkapi faktor peluruhan lembut (*recency retention*) dan peredam anti-tekanan saat kalah atau menang tipis.
- **Direktur Dunia Adaptif (*Adaptive World Director*)**:
  - Estimasi kemampuan Bayesian secara dinamis memengaruhi pembangkitan dungeon & ekonomi jarahan:
    - **Bantuan Pemula**: Lebih banyak Kuil Penyembuh (`+`), peti harta (`T`), bonus ramuan pemulihan, dan patroli musuh lebih renggang.
    - **Seimbang**: Tata letak dungeon standar.
    - **Tekanan Taktis / Ujian Apollyon**: Ruang penyergapan elit di sekitar jalur bos, kuil langka, dan ekonomi peti yang lebih ketat.
- **Dasbor Telemetri & Analitik In-Game / Pasca-Lari (`[T]`)**:
  - Layar analitik yang dapat dibuka/tutup kapan saja (maupun saat **Game Over**) untuk melihat **grafik kurva skill Bayesian dari waktu ke waktu**, distribusi posterior (`Pemula / Menengah / Mahir`), **akurasi Parry & Timing Slider**, **pola aksi favorit**, serta **log alasan konkret mengapa AI musuh memilih counter tertentu**.
- **Bestiari, Kodeks Koleksi & Pencapaian (`[C]`)**:
  - Melacak **32+ senjata yang ditemukan**, **Pet yang menetas (`0/6` – `6/6`)**, **6 Bos Mitologi yang dikalahkan**, serta **10 Pencapaian (*Achievements*)** yang tersimpan otomatis bersama berkas save.

### Pet, Toko, Perlengkapan, Audio & Mode Arcade
- **Sistem Pet Pendamping & Toko (`[P]`)**:
  - **Toko Pet**: Tetaskan *Telur Misteri* (80 Gold) untuk mengoleksi **6 Pet** (*Naga Es*, *Naga Api*, *Phoenix*, *Harimau Petir*, *Serigala Bayangan*, *Kobra Iblis*) yang ikut menyerang musuh dan memulihkan HP/MP tiap giliran.
  - **Toko Senjata**: Beli atau pasang lebih dari 20 senjata termasuk senjata khas Nusantara (*Keris Sakti*, *Kujang Pusaka*, *Gada Rujakpolo*) dan senjata elemen.
- **Perlengkapan & Ramuan Lengkap**:
  - **32 Senjata** (awal, peti harta, toko, dan senjata legendaris bos), **4 Tingkat Zirah** (`Armor Lv.1` hingga `Lv.3+`), serta **6 Ramuan** termasuk `Magic Power` (`+50 MP`, `ATK +10` selama 1 pertarungan).
- **Musik Latar BGM Prosedural & Efek Suara 8-Bit**:
  - `MusicPlayer` menghasilkan musik latar chiptune 8 trek (*Menu, Gurun, Es, Gunung Api, Pertarungan, dan 3 tema Bos*) dengan 4 variasi melodi per trek, ditambah `SoundManager` dengan variasi nada dinamis (tombol `[N]` atau flag `--mute`).
- **Mode Mini-Game Arcade — *Reruntuhan Bara***:
  - Game aksi *top-down* Swing terpisah dengan 4 bioma (*Gurun Senja, Padang Es, Atlantis, Gunung Berapi*), 6 senjata, peti harta, lapak pedagang, dan bos penjaga — jalankan langsung lewat `gradle arcade`.

### Panel Admin Tersembunyi (Daftar Cheat)
- Fitur **Panel Admin** sengaja **disembunyikan sepenuhnya dari antarmuka normal** dan hanya dapat dibuka dengan menekan tombol **`,`** (koma) di dalam game.
- Daftar cheat di dalam Panel Admin:
  1. **`[1]` Mode Dewa (*God Mode*)**: Kebal terhadap seluruh kerusakan (HP tidak berkurang) serta MP tak terbatas.
  2. **`[2]` Dapatkan Semua Item**: Memberikan seluruh koleksi senjata, zirah terbaik, seluruh ramuan (`x9`), seluruh 6 pet (`6/6`), jurus bos, dan `+9999 Gold`.
  3. **`[3]` Buka Semua Pintu Portal Stage**: Membuka seluruh pintu portal stage agar pemain bebas berpindah tanpa harus mengalahkan bos terlebih dahulu (plus **`[A/D]` / Panah Kiri-Kanan + `[5]`** untuk langsung melompat ke pintu Stage mana saja).
  4. **`[4]` Serangan & Parry Selalu Sempurna (*Auto-Perfect*)**: Setiap serangan otomatis berstatus **PERFECT** (kritis & pengali maksimal, tidak dapat ditangkis musuh) dan setiap serangan balik musuh otomatis di-**PARRY** sempurna.

## Persyaratan (Wajib Instal Font Terlebih Dahulu)

1. **Font `JetBrainsMono NFM Thin` / `JetBrainsMono NF Thin` (Wajib untuk Tampilan Optimal):**
   - Unduh dan instal paket **JetBrainsMono Nerd Font** (dari [nerdfonts.com](https://www.nerdfonts.com/font-downloads)), lalu pastikan varian **Mono (`JetBrainsMono NFM Thin`)** terinstal di sistem Anda sebelum menjalankan game.
   - Varian **`NFM` (Nerd Font Mono)** memastikan setiap ikon RPG, simbol *wedge* (`   `), dan *pill* Powerline (` `) memiliki lebar tepat 1 sel terminal sehingga tidak terpotong setengah di layar **148x42**. *(Game memiliki fallback ke `JetBrainsMono NF Thin` / `Consolas` / `Monospaced` jika belum terinstal.)*
2. **Java Development Kit (JDK) 21** atau lebih baru.
3. **Gradle 8.5+** (atau gunakan wrapper `./gradlew` / `.\gradlew.bat`).

## Cara Build & Menjalankan (Build & Run Instructions)

### Linux

```bash
# Verifikasi Java 21+ dan Gradle
java -version
gradle -version

# Jalankan build dan seluruh suite pengujian JUnit 5
./gradlew clean build test --console=plain

# Jalankan game utama RPG Terminal
./gradlew run --console=plain

# Jalankan mode mini-game Arcade (Reruntuhan Bara)
./gradlew arcade --console=plain
```

### macOS

```bash
# Instal JDK 21 & Gradle melalui Homebrew jika diperlukan
brew install openjdk@21 gradle

# Jalankan build dan pengujian
./gradlew clean build test --console=plain

# Jalankan game utama / mode Arcade
./gradlew run --console=plain
./gradlew arcade --console=plain
```

### Windows (PowerShell / Windows Terminal)

```powershell
# Verifikasi Java 21+ dan Gradle
java -version
gradle -version

# Jalankan build dan seluruh suite pengujian JUnit 5
.\gradlew.bat clean build test --console=plain

# Jalankan game utama (otomatis membuka konsol terminal atau jendela emulator Swing 148x42)
.\gradlew.bat run --console=plain

# Jalankan mode mini-game Arcade (Reruntuhan Bara)
.\gradlew.bat arcade --console=plain
```

> **Alternatif (Distribusi Langsung):** Anda juga dapat membangun paket distribusi dengan `gradle installDist` lalu menjalankan `.\build\install\RPG_Terminal\bin\RPG_Terminal.bat` (Windows) atau `./build/install/RPG_Terminal/bin/RPG_Terminal` (Linux/macOS).

### Flag CLI Opsional

Kirimkan flag melalui `--args` pada Gradle:

```bash
# Mulai dalam mode fallback Plain ASCII
gradle run --console=plain --args="--ascii"

# Mulai dalam mode Unicode Half-Block
gradle run --console=plain --args="--half-block"

# Kunci tingkat kesulitan (mis. Normal, Hard, Extreme, atau Apollyon)
gradle run --console=plain --args="--fixed-extreme"
gradle run --console=plain --args="--fixed-apollyon"

# Jalankan tanpa suara (mute SFX & BGM)
gradle run --console=plain --args="--mute"
```

## Kontrol

| Tombol | Aksi |
| :--- | :--- |
| `W / A / S / D` atau Tombol Panah | Bergerak di peta eksplorasi / ganti tab menu |
| `1` – `9` | Pilih opsi menu / pertarungan / pakai item / *equip* senjata & armor |
| `Space` / `Enter` | Kunci *Strike Timing Meter* / lakukan *Parry* / Konfirmasi |
| `Esc` | Kembali / Batal / Tutup overlay |
| `I` | Buka / Tutup Tas & Perlengkapan |
| `P` | Buka / Tutup Toko Pet & Toko Senjata |
| `C` | Buka / Tutup Bestiari, Kodeks Koleksi & Pencapaian |
| `R` | Buka / Tutup Papan Rekor Pribadi (Leaderboard) |
| `T` | Buka / Tutup Dasbor Telemetri & Analitik Bayesian |
| `V` | Simpan Permainan & Progres Kodeks |
| `M` | Ganti Mode Rendering (`Colored Blocks` / `Half-Blocks` / `Plain ASCII`) |
| `F` | Ganti Mode Kesulitan (`ADAPTIVE` / `FIXED_*` hingga `FIXED_APOLLYON`) |
| `N` | Nyalakan / Matikan Efek Suara & Musik BGM |
| `,` | *(Tersembunyi)* Buka / Tutup Panel Admin (Daftar Cheat) |
| `Q` | Keluar dengan aman dan pulihkan kondisi terminal |

## Struktur Proyek

```text
src/
├── main/
│   ├── java/com/adaptiverpg/
│   │   ├── Main.java
│   │   ├── arcade/      # ArcadeGame (Mode Mini-Game Swing "Reruntuhan Bara")
│   │   ├── audio/       # SoundManager (SFX 8-bit) & MusicPlayer (BGM prosedural 8 trek)
│   │   ├── engine/      # GameEngine, GameLoop, GameState, WorldMap (8 tema prosedural), DungeonView,
│   │   │                # AdaptiveWorldDirector, Codex, Achievement, SaveManager, GameConfig
│   │   ├── renderer/    # TerminalRenderer, ScreenBuffer, PixelCanvas, PixelArt, DungeonArt, BossArt,
│   │   │                # PetArt, HeroLook, Element, CombatFx, WeaponFx, VictoryFx, DefeatFx, ColorPalette
│   │   ├── entities/    # Entity, Player, Enemy, Pet, enemies/{Goblin, Orc, Skeleton, Cerberus, Medusa,
│   │   │                # Hydra, Chimera, Cyclops, Minotaur, EnemyFactory}
│   │   ├── combat/      # CombatEngine, CombatAction, CombatResult, DamageCalculator, Ability,
│   │   │                # AbilityCatalog, ElementalAffinity, StatusEffect
│   │   ├── inventory/   # Inventory, Item, Potion, Weapon (32 senjata), Armor
│   │   ├── ai/          # EnemyAI, BossPhaseStance, EnemyDecisionPolicy, EnemyIntent, PlayerTendencyTracker
│   │   ├── analytics/   # PlayerTelemetry, EncounterTelemetry, FeatureExtractor, BayesianEstimator,
│   │   │                # DifficultyTier (8 tier), DifficultyController
│   │   └── input/       # InputHandler, InputAction
│   └── resources/sprites/  # hero, goblin, orc, skeleton (16x14) & 6 bos mitologi (20x15)
└── test/java/com/adaptiverpg/
    ├── combat/          # CombatEngineTest, ElementalCombatTest
    ├── analytics/       # BayesianEstimatorTest, DifficultyControllerTest, TelemetryDashboardTest
    ├── ai/              # EnemyAITest, BossPhaseTest
    ├── engine/          # AdaptiveWorldDirectorTest, CodexTest, AdminCheatTest
    ├── renderer/        # RendererTest
    └── integration/     # GameIntegrationTest
docs/
├── ARCHITECTURE.md
└── STATISTICAL_MODEL.md
```

## Rencana Fitur Mendatang

Berikut beberapa fitur yang rencananya akan masuk di pembaruan berikutnya:

1. Pilihan kelas karakter di awal permainan (seperti Ksatria, Penyihir, atau Pembunuh) supaya tiap run punya gaya main berbeda sejak lantai pertama.
2. Sistem tempa dan upgrade senjata memakai material drop dari monster, jadi senjata lama tetap bisa dipakai lebih lama dan tidak cuma bergantung pada toko.
3. Pohon skill sederhana saat naik level agar pemain bisa menentukan sendiri fokus status dan gaya tarungnya.
4. Ruang rahasia di balik dinding retak yang bisa dibuka kalau pemain jeli membaca pola ubin dungeon.
5. Jebakan lantai di peta eksplorasi seperti duri, ubin rapuh, dan panah dinding supaya eksplorasi tidak sekadar jalan dari musuh ke musuh.
6. Mode Daily Run dengan seed harian yang sama untuk semua pemain, cocok buat adu skor di papan rekor.
7. Tambahan musuh elit beraura khusus di stage dalam dengan pola slider lebih variatif dan peluang drop item langka.
8. Sistem racik ramuan campuran, misalnya menggabungkan bahan elemen untuk bikin penawar racun atau buff ketahanan sementara.
9. Evolusi pet setelah menemani pemain dalam sejumlah pertarungan, termasuk perubahan sprite dan bonus pasif baru.
10. Kejadian acak di tengah dungeon seperti pedagang keliling, altar berisiko tinggi, atau teka-teki singkat berhadiah peti.
11. Mode Boss Rush bagi pemain yang ingin langsung melawan 6 bos mitologi secara beruntun tanpa harus membersihkan peta dulu.
12. Dukungan beberapa slot simpanan (slot 1 sampai 3) agar pemain bisa mencoba build lain tanpa menimpa progres lama.
13. Pengaturan ulang tombol kontrol (keybinding) lewat file konfigurasi untuk pemain yang kurang cocok dengan tombol bawaan.
14. Mode kontras tinggi dan penanda simbol tambahan agar elemen tetap mudah dibedakan oleh pemain dengan kesulitan membedakan warna.
15. Ringkasan log pertarungan bos terakhir supaya pemain bisa meninjau ulang giliran mana yang membuat kalah.
16. Efek lingkungan tiap bioma, misalnya badai pasir yang mengganggu akurasi atau panas gunung api yang menguras HP secara perlahan.
17. Misi buruan singkat (bounty monster tertentu) di setiap stage sebagai sumber gold tambahan di luar peti harta.
18. Opsi papan rekor daring (opsional, tidak wajib) bagi pemain yang ingin membandingkan skor *Apollyon* dengan pemain lain.
19. Tambahan musik latar chiptune khusus untuk bioma lanjutan seperti Hutan Racun, Gua Kristal, Istana Petir, dan Dimensi Hampa.
20. Mode main bergantian lokal (hot-seat) di satu perangkat untuk adu skor atau gantian menghadapi bos bareng teman.

## Dokumentasi

- [Dokumentasi Arsitektur](docs/ARCHITECTURE.md)
- [Model Statistik Bayesian & Panduan Kalibrasi](docs/STATISTICAL_MODEL.md)

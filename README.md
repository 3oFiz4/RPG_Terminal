# Adaptive Terminal RPG — Mythic Labyrinth (Java 21 + Lanterna)

RPG berbasis terminal dengan sistem pertarungan bergiliran interaktif (*interactive turn-based*), dilengkapi layar ekstra lebar **148x42**, font **JetBrainsMono NF Thin** dengan detail mikropiksel *wedge* (`◢ ◣ ◤ ◥`), 2 peta petualangan, 6 Bos Mitologi dengan **Minotaur** sebagai Final Boss, efek suara chiptune 8-bit, serta inferensi Bayesian 8 tingkat kesulitan (*Noob* hingga *Apollyon*).

## Fitur Utama

- **Renderer Pixel-Art Layar Lebar (148x42 + JetBrainsMono NF Thin)**: `ScreenBuffer` beresolusi awal **148x42** dengan *double-buffering*, *delta cell diffing*, sprite 2D berdetail tinggi (**16x14** untuk karakter & monster, **20x15** untuk bos mitologi), detail *wedge* (`◢ ◣ ◤ ◥`), serta 3 mode rendering (`COLORED_BLOCKS`, `HALF_BLOCKS`, `PLAIN_ASCII`).
- **2 Tahap Peta & Lanskap Padang Rumput Pixelated**:
  - **Stage 1 — Verdant Pixel Meadow**: Padang rumput *pixelated* multi-warna, dinding batu berbayang, Kuil Penyembuh (`+`), Peti Harta (`T`), Kamp Musuh (`E`), bos **Cerberus** & **Medusa**, serta Portal (`>`) menuju Stage 2.
  - **Stage 2 — Tartarus Obsidian Labyrinth**: Labirin batu obsidian dengan rumput terkutuk, peti harta langka, bos **Hydra**, **Chimera**, **Cyclops**, dan takhta Final Boss **Minotaur** (`X`).
- **6 Bos Mitologi**: Hadapi **Cerberus**, **Medusa**, **Hydra**, **Chimera**, **Cyclops**, dan Final Boss **Minotaur (Lord of the Labyrinth)**, masing-masing dengan sprite 20x15 unik, taktik AI adaptif, dan drop perlengkapan legendaris.
- **Pertarungan Interaktif Multi-Tahap & Duel Slider Musuh**:
  - **Multi-Stage Strike Sliders**: Serangan pemain memunculkan **1 hingga 4 slider berurutan** dengan posisi zona **KUNING (Yellow Bar)** yang dinamis. Kecepatan, jumlah tahap, dan lebar zona kuning mengikuti estimasi Bayesian. Jika **semua tahap mengenai zona Kuning**, serangan menjadi **PERFECT ATTACK!** (`1.50x–1.65x` + Critical Terjamin).
  - **Slider & Parry Milik Musuh**: Musuh kini memiliki **slider serangan & refleks parry sendiri** yang ditampilkan di layar! Semakin tinggi tingkat kesulitan Bayesian, semakin presisi musuh mengarahkan kursornya ke zona Kuning (*Enemy Perfect* `1.32x` atau *Enemy Parry* `-45%` damage).
  - **Reactive Parry Slider**: Saat musuh menyerang balik, tekan `[SPACE]` tepat di atas **zona Kuning** untuk melakukan **PARRY** (-40% damage masuk).
  - **Animasi Pertarungan**: Gerakan *lunge*, proyektil tebasan / bola api, *hit flash*, dan popup damage melayang.
- **Inferensi Bayesian Adaptif Tanpa Tekanan Berlebih**:
  - Melacak **kecepatan keputusan menyerang** (*Decision Pace*), **seberapa sering pemain meleset pada slider** (*Slider Precision*), serta **kualitas pilihan keputusan** (*Decision Quality*: counterplay, timing heal/guard, menghindari aksi sia-sia).
  - Dilengkapi peredam anti-tekanan: kekalahan atau kemenangan tipis menurunkan tekanan kesulitan secara halus across 8 tier (**Noob → Amateur → Skilled → Pro → Advanced → Extreme → Demonic → Apollyon 2.30x**).
- **Hadiah Peti Harta Mengikuti Tingkat Kesulitan**: Membuka peti (`T`) pada tier lebih tinggi memberikan Gold & XP jauh lebih besar, ramuan langka (`Elixir of Clarity`, `Heroic Draught`), serta senjata/armor tingkat tinggi (`Runic Greatsword`, `Aegis Spear`, `Obsidian Mail`, `Mythril Fang`, `Minotaur Aegis`).
- **Senjata, Armor & Ramuan Baru**:
  - **Senjata**: `Basic Sword`, `Steel Blade`, `Runic Greatsword`, `Aegis Spear`, `Mythril Fang`.
  - **Armor**: `Iron Armor`, `Knight Plate`, `Obsidian Mail`, `Minotaur Aegis`.
  - **Ramuan**: `Health Potion`, `Greater HP Potion`, `Mana Potion`, `Elixir of Clarity`, `Heroic Draught`.
  - Tekan `[I]` untuk membuka Inventaris dan gunakan `[1-9]` untuk memakai ramuan atau memasang (*equip*) senjata & armor.
- **Efek Suara Chiptune 8-Bit**: Sintesis audio prosedural bawaan JDK (`javax.sound.sampled`) tanpa aset eksternal (tombol `[N]` untuk mute/unmute atau flag `--mute`).

## Persyaratan (Wajib Instal Font Terlebih Dahulu)

1. **Font `JetBrainsMono NFM Thin` / `JetBrainsMono NF Thin` (Wajib untuk Tampilan Optimal):**
   - Unduh dan instal paket **JetBrainsMono Nerd Font** (dari [nerdfonts.com](https://www.nerdfonts.com/font-downloads)), lalu pastikan varian **Mono (`JetBrainsMono NFM Thin`)** terinstal di sistem Anda sebelum menjalankan game.
   - Varian **`NFM` (Nerd Font Mono)** memastikan setiap ikon RPG, simbol *wedge* (`   `), dan *pill* Powerline (` `) memiliki lebar tepat 1 sel terminal sehingga tidak terpotong setengah di layar **148x42**. *(Game memiliki fallback ke `JetBrainsMono NF Thin` / `Consolas` / `Monospaced` jika belum terinstal.)*
2. **Java Development Kit (JDK) 21** atau lebih baru.
3. **Gradle 8.5+**.

## Cara Build & Menjalankan (Build & Run Instructions)

### Linux

```bash
# Verifikasi Java 21+ dan Gradle
java -version
gradle -version

# Jalankan build dan seluruh suite pengujian JUnit 5
gradle clean build test --console=plain

# Jalankan game
gradle run --console=plain
```

### macOS

```bash
# Instal JDK 21 & Gradle melalui Homebrew jika diperlukan
brew install openjdk@21 gradle

# Jalankan build dan pengujian
gradle clean build test --console=plain

# Jalankan game
gradle run --console=plain
```

### Windows (PowerShell / Windows Terminal)

```powershell
# Verifikasi Java 21+ dan Gradle
java -version
gradle -version

# Jalankan build dan seluruh suite pengujian JUnit 5
gradle clean build test --console=plain

# Jalankan game (otomatis membuka konsol terminal atau jendela emulator Swing 148x42 dengan font JetBrainsMono NF Thin)
gradle run --console=plain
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

# Jalankan tanpa suara (mute SFX)
gradle run --console=plain --args="--mute"
```

## Kontrol

| Tombol | Aksi |
| :--- | :--- |
| `W / A / S / D` atau Tombol Panah | Bergerak di peta eksplorasi |
| `1` – `9` | Pilih opsi menu / pertarungan / pakai item / *equip* senjata & armor |
| `Space` / `Enter` | Kunci *Strike Timing Meter* / lakukan *Parry* / Konfirmasi |
| `Esc` | Kembali / Batal |
| `I` | Buka / Tutup Inventaris & Perlengkapan |
| `V` | Simpan Permainan |
| `M` | Ganti Mode Rendering (`Colored Blocks` / `Half-Blocks` / `Plain ASCII`) |
| `F` | Ganti Mode Kesulitan (`ADAPTIVE` / `FIXED_*` hingga `FIXED_APOLLYON`) |
| `N` | Nyalakan / Matikan Efek Suara (SFX ON/OFF) |
| `Q` | Keluar dengan aman dan pulihkan kondisi terminal |

## Struktur Proyek

```text
src/
├── main/
│   ├── java/com/adaptiverpg/
│   │   ├── Main.java
│   │   ├── audio/       # SoundManager (sintesis chiptune 8-bit prosedural)
│   │   ├── engine/      # GameEngine, GameLoop, GameState, WorldMap (2 stage), SaveManager, GameConfig
│   │   ├── renderer/    # TerminalRenderer (148x42 + JetBrainsMono NF Thin), ScreenBuffer, Sprite, SpriteLoader, ColorPalette
│   │   ├── entities/    # Entity, Player, Enemy, enemies/{Goblin, Orc, Skeleton, Cerberus, Medusa, Hydra, Chimera, Cyclops, Minotaur, EnemyFactory}
│   │   ├── combat/      # CombatEngine, CombatAction, CombatResult, DamageCalculator, Ability, AbilityCatalog
│   │   ├── inventory/   # Inventory, Item, Potion, Weapon, Armor
│   │   ├── ai/          # EnemyAI (termasuk MythicBossPolicy), EnemyDecisionPolicy, EnemyIntent, PlayerTendencyTracker
│   │   ├── analytics/   # PlayerTelemetry, EncounterTelemetry, FeatureExtractor, BayesianEstimator, DifficultyTier (8 tier), DifficultyController
│   │   └── input/       # InputHandler, InputAction
│   └── resources/sprites/  # hero, goblin, orc, skeleton (16x14) & 6 bos mitologi (20x15)
└── test/java/com/adaptiverpg/
    ├── combat/          # CombatEngineTest
    ├── analytics/       # BayesianEstimatorTest, DifficultyControllerTest
    ├── ai/              # EnemyAITest
    ├── renderer/        # RendererTest
    └── integration/     # GameIntegrationTest
docs/
├── ARCHITECTURE.md
└── STATISTICAL_MODEL.md
```

## Dokumentasi

- [Dokumentasi Arsitektur](docs/ARCHITECTURE.md)
- [Model Statistik Bayesian & Panduan Kalibrasi](docs/STATISTICAL_MODEL.md)

# Game Design Document (GDD) - RPG Terminal: Mythic Labyrinth

# 1. Konsep dan desain tingkat tinggi

1. Apa judul game yang bisa menggambarkan gameplay dan gaya visualnya?

> RPG Terminal: Mythic Labyrinth. Ini adalah game RPG penjelajahan dungeon (*dungeon crawler*) berbasis giliran dengan gaya *pixel art* yang berjalan langsung di dalam terminal. Pertarungannya menggabungkan pengambilan keputusan berbasis giliran dengan ketepatan waktu (*real-time timing*), seperti slider serangan bertahap dan *parry* reaktif, yang didukung oleh AI adaptif yang menyesuaikan diri dengan cara main Anda.

2. Jika game ini dijelaskan dalam satu atau dua kalimat singkat soal keunggulannya, seperti apa kira-kira?

> Game dungeon crawler bergaya pixel art yang ringan dan jalan di dalam terminal, lengkap dengan fitur *parry* reaktif, pertarungan elemen, serta AI adaptif yang mempelajari strategi Anda selama bermain.

3. Apa saja genre game ini?

> Turn-based RPG, *Dungeon Crawler* (DRPG), *Roguelite*.

4. Siapa target audiensnya?

> Developer perangkat lunak, pengguna terminal, dan penggemar RPG retro dari berbagai umur yang suka game cepat dan mengandalkan skill. Game ini bisa dijalankan langsung dari command line, atau lewat paket distribusi ringan buat pengguna yang tidak mau repot setting terminal secara manual.

5. Apa yang bikin game ini menonjol dan beda dari game lainnya?

> Sebagian besar game modern mengharuskan pemain download aset lebih dari 1 GiB dan menjalankan engine game yang berat. RPG Terminal berjalan langsung di terminal dengan pixel art berwarna ukuran 148x42, pencahayaan obor yang berkedip-kedip, dan audio 8-bit klasik yang dihasilkan secara prosedural. Dari sisi gameplay, game ini memadukan pertarungan berbasis giliran dengan sistem difficulty adaptif dan pengarah dunia adaptif. Musuh bakal mengamati kebiasaan Anda, membalas langkah favorit Anda, sementara dungeon menyesuaikan jumlah shrine penyembuhan, peti harta, dan ambush berdasarkan performa Anda.

# 2. Desain produk

1. Siapa karakter yang dimainkan?

> Seorang petualang tunggal yang terjebak di dalam labirin mitologi yang terus berulang. Untuk bertahan hidup dan melewatinya, pemain harus menjelajah, mengumpulkan gear yang lebih bagus, menguasai timing saat bertarung, serta menyesuaikan strategi ketika musuh mulai membaca kebiasaan bermain.

2. Fantasi apa yang ditawarkan game ini ke pemain?

> Penjelajahan dungeon bernuansa abad pertengahan yang kelam: menyusuri ruangan diterangi obor dengan senjata dan magic berelemen, menghadapi makhluk-makhluk mitologi, serta meraih kemenangan lewat perencanaan yang cermat dan refleks yang cepat.

3. Emosi apa yang diharapkan dirasakan oleh pemain saat bermain?

> Ketegangan, ambisi, adrenalin, dan rasa lega. Game ini didesain supaya pemain tidak bisa main asal-asalan. Tiap giliran menuntut pemain untuk baca niat musuh, melakukan parry di waktu yang pas, atau memutuskan mau terus maju atau balik ke tempat penyembuhan. Waktu boss dengan berbagai fase akhirnya dikalahkan, kemenangan terasa sangat memuaskan.

4. Apa yang membuat pemain tetap betah bermain?

> Kontrol utamanya sederhana (pergerakan `WASD`, pilihan aksi pertarungan yang jelas, serta timing bar visual), sementara kelemahan elemen, combo efek status, Perfect Attack, dan Parry kasih ruang untuk terus meningkatkan kemampuan. Selain itu, AI adaptif mengatur perilaku musuh dan tekanan labirin ke dalam 8 tier tingkat kesulitan (*Noob* sampai *Apollyon*). Kekalahan akan mereset progres run dari awal, jadi setiap pertarungan terasa sangat berarti.

5. Bagaimana tampilan dan nuansa visual game ini?

> Pixel art retro pada grid terminal ukuran 148x42. Obor di dinding tampak berkedip, lantai yang jauh memudar ke dalam kegelapan, dan sprite karakter utama berubah mengikuti senjata serta armor yang sedang dipakai.

6. Bagaimana hal tersebut mendukung pengalaman bermain?

> Visual dungeon abad pertengahan di dalam terminal sederhana menciptakan suasana yang tegas dan cukup menegangkan. Tidak ada cutscene yang mengganggu atau tampilan yang terlalu ramai; cuma ada Anda, peta, dan musuh di depan Anda. Karena layout-nya bersih, pemain bisa paham aturan dengan cepat dan tetap fokus ke pertarungan.

7. Gambarkan dunia game ini dari sudut pandang pemain.

> Sebuah labirin dengan beragam *biome* yang dihuni makhluk dan boss dari mitologi kuno (Medusa, Hydra, Minotaur, Chimera, Cerberus, Cyclops). Pemain akan melewati 8 tema biome: *Sand Desert, Ice Realm, Volcano, Poison Forest, Cursed Graveyard, Crystal Cave, Thunder Palace,* dan *Void Dimension*. Setiap biome punya palet warna, kecenderungan elemen, dan jenis musuh sendiri-sendiri.

8. Bagaimana model monetisasinya?

> Gratis dan *open source* (*Free and Open Source* / FOSS). Tidak cari untung, bebas dari iklan, *microtransaction*, ataupun *paywall*.

9. Di platform apa game ini bisa dimainkan?

> PC atau laptop berbasis Windows, Linux, maupun macOS yang bisa menjalankan terminal emulator atau jendela terminal Java Swing.

10. Teknologi apa yang digunakan?

> Bahasa pemrograman Java murni (JDK 21) dengan library Lanterna untuk render terminal dan Swing, Gradle untuk proses build dan distribusi, serta sintesis audio Java untuk menghasilkan BGM dan SFX 8-bit secara prosedural.

11. Berapa lama waktu yang dibutuhkan buat menamatkan game ini?

> Berdasarkan playtest developer, menyelesaikan alur utama labirin pada tingkat kesulitan adaptif butuh waktu sekitar 1 jam dalam satu run yang bagus. Waktu aslinya tergantung seberapa cepat pemain beradaptasi dengan kurva difficulty, dan stage lanjutan yang dihasilkan secara acak setelah peta utama bikin permainan berlanjut tanpa batas.

# 3. Desain rinci dan sistem permainan

1. Bagaimana objek di dalam game dan tindakan pemain membentuk loop permainan?

> - **Pertarungan berbasis giliran:** Baca niat dan elemen musuh, pilih aksi (*Attack, Skill, Defend, Potion*), selesaikan slider serangan bertahap, parry serangan balik musuh, lalu lihat hasil efek status dan serangan bantuan dari *pet*.
> - **Penjelajahan dungeon:** Bergerak melintasi ruangan yang diterangi obor, hadapi musuh, buka peti (`T`) buat dapat Gold dan EXP, pulihkan HP/MP di Shrine (`+`), beli senjata atau tetaskan telur misteri di Shop (`[P]`), dan kalahkan boss biome untuk membuka stage berikutnya.
> - **Run dan reset:** Seperti *Minesweeper* atau game *roguelike* klasik, satu keputusan salah bisa mengakhiri sesi bermain dan mereset progres run. Pengetahuan pemain, timing, serta catatan Codex dan achievement tetap tersimpan.

2. Mengapa loop ini menarik?

> Pemain tidak bisa cuma mengandalkan satu strategi yang sama sepanjang permainan. Pertarungan awal masih lumayan santai, tapi setelah sekitar 10 menit main, AI mulai mencatat kebiasaan Anda dan memberi perlawanan terhadap langkah yang diulang-ulang. Pemain harus paham matchup elemen, atur pemakaian MP dan potion, waspada sama perubahan fase boss, serta tetap jaga timing waktu menyerang dan parry.

3. Bagaimana hal ini mendukung tujuan pemain?

> Karena AI bereaksi terhadap kebiasaan bermain, pemain didorong untuk coba bermacam taktik. Kalau kalah, pemain bisa buka Telemetry Dashboard (`[T]`) untuk lihat alasan kenapa AI berhasil meng-counter strategi mereka, lalu diperbaiki pada run berikutnya.

4. Hasil atau pencapaian apa yang diharapkan muncul dari pemain?

> Diharapkan setidaknya ada satu pemain di luar tim developer yang bisa menamatkan seluruh labirin, terutama di tier adaptif tinggi seperti *Apollyon*, tanpa reset atau pakai exploit. Karena perilaku musuh makin tajam seiring dalamnya labirin, menamatkan game ini diharapkan terasa seperti pencapaian yang benar-benar memuaskan.

5. Bagaimana pemain bergerak di dalam game, baik secara harfiah maupun perkembangan skill, dari awal sampai akhir?

> Secara harfiah, pemain bergerak di atas grid peta pakai tombol `WASD` atau tombol panah (dengan opsi klik mouse di tombol UI). Pemain menghampiri musuh untuk bertarung, mengunjungi Healing Shrine untuk pulihkan HP/MP, pakai shop buat beli gear dan pet, dan masuk ke portal stage berikutnya setelah mengalahkan boss.
>
> Secara perkembangan skill, pemain mulai dari belajar timing bar dan kecocokan elemen dasar, terus lanjut ke pengelolaan efek status serta sinergi dengan pet, hingga akhirnya bisa baca pola boss adaptif berfase ganda di bawah tekanan tingkat kesulitan yang tinggi.

6. Apa tujuan jangka pendek dan jangka panjang pemain (tersurat maupun tersirat)?

> - **Jangka pendek (tersurat):** Bertahan hidup di pertarungan saat ini, melakukan Perfect Attack dan Parry, kumpulkan Gold, EXP, dan item, menetaskan pet dari Mystery Egg, serta sampai ke Healing Shrine berikutnya.
> - **Jangka panjang (tersurat):** Mengalahkan keenam Mythological Boss, menamatkan labirin utama, dan lanjut ke stage acak tanpa batas.
> - **Jangka panjang (tersirat):** Melengkapi Bestiary dan Codex Koleksi (`[C]`: 32+ senjata, 6/6 pet, 10 achievement) serta menaklukkan tier kesulitan *Apollyon*.

# 4. Sistem dan arsitektur game

1. Sistem apa saja yang dibutuhkan untuk membangun game ini? Mana yang internal dan mana yang langsung dipakai pemain?

> **Sistem internal (berjalan di belakang layar):**
>
> - **Estimator Skill Bayesian (`BayesianEstimator` dan `PlayerSkillModel`):** Mengukur efisiensi pertarungan, akurasi slider serangan, tingkat keberhasilan parry, serta kualitas keputusan pemain buat menempatkannya di 8 tingkat kesulitan (*Noob* sampai *Apollyon*).
> - **Pengarah Dunia Adaptif (`AdaptiveWorldDirector`):** Memakai hasil estimasi skill untuk menyesuaikan generate labirin, seperti mengatur jumlah shrine, ekonomi peti harta, drop rate potion, serta penempatan ambush musuh elite.
> - **Pelacak Kecenderungan Musuh (`EnemyAI` dan `PlayerTendencyTracker`):** Mencatat aksi yang sering diulang pemain (Attack, Skill, Defend, Potion) lalu memilih counter taktis. Sistem ini dipisahkan dari pengendali difficulty utama.
> - **Generator Stage Acak:** Pakai *seed* yang konsisten buat stage setelah peta utama supaya proses save/load tetap stabil sementara stat musuh terus scaling.
> - **Renderer Layar Efisien (`ScreenBuffer` dan `TerminalRenderer`):** Membandingkan grid layar 148x42 antar frame dan cuma render ulang cell yang berubah agar tampilan terminal tidak flicker.
>
> **Sistem yang berinteraksi langsung dengan pemain:**
>
> - **Combat Engine Interaktif:** Pilihan giliran, Multi-Stage Strike Slider, Reactive Parry Slider, Kelemahan Elemen (`1.5x` / `0.7x`), serta 5 Efek Status (*Burn, Freeze, Poison, Shock, Void*).
> - **Gear, Shop, dan Pet Gacha (`[P]`):** Lebih dari 32 senjata (termasuk senjata terinspirasi Nusantara seperti *Keris Sakti*, *Kujang Pusaka*, dan *Gada Rujakpolo*), 4 tier armor, 6 jenis potion, serta 6 pet yang bisa ditetaskan (*Ice Dragon, Fire Dragon, Phoenix, Thunder Tiger, Shadow Wolf, Demon Cobra*).
> - **Dashboard Telemetri dalam Game (`[T]`):** Menampilkan laporan visual ringkas (*Rapor*) berisi rating skill berbintang, bar akurasi parry dan slider, distribusi pilihan aksi, serta peringatan pengulangan tindakan; tekan `[D]` untuk buka tampilan analisis lengkap (grafik skill dari waktu ke waktu dan log counter AI).
> - **Bestiary, Codex, dan Achievement (`[C]`):** Mencatat senjata yang ditemukan, pet yang ditetaskan, boss yang dikalahkan, serta 10 achievement permanen. Pada mode layar lebar, senjata dan achievement ditampilkan dalam bentuk kartu 5 kolom yang bisa di-scroll, lengkap dengan icon medali senjata dan 10 emblem achievement 8x8 (tampak redup kalau belum kebuka).
> - **Save/Load dan Pengaturan Audio:** Penyimpanan progres run dan Codex secara permanen, dilengkapi BGM dan SFX 8-bit (`[N]` buat mute).

2. Bagaimana cara kerja Boss Adaptif Berfase Ganda?

> Masing-masing dari 6 Mythological Boss (*Medusa, Hydra, Minotaur, Chimera, Cerberus, Cyclops*) nge-drop senjata legendaris dan membuka salah satu dari 8 Boss Legacy Skill. Waktu HP boss berada di `<= 50%`, boss masuk Fase 2, ganti elemen utamanya, dan memilih *stance* counter berdasarkan aksi yang paling sering Anda pakai di Fase 1:
>
> - **Counter-Parry Stance** (lawan spam *Attack*): Memantulkan 15% physical damage dan menaikkan peluang parry boss.
> - **Spellbreaker Stance** (lawan spam *Skill*): Fokus mengganggu penggunaan sihir dan menguras MP lebih banyak.
> - **Shieldbreaker Stance** (lawan spam *Defend*): Memakai serangan pemecah pertahanan dan dapat tambahan `+22% ATK`.
> - **Blood Pressure Stance** (lawan spam *Potion*): Mengurangi efek healing potion sebesar `-35%` dan menyerang lebih agresif.

3. Bagaimana Elemen dan Efek Status bikin pertarungan lebih dalam?

> Musuh di setiap biome punya kelemahan dan resistensi elemen, menerima `1.5x` damage dari elemen kelemahannya dan `0.7x` dari elemen yang bisa ditahannya (contohnya, Api menghasilkan `1.5x` damage di *Ice Realm*, dan Es menghasilkan `1.5x` di *Volcano*). Lima efek status elemen kasih efek tambahan:
>
> - **Burn:** Memberikan damage api berkelanjutan (DoT) setiap giliran.
> - **Freeze:** Bikin musuh melewati gilirannya.
> - **Poison:** Memberikan damage racun yang menumpuk hingga 4 stack.
> - **Shock:** Melemahkan parry musuh, memperlebar window parry pemain, dan berpotensi stun.
> - **Void:** Menurunkan pertahanan musuh (`DEF -35%`).

# 5. Interaktivitas dan pengalaman UI/UX

1. Bagaimana berbagai bentuk interaktivitas dipakai?

> - **Aksi / Feedback:** Animasi tebasan senjata (`WeaponFx`), partikel elemen (`CombatFx`), screen shake, efek musuh menghilang, serta SFX 8-bit di tiap pukulan, Perfect Attack, dan Parry.
> - **Kognitif jangka pendek:** Membaca telegraph niat musuh, menghentikan 1–4 slider serangan berurutan pas di Zona Kuning, serta tekan `[SPACE]` waktu musuh menyerang untuk kurangi damage sebesar 40%.
> - **Kognitif jangka panjang:** Mengatur Gold, MP, dan potion sepanjang lantai labirin, gonta-ganti senjata elemen biar cocok dengan biome, serta menyesuaikan persiapan sebelum boss masuk Fase 2.
> - **Emosional:** Ketegangan akibat risiko progres reset dari awal, ruangan remang-remang diterangi obor, dan AI yang belajar pola bermain, diimbangi layar Victory dengan kembang api (`VictoryFx`) saat berhasil menang.
> - **Sosial / Budaya:** Berbagi build game open source, membandingkan run tier *Apollyon* dan grafik Telemetry, serta memadukan mitologi klasik dengan senjata bernuansa Indonesia/Nusantara (*Keris Sakti*, *Kujang Pusaka*, *Gada Rujakpolo*).

2. Apa yang dilakukan pemain dari waktu ke waktu, dan seperti apa tampilan UI utamanya?

> Saat menjelajah, pemain menyusuri labirin yang diterangi obor dengan minimap dan HUD langsung. Ketika pertarungan mulai, tampilan pindah ke layar pertarungan berikut:

```text
+------------------------------------------------------------------------------+
|  STAGE 2: ICE REALM  |  HP: 140/160  MP: 45/60  GOLD: 210  |  TIER: TACTICAL |
+------------------------------------------------------------------------------+
|                                       |                                      |
|       [ HERO PIXEL SPRITE ]           |        [ HYDRA - PHASE 2 ]           |
|       Weapon: Fire Katana             |        HP: ████████░░░░ 62%          |
|       Pet: Phoenix (Active)           |        Affinity: ICE | Status: BURN  |
|                                       |        Intent: Heavy Strike (34 DMG) |
+---------------------------------------+--------------------------------------+
|  STRIKE SLIDER (Stage 2/3):  [========|===▓▓▓===|========]  Press [SPACE]!   |
|  LOG: > Perfect Stage 1! Enemy burned for 12 DMG. Phoenix heals +8 HP.       |
+------------------------------------------------------------------------------+
|  [1] ATTACK   [2] SKILLS   [3] DEFEND   [4] POTIONS   [T] TELEMETRY  [C] CODEX
+------------------------------------------------------------------------------+
```

# 6. Arah audio-visual dan aksesibilitas

1. Bagaimana game ini menghadirkan visual yang kaya di dalam terminal?

> Game ini dirender pada grid 148x42 memakai **font JetBrainsMono Nerd Font Mono (NFM Thin)** supaya icon RPG dan bentuk dekoratif tampil rapi dalam satu cell karakter. UI-nya pakai palet warna abad pertengahan yang hangat (background ungu gelap, teks warna perkamen, serta border perunggu/emas), kotak bergaris tebal dengan sudut berbentuk berlian (`━`, `┃`, `◆`), dan tombol aksi bernuansa lempeng batu. Tampilan karakter utama (`HeroLook`) berubah secara dinamis mengikuti 15 gaya senjata dengan warna bilah berelemen dan 3 tier armor visual (menambahkan pelindung bahu, jambul helm, dan glow aura pertarungan di tier tinggi). Untuk kompatibilitas berbagai jenis terminal, pemain bisa pilih 3 mode tampilan lewat CLI flag:
>
> - `COLORED_BLOCKS` (default): Pakai 2 kolom terminal untuk tiap piksel biar bentuk pixel art tampak mendekati kotak.
> - `HALF_BLOCKS` (`--half-block`): Pakai karakter `▀` (`\u2580`) untuk menampung 2 baris piksel vertikal dalam 1 baris terminal.
> - `PLAIN_ASCII` (`--ascii`): Tampilan teks ASCII berwarna sederhana sebagai fallback buat terminal dasar atau monokrom.

2. Bagaimana arah audionya?

> BGM 8-bit chiptune yang dihasilkan secara prosedural (`MusicPlayer`) dengan 8 track (*Menu, Desert, Ice, Volcano, Combat,* dan *3 tema Boss*), masing-masing punya 4 variasi melodi, ditambah SFX dengan pitch-shift (`SoundManager`). Audio bisa di-mute kapan saja pakai tombol `[N]` atau flag `--mute`.

3. Apakah tersedia mode alternatif atau opsi aksesibilitas?

> - **Kontrol:** Dukungan penuh keyboard (`WASD`, tombol panah, hotkey) ditambah tombol UI yang bisa diklik serta scroll roda mouse di Codex.
> - **Override difficulty:** Kalau pemain mau coba benchmark tetap tanpa sistem adaptif, tingkat kesulitan bisa dikunci pakai CLI flag seperti `--fixed-extreme` atau `--fixed-apollyon`.
> - **Mode bonus Arcade (*Reruntuhan Bara*):** Mini-game aksi top-down berbasis Swing (`gradle arcade`) dengan 4 biome, 6 senjata, merchant, dan boss penjaga buat sesi main yang lebih singkat.

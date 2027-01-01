# Game Design Document (GDD) - RPG Terminal: Mythic Labyrinth

# 1. High-level concept and design

1. What is the game title that communicates the gameplay and the style of the game?

> RPG Terminal: Mythic Labyrinth. It is a turn-based pixel-art dungeon RPG (DRPG) that runs inside your terminal. Combat mixes turn-based decisions with real-time timing (multi-stage strike sliders and reactive parrying), backed by a Bayesian AI that adapts to how you play.

2. If this game were tweeted in one or two sentences at most that describe the game and why it is fun, what would it be?

> A lightweight, pixel-art turn-based dungeon crawler that runs in your terminal, with reactive parrying, elemental combat, and a Bayesian AI that adapts to your strategy as you play.

3. Genre(s)?

> Turn-based RPG, Dungeon Crawler (DRPG), Roguelite.

4. Target Audience?

> Developers, terminal users, and retro RPG fans of all ages who like fast, skill-based games. You can run it straight from the command line, or use a lightweight distribution package if you don't want to set up a terminal manually.

5. What makes this game stand out? How is it different from any other?

> Most modern games expect you to download 1+ GiB of assets and deal with heavy engine overhead. RPG Terminal runs directly in your terminal with colorful 148x42 pixel art, flickering torchlight, and procedural 8-bit chiptune audio. On the gameplay side, it pairs turn-based combat with a Bayesian Adaptive Difficulty engine and an Adaptive World Director. Enemies track your habits, counter your favorite moves, and the dungeon adjusts its shrines, chests, and ambushes based on how well you are doing.

# 2. Product design

1. Who is the Player?

> A lone adventurer trapped in a looping mythic dungeon. To survive and get through it, you have to explore, collect better gear, nail your combat timing, and adjust when enemies start countering your habits.

2. What is the fantasy the game grants the Player?

> A dark-medieval dungeon crawl: exploring torchlit rooms with elemental weapons and magic, fighting mythological beasts, and winning through careful planning and quick timing.

3. What emotions are expected from the Player while playing this game?

> Stress, ambition, adrenaline, and relief. The game is tuned so you cannot play on autopilot. Every turn asks you to read enemy intent, time a parry, or decide whether to push forward or head back to a healing shrine. When a multi-phase boss finally goes down, the payoff feels earned.

4. What keeps the player engaged?

> The core controls are simple (WASD movement, clear combat actions, visual timing bars), while elemental weaknesses, status combos, Perfect Attacks, and Parries give you room to improve. On top of that, the Bayesian AI scales enemy behavior and dungeon pressure across 8 tiers (*Noob* to *Apollyon*). Dying resets your run's progress, so every fight matters.

5. What is the "look and feel" of the game?

> Retro pixel art on a 148x42 terminal grid. Wall torches flicker, distant tiles fade into darkness, and the hero's sprite changes to match your equipped armor and weapon.

6. How does this support the player's experience?

> Medieval dungeon visuals inside a plain terminal give the game a stark, slightly tense mood. There are no cutscenes or visual clutter, just you, the map, and the enemy in front of you. Because the layout is clean, you learn the rules quickly and stay focused on the fight.

7. Describe the game world in player-relevant terms.

> A multi-biome labyrinth filled with creatures and bosses from old mythology (Medusa, Hydra, Minotaur, Chimera, Cerberus, Cyclops). You move through 8 biome themes: *Sand Desert, Ice Realm, Volcano, Poison Forest, Cursed Graveyard, Crystal Cave, Thunder Palace,* and *Void Dimension*. Each biome has its own color palette, elemental affinities, and enemies.

8. Monetization?

> Free and Open Source (FOSS). Not for profit, with no ads, microtransactions, or paywalls.

9. Platform?

> Windows, Linux, or macOS PC/laptop capable of running a terminal emulator or a JVM Swing terminal window.

10. Technology?

> Pure Java (JDK 21) with Lanterna for terminal and Swing rendering, Gradle for builds and distribution, and procedural Java audio synthesis for 8-bit chiptune BGM and SFX.

11. How long to complete the game?

> From developer playtesting, clearing the main dungeon progression on adaptive difficulty takes about 1 hour on a good run. Actual time depends on how fast you adapt to the Bayesian difficulty curve, and procedural stages after the main maps keep the game going indefinitely.

# 3. Detailed and game systems design

1. How do game objects and the player's actions form loops?

> - **Turn-by-turn combat:** Read enemy intent and elemental affinity, pick an action (*Attack, Skill, Defend, Potion*), run through the multi-stage strike slider, parry the enemy's counterattack, and watch status effects and pet follow-ups resolve.
> - **Dungeon exploration:** Move through torchlit rooms, duel enemies, open chests (`T`) for Gold and EXP, heal HP/MP at Shrines (`+`), buy weapons or hatch mystery pet eggs at the Shop (`[P]`), and beat the biome Boss to open the next stage.
> - **Run and reset:** Like *Minesweeper* or traditional roguelikes, one bad call can end a run and reset your progress. Your own knowledge, timing, and Codex/Achievement unlocks carry over.

2. Why is this engaging?

> You cannot rely on one strategy for the whole game. Early fights are forgiving, but 10 minutes in, the AI has logged your habits and starts punishing repetition. You have to read elemental matchups, manage MP and potions, watch for boss phase shifts, and still hit your Perfect Attacks and Parries.

3. How does this support the player's goals?

> Because the AI reacts to your habits, it pushes you to try different tactics. If you lose, you can open the Telemetry Dashboard (`[T]`) to see why the AI countered you and adjust on your next run.

4. What emergent results do you expect/hope to see?

> I want to see at least one player outside the dev team clear the whole dungeon, especially on higher adaptive tiers like *Apollyon*, without resets or exploits. Because enemy behavior gets sharper the deeper you go, finishing a run should feel like finally putting down a heavy weight.

5. How does the player move through the game, literally and figuratively, from tutorial to end?

> Literally, you move on a grid with `WASD` or arrow keys (with optional mouse clicks on UI buttons). You walk into enemies to duel them, visit Healing Shrines to restore HP/MP, use the shop for gear and pets, and step through Stage Portals after beating a Boss.
>
> Figuratively, you start out learning the timing bars and basic elemental matchups, then move into managing status effects and pet synergies, and eventually learn to read multi-phase adaptive bosses under high Bayesian pressure.

6. What are their short-term and long-term goals (explicit or implicit)?

> - **Short-term (explicit):** Survive the current fight, land Perfect Attacks and Parries, gather Gold, EXP, and items, hatch Pets from Mystery Eggs, and reach the next Healing Shrine.
> - **Long-term (explicit):** Beat all 6 Mythological Bosses, clear the main dungeon, and push into endless procedural stages.
> - **Long-term (implicit):** Fill out the Bestiary and Collection Codex (`[C]`: 32+ weapons, 6/6 pets, 10 achievements) and beat the *Apollyon* difficulty tier.

# 4. Game systems and architecture

1. What systems are needed to make this game? Which ones are internal (simulation) and which does the player interact with?

> **Internal / simulation systems:**
>
> - **Bayesian Skill Estimator (`BayesianEstimator` and `PlayerSkillModel`):** Measures combat efficiency, slider accuracy, parry rate, and decision quality (using warmup, tempering, and recency decay) to place the player across 8 difficulty tiers (*Noob* to *Apollyon*).
> - **Adaptive World Director (`AdaptiveWorldDirector`):** Uses the Bayesian skill estimate to tune dungeon generation, changing shrine frequency, chest economy, potion drops, and elite ambush placement.
> - **Enemy Decision and Tendency Tracker (`EnemyAI` and `PlayerTendencyTracker`):** Tracks which actions you repeat (Attack, Skill, Defend, Potion) and picks tactical counters. This is kept separate from the Bayesian difficulty controller.
> - **Procedural Stage Generator:** Uses deterministic seeds for stages past the core maps so save/load stays consistent while enemy stats keep scaling.
> - **Double-Buffered Delta Renderer (`ScreenBuffer` and `TerminalRenderer`):** Compares the 148x42 cell grid between frames and only redraws changed cells to prevent terminal flicker.
>
> **Player-facing systems:**
>
> - **Interactive Combat Engine:** Turn selection, Multi-Stage Strike Sliders, Reactive Parry Slider, Elemental Weaknesses (`1.5x` / `0.7x`), and 5 Status Effects (*Burn, Freeze, Poison, Shock, Void*).
> - **Equipment, Shop, and Pet Gacha (`[P]`):** 32+ weapons (including Nusantara-inspired gear like *Keris Sakti*, *Kujang Pusaka*, and *Gada Rujakpolo*), 4 armor tiers, 6 potion types, and 6 hatchable Pets (*Ice Dragon, Fire Dragon, Phoenix, Thunder Tiger, Shadow Wolf, Demon Cobra*).
> - **In-Game Telemetry Dashboard (`[T]`):** Opens a concise visual summary report (*Rapor*) showing your star-rated skill tier, parry/slider accuracy bars, action distribution, and repetition warnings; press `[D]` to toggle the full detailed Bayesian dashboard (skill curve over time, posterior distribution, and AI counter logs).
> - **Bestiary, Codex, and Achievements (`[C]`):** Tracks discovered weapons, hatched pets, defeated bosses, and 10 persistent achievements. In wide graphic mode, weapons and achievements render as scrollable 5-column cards with pixel-art weapon medals and 10 custom 8x8 achievement emblems (dimmed while locked).
> - **Save/Load and Audio Controls:** Persistent run and codex saves, plus procedural 8-bit chiptune BGM and SFX (`[N]` to mute).

2. How do Multi-Phase Adaptive Bosses work?

> Each of the 6 Mythological Bosses (*Medusa, Hydra, Minotaur, Chimera, Cerberus, Cyclops*) drops a legendary weapon and unlocks one of 8 Boss Legacy Skills. At `<= 50%` HP, the boss enters Phase 2, switches its elemental affinity, and picks a counter-stance based on what you used most in Phase 1:
>
> - **Counter-Parry Stance** (against *Attack* spam): Reflects 15% physical damage and raises boss parry chance.
> - **Spellbreaker Stance** (against *Skill* spam): Focuses on magic disruption and drains extra MP.
> - **Shieldbreaker Stance** (against *Defend* spam): Uses guard-breaking strikes and gains `+22% ATK`.
> - **Blood Pressure Stance** (against *Potion* spam): Cuts potion healing by `-35%` and attacks aggressively.

3. How do Elemental Affinities and Status Effects deepen combat?

> Enemies in each biome have elemental affinities, taking `1.5x` damage from weaknesses and `0.7x` from resistances (for example, Fire deals `1.5x` in the Ice Realm, and Ice deals `1.5x` in the Volcano). Five elemental statuses add extra effects:
>
> - **Burn:** Fire damage over time (DoT) each turn.
> - **Freeze:** Skips the enemy's turn.
> - **Poison:** Stacking toxic DoT, up to 4 stacks.
> - **Shock:** Weakens enemy parries, widens your parry window, and can stun.
> - **Void:** Lowers enemy defense (`DEF -35%`).

# 5. Interactivity and moment-to-moment UX

1. How are different kinds of interactivity used?

> - **Action / Feedback:** Weapon slash animations (`WeaponFx`), elemental particles (`CombatFx`), screen shake, enemy dissolve effects, and 8-bit SFX on every hit, Perfect Attack, and Parry.
> - **Short-term cognition:** Reading enemy intent telegraphs, timing 1-4 sequential strike sliders to hit the Yellow Zone, and pressing `[SPACE]` on incoming attacks to cut damage by 40%.
> - **Long-term cognition:** Managing Gold, MP, and potions across a floor, swapping elemental weapons to match the biome, and adjusting your setup before a Boss hits Phase 2.
> - **Emotional:** Tension from run-reset stakes, dim torchlit rooms, and an AI that learns your patterns, balanced by the fireworks Victory screen (`VictoryFx`) when you win.
> - **Social / Cultural:** Sharing FOSS builds, comparing *Apollyon* runs and Telemetry graphs, and mixing classical mythology with Indonesian/Nusantara weapons (*Keris Sakti*, *Kujang Pusaka*, *Gada Rujakpolo*).

2. What is the player doing moment-to-moment, and what does the primary UX look like?

> While exploring, you walk through a torchlit dungeon with a live minimap and HUD. Starting a fight switches to the combat screen:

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

# 6. Audio-visual direction and accessibility

1. How does the game achieve rich visuals inside a terminal?

> It renders onto a 148x42 grid using **JetBrainsMono Nerd Font Mono (NFM Thin)** so RPG icons and Powerline shapes fit cleanly into 1-cell widths. The UI uses a warm dark-medieval RGB palette (deep plum background, parchment text, bronze/gold borders), heavy-line boxes with diamond corners (`━`, `┃`, `◆`), and stone-slab tinted action buttons. Dynamic hero rendering (`HeroLook`) updates the hero's sprite across 15 weapon styles with elemental blade colors and 3 visual armor tiers (adding pauldrons, a helmet plume, and a combat aura glow at higher tiers). For compatibility across different terminals, you can switch between 3 rendering modes with CLI flags:
>
> - `COLORED_BLOCKS` (default): 2 terminal columns per visual pixel for near-square pixel art.
> - `HALF_BLOCKS` (`--half-block`): Uses Unicode `▀` (`\u2580`) to pack 2 vertical pixel rows into 1 terminal row.
> - `PLAIN_ASCII` (`--ascii`): Plain colored ASCII fallback for basic or monochrome terminals.

2. What is the audio direction?

> Procedural 8-bit chiptune BGM (`MusicPlayer`) with 8 tracks (*Menu, Desert, Ice, Volcano, Combat,* and *3 Boss themes*), each with 4 melody variations, plus pitch-shifted SFX (`SoundManager`). You can mute audio anytime with `[N]` or `--mute`.

3. Are there alternate modes or accessibility options?

> - **Controls:** Full keyboard support (`WASD`, arrow keys, hotkeys) plus clickable mouse UI buttons and mouse-wheel scrolling in the Codex.
> - **Difficulty overrides:** If you want a fixed benchmark instead of adaptive scaling, lock the difficulty with CLI flags like `--fixed-extreme` or `--fixed-apollyon`.
> - **Bonus Arcade mode (*Reruntuhan Bara*):** A separate top-down Swing action mini-game (`gradle arcade`) with 4 biomes, 6 weapons, merchants, and guardian bosses for shorter sessions.

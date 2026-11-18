# Adaptive Terminal RPG (Java 21 + Lanterna)

A modular, terminal-based turn-based RPG inspired by classic Pokémon-style combat, featuring character-cell pixel art rendering, tactical enemy AI, and a Bayesian player-skill estimator driving smooth adaptive difficulty.

## Key Features

- **Terminal Pixel-Art Renderer (Lanterna 3.1.2)**: Double-buffered `ScreenBuffer` with delta cell diffing, 2D sprite loader with transparent cells, dynamic terminal resize handling, safe terminal restoration, and 3 rendering modes (`COLORED_BLOCKS`, `HALF_BLOCKS`, `PLAIN_ASCII`).
- **Turn-Based RPG Mechanics**: Player with HP/MP, equipment (`Basic Sword`, `Iron Armor`), consumables (`Health Potion`, `Mana Potion`), and 4 validated abilities (`Power Strike`, `Fireball`, `Shield`, `Quick Strike`).
- **Extensible Enemy Architecture & Adaptive AI**: `Goblin`, `Orc`, and `Skeleton` registered via `EnemyFactory`, each with distinct `EnemyDecisionPolicy` tactics that respond to player tendencies (guard-breaking turtles, interrupting ability spam, shielding against physical spam).
- **Bayesian Player-Skill Estimation**: Decoupled raw telemetry (`PlayerTelemetry`), low-correlation feature extraction (`FeatureExtractor`), and log-space Naive Bayes inference (`BayesianEstimator`) with Laplace smoothing, missing-observation handling, and no speed-equals-skill bias.
- **Bounded Adaptive Difficulty**: `DifficultyController` scales enemy damage, defense, aggression, and tactical decision quality gradually with minimum encounter thresholds, confidence damping, hysteresis anti-oscillation, and fixed-difficulty modes.
- **Save / Load Persistence**: Lightweight `.properties` save files preserving player progress, map position, Bayesian posterior, and difficulty state.

## Requirements

- **Java Development Kit (JDK) 21** or later.
- **Gradle 8.5+** (or use the included GitHub Actions CI workflow).
- A UTF-8 capable terminal emulator (supports ANSI colors; use `--ascii` for minimal terminals).

## Build & Run Instructions

### Linux

```bash
# Verify Java 21+ and Gradle
java -version
gradle -version

# Run JUnit 5 test suite
gradle clean test

# Run the game in your terminal
gradle run --console=plain
```

### macOS

```bash
# Install JDK 21 & Gradle via Homebrew if needed
brew install openjdk@21 gradle

# Run tests
gradle clean test

# Run the game in Terminal.app or iTerm2
gradle run --console=plain
```

### Windows (PowerShell / Windows Terminal)

```powershell
# Verify Java 21+ and Gradle
java -version
gradle -version

# Run JUnit 5 test suite
gradle clean test

# Run the game (Windows Terminal recommended for best ANSI & Unicode rendering)
gradle run --console=plain
```

### Optional CLI Flags

Pass flags using Gradle's `--args`:

```bash
# Start in Plain ASCII fallback mode
gradle run --console=plain --args="--ascii"

# Start in Unicode Half-Block mode
gradle run --console=plain --args="--half-block"

# Lock difficulty to fixed Easy, Normal, or Hard
gradle run --console=plain --args="--fixed-normal"
```

## Controls

| Key | Action |
| :--- | :--- |
| `W / A / S / D` or Arrow Keys | Move on exploration map |
| `1` – `5` | Select menu / combat / ability / item option |
| `Enter` | Confirm |
| `Esc` | Back / Cancel |
| `I` | Open / Close Inventory |
| `V` | Save Game |
| `M` | Cycle Rendering Mode (`Colored Blocks` / `Half-Blocks` / `Plain ASCII`) |
| `F` | Cycle Difficulty Mode (`ADAPTIVE` / `FIXED_EASY` / `FIXED_NORMAL` / `FIXED_HARD`) |
| `Q` | Quit safely and restore terminal state |

## Project Structure

```text
src/
├── main/
│   ├── java/com/adaptiverpg/
│   │   ├── Main.java
│   │   ├── engine/      # GameEngine, GameLoop, GameState, WorldMap, SaveManager, GameConfig
│   │   ├── renderer/    # TerminalRenderer, ScreenBuffer, Sprite, SpriteLoader, ColorPalette, RenderMode
│   │   ├── entities/    # Entity, Player, Enemy, enemies/{Goblin, Orc, Skeleton, EnemyFactory}
│   │   ├── combat/      # CombatEngine, CombatAction, CombatResult, DamageCalculator, Ability, AbilityCatalog
│   │   ├── inventory/   # Inventory, Item, Potion, Weapon, Armor
│   │   ├── ai/          # EnemyAI, EnemyDecisionPolicy, EnemyIntent, PlayerTendencyTracker
│   │   ├── analytics/   # PlayerTelemetry, EncounterTelemetry, FeatureExtractor, BayesianEstimator, PlayerSkillModel, DifficultyController, DifficultyProfile
│   │   └── input/       # InputHandler, InputAction
│   └── resources/sprites/
└── test/java/com/adaptiverpg/
    ├── combat/          # CombatEngineTest
    ├── analytics/       # BayesianEstimatorTest, DifficultyControllerTest
    ├── ai/              # EnemyAITest
    ├── renderer/        # RendererTest (headless DefaultVirtualTerminal)
    └── integration/     # GameIntegrationTest
docs/
├── ARCHITECTURE.md
└── STATISTICAL_MODEL.md
```

## Documentation

- [Architecture Documentation](docs/ARCHITECTURE.md)
- [Bayesian Statistical Model & Calibration Guide](docs/STATISTICAL_MODEL.md)

# Architecture Overview

## 1. Layered Modular Design

The project separates terminal I/O, game orchestration, combat mechanics, enemy AI, raw telemetry collection, and Bayesian statistical inference into isolated packages under `com.adaptiverpg`:

| Package | Responsibility | Coupling Rule |
| :--- | :--- | :--- |
| `renderer` | `ScreenBuffer`, `TerminalRenderer`, `Sprite`, `SpriteLoader`, `ColorPalette`, `RenderMode` | Zero dependency on game state or combat rules. |
| `input` | `InputAction`, `InputHandler` | Translates Lanterna `KeyStroke`s into semantic actions. |
| `entities` | `Entity`, `Player`, `Enemy`, `enemies/` (`Goblin`, `Orc`, `Skeleton`, `EnemyFactory`) | Extensible registry; adding new enemies never modifies `CombatEngine`. |
| `inventory` | `Item`, `Potion`, `Weapon`, `Armor`, `Inventory` | Enforces non-negative quantities and valid equipment bonuses. |
| `combat` | `CombatEngine`, `DamageCalculator`, `CombatAction`, `CombatResult`, `Ability`, `AbilityCatalog` | Pure turn-based rules with injectable `Random` for deterministic tests. |
| `ai` | `EnemyDecisionPolicy`, `EnemyAI`, `EnemyIntent`, `PlayerTendencyTracker` | Tactical enemy counterplay, strictly separate from Bayesian skill inference. |
| `analytics` | `PlayerTelemetry`, `EncounterTelemetry`, `FeatureExtractor`, `BayesianEstimator`, `PlayerSkillModel`, `DifficultyController`, `DifficultyProfile` | Separates raw measurements from probabilistic inference and difficulty control. |
| `engine` | `GameEngine`, `GameLoop`, `GameState`, `WorldMap`, `SaveManager`, `GameConfig` | Coordinates state transitions, event-driven rendering, and persistence. |

## 2. Terminal Rendering Pipeline

1. **Double-Buffered Cell Grid (`ScreenBuffer`)**: Maintains `currentFrame` and `previousFrame`. Writes outside `[0, width) x [0, height)` are clipped safely.
2. **Delta Diffing (`TerminalRenderer`)**: Iterates over cells and writes only dirty cells to Lanterna's `TerminalScreen`, calling `screen.refresh(Screen.RefreshType.DELTA)` unless a resize or initial frame requires `COMPLETE`.
3. **Three Rendering Modes**:
   - `COLORED_BLOCKS`: 2 terminal columns per visual pixel using ANSI background colors for near-square aspect ratio.
   - `HALF_BLOCKS`: Packs two vertical pixel rows into one terminal row via Unicode `\u2580` (`▀`) with foreground/background colors.
   - `PLAIN_ASCII`: Renders sprite characters directly with ANSI foreground color for minimal/monochrome terminals.
4. **Safe Terminal Lifecycle**: `TerminalRenderer` implements `AutoCloseable` and registers a JVM shutdown hook so `screen.stopScreen()` and `terminal.close()` restore cursor visibility and terminal modes even after exceptions or interrupts.
5. **Headless Testability**: `TerminalRenderer(Terminal)` accepts Lanterna's `DefaultVirtualTerminal`, allowing unit and integration tests to verify rendering, resizing, and diff counts without a physical TTY.

## 3. Predictable Game Loop & State Machine

`GameState` enforces legal transitions via `canTransitionTo(GameState)`:
- `MAIN_MENU -> EXPLORATION`
- `EXPLORATION <-> INVENTORY`, `EXPLORATION -> COMBAT`
- `COMBAT -> VICTORY | GAME_OVER | EXPLORATION`

`GameLoop` is strictly event-driven: it checks for terminal resize, renders only when `engine.isDirty()` is true, blocks on `inputHandler.readNextAction()`, and dispatches to `engine.handleInput(action)`. No busy-waiting, no `System.out.println()`, and no uncontrolled background threads.

## 4. Extending Enemies

To add a new enemy archetype (e.g., `DarkKnight`):
1. Implement a `EnemyDecisionPolicy` (or reuse an existing one).
2. Subclass `Enemy` in `com.adaptiverpg.entities.enemies`.
3. Add a sprite file in `src/main/resources/sprites/<id>.txt`.
4. Register the supplier in `EnemyFactory.register("dark_knight", DarkKnight::new)`.

No edits to `CombatEngine`, `TerminalRenderer`, or `BayesianEstimator` are required.

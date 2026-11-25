package com.adaptiverpg.engine;

import java.util.Optional;
import java.util.Random;

/**
 * Multi-stage exploration world with Verdant Pixel Meadow (Stage 0) and
 * Tartarus Obsidian Labyrinth (Stage 1), featuring pixelated grass, shrines,
 * treasure chests, portals, and 6 Mythical Boss encounters ending with the Minotaur.
 */
public final class WorldMap {

    public enum Tile {
        FLOOR('.'),
        WALL('#'),
        TALL_GRASS(','),
        SHRINE('+'),
        ENEMY_CAMP('E'),
        TREASURE('T'),
        BOSS('B'),
        FINAL_BOSS('X'),
        PORTAL('>');

        private final char symbol;

        Tile(char symbol) {
            this.symbol = symbol;
        }

        public char getSymbol() { return symbol; }
        public boolean isWalkable() { return this != WALL; }
    }

    private static final String[] STAGE_0_MEADOW = {
        "############################",
        "#..,,,,,,..B..E......,,,,T.#",
        "#..,,,,,,............,,,,,,#",
        "#.......#####....###.......#",
        "#..+....#...#....#.#..E....#",
        "#.......#...#........,,,,,.>",
        "#..,,,,,.....,,,,,...,,,,,.#",
        "#..,,,,,..E..,,,,,....E....#",
        "#.T......###.......#####.B.#",
        "#..,,,,..#.#..,,,......T...#",
        "############################"
    };

    private static final String[] STAGE_1_LABYRINTH = {
        "############################",
        "#..,,,,..B...###...B..,,,,.#",
        "#..,,,,......#.#......,,,,.#",
        "#..###..###..#.#..###..###.#",
        "#..+...............,..E....#",
        "<.....,,,,,..E..,,,......X.#",
        "#..###..###.......###..###.#",
        "#..,,,,......###......,,,,.#",
        "#.T,,,,...B..#.#..T...,,,,.#",
        "#..,,,,...........E........#",
        "############################"
    };

    private final Tile[][][] stages;
    private final int width;
    private final int height;
    private int currentStage;
    private int playerX;
    private int playerY;

    public WorldMap() {
        this.height = STAGE_0_MEADOW.length;
        this.width = STAGE_0_MEADOW[0].length();
        this.stages = new Tile[2][height][width];
        loadLayout(0, STAGE_0_MEADOW);
        loadLayout(1, STAGE_1_LABYRINTH);
        this.currentStage = 0;
        this.playerX = 2;
        this.playerY = 4;
    }

    private void loadLayout(int stageIndex, String[] layout) {
        for (int y = 0; y < height; y++) {
            String row = layout[y];
            for (int x = 0; x < width; x++) {
                this.stages[stageIndex][y][x] = parseTile(row.charAt(x));
            }
        }
    }

    private static Tile parseTile(char ch) {
        return switch (ch) {
            case '#' -> Tile.WALL;
            case ',' -> Tile.TALL_GRASS;
            case '+' -> Tile.SHRINE;
            case 'E' -> Tile.ENEMY_CAMP;
            case 'T' -> Tile.TREASURE;
            case 'B' -> Tile.BOSS;
            case 'X' -> Tile.FINAL_BOSS;
            case '>', '<' -> Tile.PORTAL;
            default -> Tile.FLOOR;
        };
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getCurrentStage() { return currentStage; }
    public String getStageName() {
        return currentStage == 0 ? "STAGE 1: VERDANT PIXEL MEADOW" : "STAGE 2: TARTARUS LABYRINTH";
    }
    public int getPlayerX() { return playerX; }
    public int getPlayerY() { return playerY; }

    public Tile getTile(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return Tile.WALL;
        }
        return stages[currentStage][y][x];
    }

    public boolean movePlayer(int dx, int dy) {
        int nx = playerX + dx;
        int ny = playerY + dy;
        if (!getTile(nx, ny).isWalkable()) {
            return false;
        }
        this.playerX = nx;
        this.playerY = ny;
        return true;
    }

    public void setPlayerPosition(int x, int y) {
        if (getTile(x, y).isWalkable()) {
            this.playerX = x;
            this.playerY = y;
        }
    }

    public void setStage(int stageIndex, int x, int y) {
        this.currentStage = Math.max(0, Math.min(1, stageIndex));
        if (getTile(x, y).isWalkable()) {
            this.playerX = x;
            this.playerY = y;
        } else {
            this.playerX = 2;
            this.playerY = 4;
        }
    }

    public boolean tryUsePortal() {
        if (getTile(playerX, playerY) != Tile.PORTAL) {
            return false;
        }
        if (currentStage == 0) {
            currentStage = 1;
            playerX = 1;
            playerY = 5;
        } else {
            currentStage = 0;
            playerX = 26;
            playerY = 5;
        }
        return true;
    }

    public Optional<String> getBossIdAtCurrentTile() {
        Tile t = getTile(playerX, playerY);
        if (t != Tile.BOSS && t != Tile.FINAL_BOSS) {
            return Optional.empty();
        }
        if (currentStage == 0) {
            if (playerY <= 3) return Optional.of("cerberus");
            return Optional.of("medusa");
        }
        if (t == Tile.FINAL_BOSS) {
            return Optional.of("minotaur");
        }
        if (playerX <= 12 && playerY <= 3) return Optional.of("hydra");
        if (playerX >= 16 && playerY <= 3) return Optional.of("chimera");
        return Optional.of("cyclops");
    }

    public void clearCurrentBossTile() {
        Tile t = getTile(playerX, playerY);
        if (t == Tile.BOSS || t == Tile.FINAL_BOSS) {
            stages[currentStage][playerY][playerX] = Tile.FLOOR;
        }
    }

    public boolean triggersEncounter(Random random) {
        Tile current = getTile(playerX, playerY);
        if (current == Tile.ENEMY_CAMP) {
            return true;
        }
        if (current == Tile.TALL_GRASS) {
            return random.nextDouble() < 0.25;
        }
        return false;
    }

    public boolean isOnShrine() {
        return getTile(playerX, playerY) == Tile.SHRINE;
    }

    public boolean collectTreasureIfPresent() {
        if (getTile(playerX, playerY) == Tile.TREASURE) {
            stages[currentStage][playerY][playerX] = Tile.FLOOR;
            return true;
        }
        return false;
    }
}

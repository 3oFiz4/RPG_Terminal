package com.adaptiverpg.engine;

import java.util.Random;

/**
 * Grid-based exploration map with walls, grass, encounter zones, and a healing shrine.
 */
public final class WorldMap {

    public enum Tile {
        FLOOR('.'),
        WALL('#'),
        TALL_GRASS(','),
        SHRINE('+'),
        ENEMY_CAMP('E');

        private final char symbol;

        Tile(char symbol) {
            this.symbol = symbol;
        }

        public char getSymbol() { return symbol; }
        public boolean isWalkable() { return this != WALL; }
    }

    private static final String[] DEFAULT_LAYOUT = {
        "####################",
        "#..,,,,....E....,,,#",
        "#..,,,,.........,,,#",
        "#......####........#",
        "#..+...#..#...E....#",
        "#......#..#........#",
        "#..,,,,....,,,,....#",
        "#..,,,,.E..,,,,....#",
        "#..................#",
        "####################"
    };

    private final Tile[][] grid;
    private final int width;
    private final int height;
    private int playerX;
    private int playerY;

    public WorldMap() {
        this.height = DEFAULT_LAYOUT.length;
        this.width = DEFAULT_LAYOUT[0].length();
        this.grid = new Tile[height][width];
        for (int y = 0; y < height; y++) {
            String row = DEFAULT_LAYOUT[y];
            for (int x = 0; x < width; x++) {
                this.grid[y][x] = parseTile(row.charAt(x));
            }
        }
        this.playerX = 2;
        this.playerY = 4;
    }

    private static Tile parseTile(char ch) {
        return switch (ch) {
            case '#' -> Tile.WALL;
            case ',' -> Tile.TALL_GRASS;
            case '+' -> Tile.SHRINE;
            case 'E' -> Tile.ENEMY_CAMP;
            default -> Tile.FLOOR;
        };
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getPlayerX() { return playerX; }
    public int getPlayerY() { return playerY; }

    public Tile getTile(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return Tile.WALL;
        }
        return grid[y][x];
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

    public boolean triggersEncounter(Random random) {
        Tile current = getTile(playerX, playerY);
        if (current == Tile.ENEMY_CAMP) {
            return true;
        }
        if (current == Tile.TALL_GRASS) {
            return random.nextDouble() < 0.30;
        }
        return false;
    }

    public boolean isOnShrine() {
        return getTile(playerX, playerY) == Tile.SHRINE;
    }
}

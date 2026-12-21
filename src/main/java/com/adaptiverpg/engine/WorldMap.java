package com.adaptiverpg.engine;

import java.util.HashSet;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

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

    private static final String[] STAGE_0_DESERT = {
        "############################",
        "#....,,......E.......,,..T.#",
        "#..,,.........##...........#",
        "#.......##....##....##.....#",
        "#..+....##.........###..B..#",
        "#...........E..............>",
        "#....##........,,..........#",
        "#..,,##...E....,,...##..E..#",
        "#.T.........##......##.....#",
        "#....,,.....##....T........#",
        "############################"
    };

    private static final String[] STAGE_1_ICE = {
        "############################",
        "#..,,....#.......T...#.....#",
        "#........#....E......#..,,.#",
        "#..###.......###...........#",
        "#..+.....E...###.....###...#",
        "<...............,,......B..>",
        "#..###....##..........###..#",
        "#.......####.....E.........#",
        "#.T.......##....##......T..#",
        "#..,,..E........##...,,....#",
        "############################"
    };

    private static final String[] STAGE_2_VOLCANO = {
        "############################",
        "#..T....##......E....##....#",
        "#.......##...........##.T..#",
        "#..###.......####..........#",
        "#..+....E....####....###...#",
        "<...................E....X.>",
        "#..###......E.........###..#",
        "#.......###.....##.........#",
        "#.T.....###..E..##.....+...#",
        "#..,,...........,,.........#",
        "############################"
    };

    private static final String[][] LAYOUTS = {STAGE_0_DESERT, STAGE_1_ICE, STAGE_2_VOLCANO};
    private static final String[] NAMES = {"GURUN PASIR", "NEGERI ES", "GUNUNG API", "HUTAN RACUN",
        "KUBURAN TERKUTUK", "GUA KRISTAL", "ISTANA PETIR", "DIMENSI HAMPA"};
    private static final String[] BOSS_IDS = {"medusa", "hydra", "minotaur", "chimera",
        "cerberus", "cyclops", "chimera", "minotaur"};
    public static final int THEME_COUNT = 8;

    private final java.util.Map<Integer, Tile[][]> stages = new java.util.HashMap<>();
    private final Set<String> cleared = new HashSet<>();
    private final int width;
    private final int height;
    private int currentStage;
    private int playerX;
    private int playerY;
    private AdaptiveWorldDirector.DirectorPlan directorPlan = AdaptiveWorldDirector.DirectorPlan.balanced();

    public WorldMap() {
        this.height = STAGE_0_DESERT.length;
        this.width = STAGE_0_DESERT[0].length();
        this.currentStage = 0;
        this.playerX = 2;
        this.playerY = 4;
    }

    public AdaptiveWorldDirector.DirectorPlan getDirectorPlan() {
        return directorPlan;
    }

    /**
     * Memperbarui rencana Direktur Dunia untuk pembangkitan stage baru dan penyesuaian halus.
     */
    public void setDirectorPlan(AdaptiveWorldDirector.DirectorPlan plan) {
        this.directorPlan = plan != null ? plan : AdaptiveWorldDirector.DirectorPlan.balanced();
    }

    /**
     * Membangkitkan ulang stage prosedural yang belum dibersihkan sesuai rencana Direktur Dunia saat ini.
     */
    public void prepareStageWithDirector(int stageIndex, AdaptiveWorldDirector.DirectorPlan plan) {
        setDirectorPlan(plan);
        if (stageIndex >= LAYOUTS.length) {
            stages.put(stageIndex, parse(generate(stageIndex, this.directorPlan)));
        } else if (stageIndex > 0) {
            Tile[][] grid = parse(LAYOUTS[stageIndex]);
            applyDirectorAdjustments(grid, stageIndex, this.directorPlan);
            stages.put(stageIndex, grid);
        }
    }

    public int countTiles(Tile target) {
        Tile[][] grid = stage(currentStage);
        int count = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (grid[y][x] == target) {
                    count++;
                }
            }
        }
        return count;
    }

    private Tile[][] stage(int index) {
        return stages.computeIfAbsent(index, i -> {
            if (i < LAYOUTS.length) {
                Tile[][] grid = parse(LAYOUTS[i]);
                if (i > 0) {
                    applyDirectorAdjustments(grid, i, directorPlan);
                }
                return grid;
            }
            return parse(generate(i, directorPlan));
        });
    }

    private void applyDirectorAdjustments(Tile[][] grid, int stageIndex, AdaptiveWorldDirector.DirectorPlan plan) {
        Random rng = new Random(7331L * stageIndex + plan.mode().ordinal() * 17L);
        if (plan.mode() == AdaptiveWorldDirector.DirectiveMode.BANTUAN_PEMULA) {
            placeTile(grid, rng, Tile.SHRINE, 1);
            placeTile(grid, rng, Tile.TREASURE, 1);
        } else if (plan.eliteAmbushRooms()) {
            // Tambah pengawal penyergapan elit di dekat koridor bos
            int added = 0;
            for (int y = 3; y <= 7 && added < 2; y++) {
                if (grid[y][width - 6] == Tile.FLOOR) {
                    grid[y][width - 6] = Tile.ENEMY_CAMP;
                    added++;
                }
            }
            if (plan.mode() == AdaptiveWorldDirector.DirectiveMode.UJIAN_APOLLYON) {
                // Ekonomi peti lebih ketat pada tingkat Apollyon
                for (int y = 1; y < height - 1; y++) {
                    for (int x = width - 2; x >= 4; x--) {
                        if (grid[y][x] == Tile.TREASURE) {
                            grid[y][x] = Tile.ENEMY_CAMP;
                            return;
                        }
                    }
                }
            }
        }
    }

    private void placeTile(Tile[][] grid, Random rng, Tile tile, int count) {
        int tries = 0;
        for (int placed = 0; placed < count && tries < 80; tries++) {
            int x = 4 + rng.nextInt(width - 6);
            int y = 1 + rng.nextInt(height - 2);
            if (grid[y][x] == Tile.FLOOR) {
                grid[y][x] = tile;
                placed++;
            }
        }
    }

    private Tile[][] parse(String[] layout) {
        Tile[][] tiles = new Tile[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                tiles[y][x] = parseTile(layout[y].charAt(x));
            }
        }
        return tiles;
    }

    /** Nomor stage + mode Direktur yang sama menghasilkan peta deterministik sehingga save tetap valid. */
    private String[] generate(int index, AdaptiveWorldDirector.DirectorPlan plan) {
        Random random = new Random(9176L * index + 31L + (plan.mode().ordinal() * 97L));
        int shrines = Math.max(0, plan.shrineCount());
        int chests = Math.max(1, plan.chestCount());
        int camps = Math.min(12, Math.max(3, plan.baseEnemyCamps() + (index / 2)));

        while (true) {
            char[][] m = new char[height][width];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    m[y][x] = x == 0 || y == 0 || x == width - 1 || y == height - 1 ? '#' : '.';
                }
            }
            for (int i = 0; i < 12; i++) {
                int x = 4 + random.nextInt(width - 8);
                int y = 2 + random.nextInt(height - 5);
                int w = 1 + random.nextInt(3);
                for (int dx = 0; dx < w; dx++) {
                    m[y][x + dx] = '#';
                    if (w == 1) m[y + 1][x] = '#';
                }
            }
            m[5][0] = '<';
            m[5][width - 1] = '>';
            m[5][width - 4] = 'B';
            if (plan.eliteAmbushRooms()) {
                // Ruang penyergapan elit: kepungan musuh di jalur menuju bos
                if (m[4][width - 6] == '.') m[4][width - 6] = 'E';
                if (m[6][width - 6] == '.') m[6][width - 6] = 'E';
                camps = Math.max(2, camps - 2);
            }
            place(m, random, '+', shrines);
            place(m, random, 'T', chests);
            place(m, random, ',', 14);
            place(m, random, 'E', camps);
            if (connected(m)) {
                String[] rows = new String[height];
                for (int y = 0; y < height; y++) rows[y] = new String(m[y]);
                return rows;
            }
        }
    }

    private void place(char[][] m, Random random, char symbol, int count) {
        for (int placed = 0; placed < count; ) {
            int x = 4 + random.nextInt(width - 5);
            int y = 1 + random.nextInt(height - 2);
            if (m[y][x] == '.') {
                m[y][x] = symbol;
                placed++;
            }
        }
    }

    private boolean connected(char[][] m) {
        boolean[][] seen = new boolean[height][width];
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        queue.add(new int[]{1, 5});
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            if (p[0] < 0 || p[0] >= width || seen[p[1]][p[0]] || m[p[1]][p[0]] == '#') continue;
            seen[p[1]][p[0]] = true;
            queue.add(new int[]{p[0] + 1, p[1]});
            queue.add(new int[]{p[0] - 1, p[1]});
            queue.add(new int[]{p[0], p[1] + 1});
            queue.add(new int[]{p[0], p[1] - 1});
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (m[y][x] != '#' && !seen[y][x]) return false;
            }
        }
        return true;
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
    public int getTheme() { return currentStage % THEME_COUNT; }
    public String getStageName() { return "STAGE " + (currentStage + 1) + ": " + NAMES[getTheme()]; }
    public int getPlayerX() { return playerX; }
    public int getPlayerY() { return playerY; }

    public Tile getTile(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return Tile.WALL;
        }
        return stage(currentStage)[y][x];
    }

    public boolean movePlayer(int dx, int dy) {
        int nx = playerX + dx;
        int ny = playerY + dy;
        if (!getTile(nx, ny).isWalkable() || isMonster(nx, ny)) {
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
        this.currentStage = Math.max(0, stageIndex);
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
        if (playerX > width / 2) {
            currentStage = currentStage + 1;
            playerX = 1;
        } else {
            currentStage = Math.max(0, currentStage - 1);
            playerX = width - 2;
        }
        playerY = 5;
        return true;
    }

    public Optional<String> getBossIdAtCurrentTile() {
        return getBossIdAt(playerX, playerY);
    }

    public Optional<String> getBossIdAt(int x, int y) {
        Tile t = getTile(x, y);
        return t == Tile.BOSS || t == Tile.FINAL_BOSS ? Optional.of(BOSS_IDS[getTheme()]) : Optional.empty();
    }

    public boolean isMonster(int x, int y) {
        Tile t = getTile(x, y);
        return t == Tile.ENEMY_CAMP || t == Tile.BOSS || t == Tile.FINAL_BOSS;
    }

    public boolean isBossAlive() {
        for (Tile[] row : stage(currentStage)) {
            for (Tile t : row) {
                if (t == Tile.BOSS || t == Tile.FINAL_BOSS) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Removes a defeated monster or opened chest and remembers it for saving. */
    public void clearTile(int x, int y) {
        stage(currentStage)[y][x] = Tile.FLOOR;
        cleared.add(currentStage + ":" + x + ":" + y);
    }

    public String exportCleared() {
        return String.join(";", cleared);
    }

    public void restoreCleared(String data) {
        cleared.clear();
        stages.clear();
        for (String entry : data.split(";")) {
            String[] p = entry.split(":");
            if (p.length == 3) {
                stage(Integer.parseInt(p[0]))[Integer.parseInt(p[2])][Integer.parseInt(p[1])] = Tile.FLOOR;
                cleared.add(entry);
            }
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
            clearTile(playerX, playerY);
            return true;
        }
        return false;
    }
}

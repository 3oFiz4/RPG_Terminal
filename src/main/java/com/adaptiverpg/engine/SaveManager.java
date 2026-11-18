package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.BayesianEstimator;
import com.adaptiverpg.analytics.DifficultyController;
import com.adaptiverpg.analytics.PlayerSkillModel;
import com.adaptiverpg.analytics.SkillLevel;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.inventory.Potion;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lightweight zero-dependency save/load persistence for player progress,
 * map coordinates, Bayesian posterior, and adaptive difficulty state.
 */
public final class SaveManager {

    private final Path savePath;

    public SaveManager(Path savePath) {
        this.savePath = savePath;
    }

    public boolean saveExists() {
        return Files.exists(savePath);
    }

    public void save(
        Player player,
        WorldMap map,
        BayesianEstimator estimator,
        DifficultyController difficultyController
    ) throws IOException {
        Path parent = savePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Properties props = new Properties();
        props.setProperty("player.hp", String.valueOf(player.getHp()));
        props.setProperty("player.mp", String.valueOf(player.getMp()));
        props.setProperty("player.level", String.valueOf(player.getLevel()));
        props.setProperty("player.xp", String.valueOf(player.getExperience()));
        props.setProperty("player.gold", String.valueOf(player.getGold()));
        props.setProperty("inventory.health_potion", String.valueOf(player.getInventory().getQuantity("health_potion")));
        props.setProperty("inventory.mana_potion", String.valueOf(player.getInventory().getQuantity("mana_potion")));

        props.setProperty("map.x", String.valueOf(map.getPlayerX()));
        props.setProperty("map.y", String.valueOf(map.getPlayerY()));

        PlayerSkillModel model = estimator.getCurrentModel();
        props.setProperty("bayes.beginner", String.valueOf(model.probabilityOf(SkillLevel.BEGINNER)));
        props.setProperty("bayes.intermediate", String.valueOf(model.probabilityOf(SkillLevel.INTERMEDIATE)));
        props.setProperty("bayes.advanced", String.valueOf(model.probabilityOf(SkillLevel.ADVANCED)));
        props.setProperty("bayes.updates", String.valueOf(model.getObservationUpdates()));

        props.setProperty("difficulty.mode", difficultyController.getMode().name());
        props.setProperty("difficulty.scalar", String.valueOf(difficultyController.getCurrentScalar()));

        try (OutputStream out = Files.newOutputStream(savePath)) {
            props.store(out, "Adaptive Terminal RPG Save State");
        }
    }

    public boolean load(
        Player player,
        WorldMap map,
        BayesianEstimator estimator,
        DifficultyController difficultyController
    ) throws IOException {
        if (!saveExists()) {
            return false;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(savePath)) {
            props.load(in);
        }

        int level = parseInt(props, "player.level", 1);
        int xp = parseInt(props, "player.xp", 0);
        int gold = parseInt(props, "player.gold", 25);
        player.restoreProgression(level, xp, gold);
        player.setHpDirectly(parseInt(props, "player.hp", player.getEffectiveMaxHp()));
        player.setMpDirectly(parseInt(props, "player.mp", player.getMaxMp()));

        player.getInventory().clear();
        int hpPots = parseInt(props, "inventory.health_potion", 0);
        int mpPots = parseInt(props, "inventory.mana_potion", 0);
        if (hpPots > 0) {
            player.getInventory().addItem(Potion.healthPotion(), hpPots);
        }
        if (mpPots > 0) {
            player.getInventory().addItem(Potion.manaPotion(), mpPots);
        }

        map.setPlayerPosition(parseInt(props, "map.x", 2), parseInt(props, "map.y", 4));

        double pBeg = parseDouble(props, "bayes.beginner", 0.50);
        double pInt = parseDouble(props, "bayes.intermediate", 0.35);
        double pAdv = parseDouble(props, "bayes.advanced", 0.15);
        int updates = parseInt(props, "bayes.updates", 0);
        estimator.restoreState(pBeg, pInt, pAdv, updates);

        String modeStr = props.getProperty("difficulty.mode", GameConfig.DifficultyMode.ADAPTIVE.name());
        try {
            difficultyController.setMode(GameConfig.DifficultyMode.valueOf(modeStr));
        } catch (IllegalArgumentException ignored) {
            difficultyController.setMode(GameConfig.DifficultyMode.ADAPTIVE);
        }
        difficultyController.restoreScalar(parseDouble(props, "difficulty.scalar", 1.0));
        return true;
    }

    private static int parseInt(Properties props, String key, int fallback) {
        try {
            return Integer.parseInt(props.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(Properties props, String key, double fallback) {
        try {
            return Double.parseDouble(props.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

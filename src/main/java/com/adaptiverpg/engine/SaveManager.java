package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.BayesianEstimator;
import com.adaptiverpg.analytics.DifficultyController;
import com.adaptiverpg.analytics.PlayerSkillModel;
import com.adaptiverpg.analytics.SkillLevel;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.inventory.Armor;
import com.adaptiverpg.inventory.Inventory;
import com.adaptiverpg.inventory.Potion;
import com.adaptiverpg.inventory.Weapon;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lightweight zero-dependency save/load persistence for player progress,
 * equipment, multi-stage map coordinates, Bayesian posterior, and difficulty state.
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
        save(player, map, estimator, difficultyController, null);
    }

    public void save(
        Player player,
        WorldMap map,
        BayesianEstimator estimator,
        DifficultyController difficultyController,
        Codex codex
    ) throws IOException {
        Path parent = savePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Properties props = new Properties();
        props.setProperty("player.name", player.getName());
        props.setProperty("player.hp", String.valueOf(player.getHp()));
        props.setProperty("player.mp", String.valueOf(player.getMp()));
        props.setProperty("player.level", String.valueOf(player.getLevel()));
        props.setProperty("player.xp", String.valueOf(player.getExperience()));
        props.setProperty("player.gold", String.valueOf(player.getGold()));
        props.setProperty("player.weapon", player.getEquippedWeapon().getId());
        props.setProperty("player.armor", player.getEquippedArmor().getId());

        for (Inventory.Slot slot : player.getInventory().getAllSlots()) {
            props.setProperty("inventory." + slot.item().getId(), String.valueOf(slot.quantity()));
        }

        props.setProperty("pets.owned", player.getPets().stream().map(Enum::name)
            .collect(java.util.stream.Collectors.joining(",")));
        props.setProperty("pets.active", player.getActivePet() == null ? "" : player.getActivePet().name());
        props.setProperty("player.skills", player.getAbilities().stream().map(a -> a.getId())
            .collect(java.util.stream.Collectors.joining(",")));
        props.setProperty("map.cleared", map.exportCleared());
        props.setProperty("map.stage", String.valueOf(map.getCurrentStage()));
        props.setProperty("map.x", String.valueOf(map.getPlayerX()));
        props.setProperty("map.y", String.valueOf(map.getPlayerY()));

        PlayerSkillModel model = estimator.getCurrentModel();
        props.setProperty("bayes.beginner", String.valueOf(model.probabilityOf(SkillLevel.BEGINNER)));
        props.setProperty("bayes.intermediate", String.valueOf(model.probabilityOf(SkillLevel.INTERMEDIATE)));
        props.setProperty("bayes.advanced", String.valueOf(model.probabilityOf(SkillLevel.ADVANCED)));
        props.setProperty("bayes.updates", String.valueOf(model.getObservationUpdates()));

        props.setProperty("difficulty.mode", difficultyController.getMode().name());
        props.setProperty("difficulty.scalar", String.valueOf(difficultyController.getCurrentScalar()));
        if (codex != null) {
            codex.exportProperties(props);
        }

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
        return load(player, map, estimator, difficultyController, null);
    }

    public boolean load(
        Player player,
        WorldMap map,
        BayesianEstimator estimator,
        DifficultyController difficultyController,
        Codex codex
    ) throws IOException {
        if (!saveExists()) {
            return false;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(savePath)) {
            props.load(in);
        }

        String savedName = props.getProperty("player.name", "Hero");
        player.setName(savedName);
        int level = parseInt(props, "player.level", 1);
        int xp = parseInt(props, "player.xp", 0);
        int gold = parseInt(props, "player.gold", 25);
        player.restoreProgression(level, xp, gold);
        Weapon.byId(props.getProperty("player.weapon", "basic_sword")).ifPresent(player::equipWeapon);
        Armor.byId(props.getProperty("player.armor", "iron_armor")).ifPresent(player::equipArmor);
        player.setHpDirectly(parseInt(props, "player.hp", player.getEffectiveMaxHp()));
        player.setMpDirectly(parseInt(props, "player.mp", player.getMaxMp()));

        player.getInventory().clear();
        for (String key : props.stringPropertyNames()) {
            if (!key.startsWith("inventory.")) {
                continue;
            }
            String itemId = key.substring("inventory.".length());
            int qty = parseInt(props, key, 0);
            if (qty <= 0) {
                continue;
            }
            Potion.byId(itemId).ifPresent(p -> player.getInventory().addItem(p, qty));
            Weapon.byId(itemId).ifPresent(w -> player.getInventory().addItem(w, qty));
            Armor.byId(itemId).ifPresent(a -> player.getInventory().addItem(a, qty));
        }

        player.resetCompanionsAndSkills();
        for (String name : props.getProperty("pets.owned", "").split(",")) {
            for (com.adaptiverpg.entities.Pet pet : com.adaptiverpg.entities.Pet.values()) {
                if (pet.name().equals(name)) {
                    player.addPet(pet);
                }
                if (pet.name().equals(props.getProperty("pets.active", ""))) {
                    player.setActivePet(pet);
                }
            }
        }
        for (String id : props.getProperty("player.skills", "").split(",")) {
            com.adaptiverpg.combat.AbilityCatalog.bossSkillById(id).ifPresent(player::learnAbility);
        }

        int stage = parseInt(props, "map.stage", 0);
        int mx = parseInt(props, "map.x", 2);
        int my = parseInt(props, "map.y", 4);
        map.restoreCleared(props.getProperty("map.cleared", ""));
        map.setStage(stage, mx, my);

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
        if (codex != null) {
            codex.importProperties(props);
        }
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

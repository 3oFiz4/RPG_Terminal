package com.adaptiverpg.entities;

import com.adaptiverpg.combat.Ability;
import com.adaptiverpg.combat.AbilityCatalog;
import com.adaptiverpg.inventory.Armor;
import com.adaptiverpg.inventory.Inventory;
import com.adaptiverpg.inventory.Potion;
import com.adaptiverpg.inventory.Weapon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Playable hero with equipment slots, validated inventory, and special abilities.
 */
public final class Player extends Entity {

    private final Inventory inventory = new Inventory();
    private final List<Ability> abilities = new ArrayList<>();
    private Weapon equippedWeapon;
    private Armor equippedArmor;
    private int powerBuff = 0;
    private final java.util.EnumSet<Pet> pets = java.util.EnumSet.noneOf(Pet.class);
    private Pet activePet;
    private int level = 1;
    private int experience = 0;
    private int gold = 25;
    private boolean godMode = false;

    public Player(String name) {
        super(name, 100, 50, 14, 6, 12, 0.12);
        this.abilities.addAll(AbilityCatalog.starterAbilities());
        this.inventory.addItem(Potion.healthPotion(), 3);
        this.inventory.addItem(Potion.manaPotion(), 2);
        equipWeapon(Weapon.basicSword());
        equipArmor(Armor.ironArmor());
        fullRestore();
    }

    public Inventory getInventory() { return inventory; }

    public List<Ability> getAbilities() {
        return Collections.unmodifiableList(abilities);
    }

    public java.util.Set<Pet> getPets() { return pets; }
    public Pet getActivePet() { return activePet; }

    /** Returns false when the pet was already owned. */
    public boolean addPet(Pet pet) { return pets.add(pet); }

    public void setActivePet(Pet pet) {
        if (pet == null || pets.contains(pet)) {
            activePet = pet;
        }
    }

    public void learnAbility(Ability ability) {
        if (findAbility(ability.getId()).isEmpty()) {
            // Keys 1-9 only: forget the oldest boss skill when the list is full.
            if (abilities.size() >= 9) {
                abilities.remove(AbilityCatalog.starterAbilities().size());
            }
            abilities.add(ability);
        }
    }

    public void resetCompanionsAndSkills() {
        pets.clear();
        activePet = null;
        abilities.clear();
        abilities.addAll(AbilityCatalog.starterAbilities());
    }

    public boolean spendGold(int amount) {
        if (gold < amount) {
            return false;
        }
        gold -= amount;
        return true;
    }

    public Optional<Ability> findAbility(String id) {
        return abilities.stream().filter(a -> a.getId().equals(id)).findFirst();
    }

    public Weapon getEquippedWeapon() { return equippedWeapon; }
    public Armor getEquippedArmor() { return equippedArmor; }

    public void equipWeapon(Weapon weapon) {
        this.equippedWeapon = Objects.requireNonNull(weapon);
    }

    public void equipArmor(Armor armor) {
        this.equippedArmor = Objects.requireNonNull(armor);
        if (getHp() > getEffectiveMaxHp()) {
            setHpDirectly(getEffectiveMaxHp());
        }
    }

    @Override
    public int getEffectiveMaxHp() {
        return getMaxHp() + (level - 1) * 12 + (equippedArmor != null ? equippedArmor.getMaxHpBonus() : 0);
    }

    @Override
    public int getEffectiveAttack() {
        return getBaseAttack() + (level - 1) * 2 + (equippedWeapon != null ? equippedWeapon.getAttackBonus() : 0) + powerBuff;
    }

    /** Temporary attack bonus from Magic Power; does not stack. */
    public void setPowerBuff(int amount) { this.powerBuff = Math.max(0, amount); }
    public int getPowerBuff() { return powerBuff; }

    @Override
    public int getEffectiveDefense() {
        int raw = getBaseDefense() + (level - 1) + (equippedArmor != null ? equippedArmor.getDefenseBonus() : 0);
        return applyDefenseStatusModifier(raw);
    }

    @Override
    public double getEffectiveCritChance() {
        double bonus = equippedWeapon != null ? equippedWeapon.getCritBonus() : 0.0;
        return Math.min(0.85, getCritChance() + bonus);
    }

    public void tickAbilityCooldowns() {
        for (Ability ability : abilities) {
            ability.tickCooldown();
        }
    }

    public void resetAbilityCooldowns() {
        for (Ability ability : abilities) {
            ability.resetCooldown();
        }
    }

    public int getLevel() { return level; }
    public int getExperience() { return experience; }
    public int getGold() { return gold; }
    public boolean isGodMode() { return godMode; }

    public void setGodMode(boolean enabled) {
        this.godMode = enabled;
        if (enabled) {
            fullRestore();
            clearStatusEffects();
        }
    }

    @Override
    public int takeDamage(int rawDamage) {
        if (godMode) {
            return 0;
        }
        return super.takeDamage(rawDamage);
    }

    @Override
    public boolean spendMp(int cost) {
        if (godMode) {
            return cost >= 0;
        }
        return super.spendMp(cost);
    }

    @Override
    public int drainMp(int amount) {
        if (godMode) {
            return 0;
        }
        return super.drainMp(amount);
    }

    public void grantRewards(int xp, int goldReward) {
        this.experience += Math.max(0, xp);
        this.gold += Math.max(0, goldReward);
        int oldLevel = this.level;
        while (this.experience >= level * 60) {
            this.experience -= level * 60;
            this.level++;
        }
        if (this.level > oldLevel) {
            fullRestore();
        }
    }

    public void restoreProgression(int level, int experience, int gold) {
        this.level = Math.max(1, level);
        this.experience = Math.max(0, experience);
        this.gold = Math.max(0, gold);
    }
}

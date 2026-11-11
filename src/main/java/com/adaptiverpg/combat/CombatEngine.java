package com.adaptiverpg.combat;

import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.ai.PlayerTendencyTracker;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.inventory.Item;
import com.adaptiverpg.inventory.Potion;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Pure turn-based combat resolver decoupled from terminal rendering and Bayesian inference.
 * Player acts first; enemy acts after unless defeated or player fled.
 */
public final class CombatEngine {

    private final DamageCalculator damageCalculator;
    private final Random random;
    private final PlayerTendencyTracker tendencyTracker = new PlayerTendencyTracker();
    private int turnNumber;

    public CombatEngine() {
        this(new Random());
    }

    public CombatEngine(Random random) {
        this.random = Objects.requireNonNull(random);
        this.damageCalculator = new DamageCalculator(random);
    }

    public void startEncounter(Player player, Enemy enemy) {
        Objects.requireNonNull(player);
        Objects.requireNonNull(enemy);
        this.turnNumber = 0;
        this.tendencyTracker.reset();
        player.clearTurnDefense();
        player.resetAbilityCooldowns();
        enemy.clearTurnDefense();
    }

    public int getTurnNumber() {
        return turnNumber;
    }

    public PlayerTendencyTracker getTendencyTracker() {
        return tendencyTracker;
    }

    /**
     * Validates a player action before execution.
     *
     * @return Optional error message if invalid, or Optional.empty() if valid.
     */
    public Optional<String> validateAction(Player player, Enemy enemy, CombatAction action) {
        if (player == null || enemy == null || action == null) {
            return Optional.of("Invalid combat participants or action.");
        }
        if (!player.isAlive()) {
            return Optional.of("Player is already defeated.");
        }
        if (!enemy.isAlive()) {
            return Optional.of("Target enemy is already defeated.");
        }
        if (action.getType() == CombatActionType.ABILITY) {
            Optional<Ability> abilityOpt = player.findAbility(action.getAbilityId());
            if (abilityOpt.isEmpty()) {
                return Optional.of("Unknown ability: " + action.getAbilityId());
            }
            Ability ability = abilityOpt.get();
            if (!ability.isReady()) {
                return Optional.of(ability.getName() + " is on cooldown (" + ability.getRemainingCooldown() + " turns left).");
            }
            if (player.getMp() < ability.getMpCost()) {
                return Optional.of("Not enough MP for " + ability.getName() + " (need " + ability.getMpCost() + " MP).");
            }
        }
        if (action.getType() == CombatActionType.ITEM) {
            Optional<Item> itemOpt = player.getInventory().findItem(action.getItemId());
            if (itemOpt.isEmpty() || player.getInventory().getQuantity(action.getItemId()) <= 0) {
                return Optional.of("Item not available in inventory.");
            }
            if (!(itemOpt.get() instanceof Potion)) {
                return Optional.of(itemOpt.get().getName() + " cannot be consumed in combat.");
            }
        }
        return Optional.empty();
    }

    public CombatResult executeTurn(Player player, Enemy enemy, CombatAction action) {
        Optional<String> validationError = validateAction(player, enemy, action);
        if (validationError.isPresent()) {
            return CombatResult.invalid(validationError.get());
        }

        turnNumber++;
        player.clearTurnDefense();

        List<String> logs = new ArrayList<>();
        int playerDamage = 0;
        boolean playerCrit = false;
        boolean abilityEffective = false;
        boolean ineffective = false;

        // 1. Player acts first
        switch (action.getType()) {
            case ATTACK -> {
                DamageCalculator.DamageOutcome outcome = damageCalculator.calculate(
                    player, enemy, 1.0, 0, 0.0, false, false
                );
                playerDamage = enemy.takeDamage(outcome.damage());
                playerCrit = outcome.critical();
                logs.add(String.format(
                    "%s attacks %s for %d damage%s.",
                    player.getName(), enemy.getName(), playerDamage, playerCrit ? " (CRITICAL!)" : ""
                ));
                if (outcome.mitigatedByDefense() && playerDamage <= 3) {
                    ineffective = true;
                }
            }
            case ABILITY -> {
                Ability ability = player.findAbility(action.getAbilityId()).orElseThrow();
                player.spendMp(ability.getMpCost());
                ability.triggerCooldown();

                if (ability.getTargetType() == Ability.TargetType.SELF) {
                    player.setDefending(true, ability.getPowerMultiplier());
                    abilityEffective = true;
                    logs.add(String.format("%s casts %s, raising a protective barrier.", player.getName(), ability.getName()));
                } else {
                    boolean pierce = ability.getEffectType() == Ability.EffectType.MAGICAL_DAMAGE;
                    double extraCrit = ability.getEffectType() == Ability.EffectType.PRIORITY_STRIKE ? 0.15 : 0.0;
                    DamageCalculator.DamageOutcome outcome = damageCalculator.calculate(
                        player, enemy, ability.getPowerMultiplier(), ability.getFlatBonus(), extraCrit, pierce, false
                    );
                    playerDamage = enemy.takeDamage(outcome.damage());
                    playerCrit = outcome.critical();
                    abilityEffective = playerDamage >= Math.max(8, player.getEffectiveAttack());
                    logs.add(String.format(
                        "%s uses %s on %s for %d damage%s.",
                        player.getName(), ability.getName(), enemy.getName(), playerDamage, playerCrit ? " (CRITICAL!)" : ""
                    ));
                }
            }
            case ITEM -> {
                Potion potion = (Potion) player.getInventory().findItem(action.getItemId()).orElseThrow();
                player.getInventory().removeItem(potion.getId(), 1);
                int healedHp = player.heal(potion.getHpRestore());
                int restoredMp = player.restoreMp(potion.getMpRestore());
                ineffective = (healedHp == 0 && restoredMp == 0);
                logs.add(String.format(
                    "%s uses %s (+%d HP, +%d MP).",
                    player.getName(), potion.getName(), healedHp, restoredMp
                ));
            }
            case DEFEND -> {
                player.setDefending(true, 0.50);
                logs.add(String.format("%s braces for impact (50%% damage reduction).", player.getName()));
            }
            case FLEE -> {
                double fleeChance = Math.max(0.25, Math.min(0.85, 0.50 + (player.getSpeed() - enemy.getSpeed()) * 0.03));
                if (random.nextDouble() < fleeChance) {
                    logs.add(player.getName() + " successfully fled from " + enemy.getName() + "!");
                    tendencyTracker.recordAction(CombatActionType.FLEE);
                    return new CombatResult(
                        CombatResult.Status.FLED, logs, CombatActionType.FLEE,
                        0, 0, false, false, false, false, null
                    );
                } else {
                    ineffective = true;
                    logs.add(player.getName() + " tried to flee, but " + enemy.getName() + " blocked the escape!");
                }
            }
        }

        tendencyTracker.recordAction(action.getType());

        // Check enemy defeat before enemy turn
        if (!enemy.isAlive()) {
            player.grantRewards(enemy.getXpReward(), enemy.getGoldReward());
            logs.add(String.format(
                "%s is defeated! Gained %d XP and %d Gold.",
                enemy.getName(), enemy.getXpReward(), enemy.getGoldReward()
            ));
            return new CombatResult(
                CombatResult.Status.PLAYER_VICTORY, logs, action.getType(),
                playerDamage, 0, playerCrit, false, abilityEffective, ineffective, null
            );
        }

        // 2. Enemy acts after player
        enemy.clearTurnDefense();
        EnemyIntent intent = enemy.chooseIntent(player, tendencyTracker, random);
        int damageToPlayer = 0;
        boolean defenseSucceeded = false;

        if (intent.isDefensive()) {
            double reduction = intent == EnemyIntent.BONE_SHIELD ? 0.55 : 0.45;
            enemy.setDefending(true, reduction);
            logs.add(String.format("%s prepares %s.", enemy.getName(), intent.getDisplayName()));
        } else {
            DamageCalculator.DamageOutcome enemyOutcome = damageCalculator.calculate(
                enemy, player, intent.getDamageMultiplier(), 0, 0.0, false, intent.bypassesDefense()
            );
            damageToPlayer = player.takeDamage(enemyOutcome.damage());
            defenseSucceeded = player.isDefending() && enemyOutcome.mitigatedByDefense();

            StringBuilder msg = new StringBuilder();
            msg.append(String.format(
                "%s uses %s for %d damage",
                enemy.getName(), intent.getDisplayName(), damageToPlayer
            ));
            if (enemyOutcome.critical()) {
                msg.append(" (CRITICAL!)");
            }
            if (intent.bypassesDefense() && player.isDefending()) {
                msg.append(" [pierced guard!]");
            } else if (defenseSucceeded) {
                msg.append(" [mitigated]");
            }
            if (intent.drainsMp()) {
                int drained = player.drainMp(6);
                if (drained > 0) {
                    msg.append(String.format(" (-%d MP)", drained));
                }
            }
            msg.append(".");
            logs.add(msg.toString());
        }

        // Tick player ability cooldowns at end of round
        player.tickAbilityCooldowns();

        CombatResult.Status status = player.isAlive()
            ? CombatResult.Status.ONGOING
            : CombatResult.Status.PLAYER_DEFEAT;
        if (status == CombatResult.Status.PLAYER_DEFEAT) {
            logs.add(player.getName() + " has fallen in battle...");
        }

        return new CombatResult(
            status, logs, action.getType(),
            playerDamage, damageToPlayer, playerCrit, defenseSucceeded, abilityEffective, ineffective, intent
        );
    }
}

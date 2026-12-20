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
 * Supports both single-call turn resolution and two-phase interactive combat (timing + parry).
 */
public final class CombatEngine {

    /**
     * Intermediate result after the player's action phase, before enemy retaliation.
     */
    public record PlayerPhaseOutcome(
        CombatResult terminalResult,
        CombatActionType actionType,
        int damageDealt,
        boolean criticalHit,
        boolean abilityEffective,
        boolean ineffective,
        List<String> logs
    ) {
        public boolean isEncounterEnded() {
            return terminalResult != null;
        }
    }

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
        return executeTurn(player, enemy, action, 1.0, false, false);
    }

    public CombatResult executeTurn(
        Player player,
        Enemy enemy,
        CombatAction action,
        double timingMultiplier,
        boolean guaranteedCrit,
        boolean parried
    ) {
        PlayerPhaseOutcome phase = executePlayerPhase(player, enemy, action, timingMultiplier, guaranteedCrit);
        if (phase.isEncounterEnded()) {
            return phase.terminalResult();
        }
        return executeEnemyPhase(player, enemy, phase, parried);
    }

    public PlayerPhaseOutcome executePlayerPhase(
        Player player,
        Enemy enemy,
        CombatAction action,
        double timingMultiplier,
        boolean guaranteedCrit
    ) {
        return executePlayerPhase(player, enemy, action, timingMultiplier, guaranteedCrit, false);
    }

    public PlayerPhaseOutcome executePlayerPhase(
        Player player,
        Enemy enemy,
        CombatAction action,
        double timingMultiplier,
        boolean guaranteedCrit,
        boolean enemyParried
    ) {
        Optional<String> validationError = validateAction(player, enemy, action);
        if (validationError.isPresent()) {
            CombatResult invalid = CombatResult.invalid(validationError.get());
            return new PlayerPhaseOutcome(invalid, null, 0, false, false, true, invalid.getLogEntries());
        }

        turnNumber++;
        player.clearTurnDefense();

        List<String> logs = new ArrayList<>();
        int playerDamage = 0;
        boolean playerCrit = false;
        boolean abilityEffective = false;
        boolean ineffective = false;
        double safeTiming = Math.max(0.75, Math.min(1.65, timingMultiplier));
        double bonusCrit = guaranteedCrit ? 1.0 : 0.0;

        switch (action.getType()) {
            case ATTACK -> {
                DamageCalculator.DamageOutcome outcome = damageCalculator.calculate(
                    player, enemy, safeTiming, 0, bonusCrit, false, false
                );
                int raw = enemyParried ? Math.max(1, (int) Math.round(outcome.damage() * 0.55)) : outcome.damage();
                playerDamage = enemy.takeDamage(raw);
                playerCrit = outcome.critical();
                logs.add(String.format(
                    "%s attacks %s for %d damage%s%s.",
                    player.getName(), enemy.getName(), playerDamage,
                    playerCrit ? " (CRITICAL!)" : "",
                    enemyParried ? " [ENEMY PARRIED!]" : ""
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
                    double extraCrit = bonusCrit + (ability.getEffectType() == Ability.EffectType.PRIORITY_STRIKE ? 0.15 : 0.0);
                    DamageCalculator.DamageOutcome outcome = damageCalculator.calculate(
                        player, enemy, ability.getPowerMultiplier() * safeTiming, ability.getFlatBonus(), extraCrit, pierce, false
                    );
                    int raw = enemyParried ? Math.max(1, (int) Math.round(outcome.damage() * 0.55)) : outcome.damage();
                    playerDamage = enemy.takeDamage(raw);
                    playerCrit = outcome.critical();
                    abilityEffective = playerDamage >= Math.max(8, player.getEffectiveAttack());
                    logs.add(String.format(
                        "%s uses %s on %s for %d damage%s%s.",
                        player.getName(), ability.getName(), enemy.getName(), playerDamage,
                        playerCrit ? " (CRITICAL!)" : "",
                        enemyParried ? " [ENEMY PARRIED!]" : ""
                    ));
                }
            }
            case ITEM -> {
                Potion potion = (Potion) player.getInventory().findItem(action.getItemId()).orElseThrow();
                player.getInventory().removeItem(potion.getId(), 1);
                int healedHp = player.heal(potion.getHpRestore());
                int restoredMp = player.restoreMp(potion.getMpRestore());
                ineffective = (healedHp == 0 && restoredMp == 0);
                if ("magic_power".equals(potion.getId())) {
                    player.setPowerBuff(10);
                    ineffective = false;
                    logs.add("Kekuatan sihir aktif! ATK +10.");
                }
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
                    CombatResult fledResult = new CombatResult(
                        CombatResult.Status.FLED, logs, CombatActionType.FLEE,
                        0, 0, false, false, false, false, null
                    );
                    return new PlayerPhaseOutcome(fledResult, CombatActionType.FLEE, 0, false, false, false, logs);
                } else {
                    ineffective = true;
                    logs.add(player.getName() + " tried to flee, but " + enemy.getName() + " blocked the escape!");
                }
            }
        }

        tendencyTracker.recordAction(action.getType());

        com.adaptiverpg.entities.Pet pet = player.getActivePet();
        if (pet != null && enemy.isAlive()) {
            int bite = enemy.takeDamage(pet.getDamage() + player.getLevel() * 2);
            player.heal(pet.getHeal());
            player.restoreMp(pet.getMana());
            logs.add(String.format("%s menyerang %s: %d damage.", pet.getTitle(), enemy.getName(), bite));
        }

        if (!enemy.isAlive()) {
            player.grantRewards(enemy.getXpReward(), enemy.getGoldReward());
            logs.add(String.format(
                "%s is defeated! Gained %d XP and %d Gold.",
                enemy.getName(), enemy.getXpReward(), enemy.getGoldReward()
            ));
            CombatResult victory = new CombatResult(
                CombatResult.Status.PLAYER_VICTORY, logs, action.getType(),
                playerDamage, 0, playerCrit, false, abilityEffective, ineffective, null
            );
            return new PlayerPhaseOutcome(victory, action.getType(), playerDamage, playerCrit, abilityEffective, ineffective, logs);
        }

        return new PlayerPhaseOutcome(null, action.getType(), playerDamage, playerCrit, abilityEffective, ineffective, logs);
    }

    public CombatResult executeEnemyPhase(
        Player player,
        Enemy enemy,
        PlayerPhaseOutcome playerPhase,
        boolean parried
    ) {
        return executeEnemyPhase(player, enemy, playerPhase, parried, 1.0, false);
    }

    public CombatResult executeEnemyPhase(
        Player player,
        Enemy enemy,
        PlayerPhaseOutcome playerPhase,
        boolean parried,
        double enemyTimingMultiplier,
        boolean enemyPerfect
    ) {
        List<String> logs = new ArrayList<>(playerPhase.logs());
        enemy.clearTurnDefense();
        EnemyIntent intent = enemy.chooseIntent(player, tendencyTracker, random);
        int damageToPlayer = 0;
        boolean defenseSucceeded = false;
        double safeEnemyMult = Math.max(0.70, Math.min(1.45, enemyTimingMultiplier));

        if (intent.isDefensive()) {
            double reduction = intent == EnemyIntent.BONE_SHIELD ? 0.55 : 0.45;
            enemy.setDefending(true, reduction);
            logs.add(String.format("%s prepares %s.", enemy.getName(), intent.getDisplayName()));
        } else {
            DamageCalculator.DamageOutcome enemyOutcome = damageCalculator.calculate(
                enemy,
                player,
                intent.getDamageMultiplier() * safeEnemyMult,
                0,
                enemyPerfect ? 0.35 : 0.0,
                false,
                intent.bypassesDefense()
            );
            int rawDamage = enemyOutcome.damage();
            if (parried) {
                rawDamage = Math.max(1, (int) Math.round(rawDamage * 0.60));
            }
            damageToPlayer = player.takeDamage(rawDamage);
            defenseSucceeded = parried || (player.isDefending() && enemyOutcome.mitigatedByDefense());

            StringBuilder msg = new StringBuilder();
            msg.append(String.format(
                "%s uses %s for %d damage",
                enemy.getName(), intent.getDisplayName(), damageToPlayer
            ));
            if (enemyPerfect) {
                msg.append(" [ENEMY PERFECT!]");
            } else if (safeEnemyMult < 0.85) {
                msg.append(" [ENEMY GLANCED]");
            }
            if (enemyOutcome.critical()) {
                msg.append(" (CRITICAL!)");
            }
            if (parried) {
                msg.append(" [PARRIED!]");
            } else if (intent.bypassesDefense() && player.isDefending()) {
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

        player.tickAbilityCooldowns();

        CombatResult.Status status = player.isAlive()
            ? CombatResult.Status.ONGOING
            : CombatResult.Status.PLAYER_DEFEAT;
        if (status == CombatResult.Status.PLAYER_DEFEAT) {
            logs.add(player.getName() + " has fallen in battle...");
        }

        return new CombatResult(
            status, logs, playerPhase.actionType(),
            playerPhase.damageDealt(), damageToPlayer, playerPhase.criticalHit(),
            defenseSucceeded, playerPhase.abilityEffective(), playerPhase.ineffective(), intent
        );
    }
}

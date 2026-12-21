package com.adaptiverpg.combat;

import com.adaptiverpg.ai.BossPhaseStance;
import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.ai.PlayerTendencyTracker;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Entity;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.inventory.Item;
import com.adaptiverpg.inventory.Potion;
import com.adaptiverpg.renderer.Element;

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
    private boolean lastTurnSuperEffective;
    private StatusEffect lastInflictedStatus;
    private String lastEnemyDecisionReason = "";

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
        this.lastTurnSuperEffective = false;
        this.lastInflictedStatus = null;
        this.lastEnemyDecisionReason = "";
        this.tendencyTracker.reset();
        player.clearTurnDefense();
        player.clearStatusEffects();
        player.resetAbilityCooldowns();
        enemy.clearTurnDefense();
        enemy.clearStatusEffects();
    }

    public int getTurnNumber() {
        return turnNumber;
    }

    public boolean isLastTurnSuperEffective() {
        return lastTurnSuperEffective;
    }

    public StatusEffect getLastInflictedStatus() {
        return lastInflictedStatus;
    }

    public String getLastEnemyDecisionReason() {
        return lastEnemyDecisionReason;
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
        this.lastTurnSuperEffective = false;
        this.lastInflictedStatus = null;
        player.clearTurnDefense();

        List<String> logs = new ArrayList<>();
        if (!player.getActiveStatuses().isEmpty()) {
            Entity.StatusTickOutcome playerTick = player.tickStatusEffects(random);
            logs.addAll(playerTick.logs());
            if (!player.isAlive()) {
                logs.add(player.getName() + " tumbang akibat efek status!");
                CombatResult defeat = new CombatResult(
                    CombatResult.Status.PLAYER_DEFEAT, logs, action.getType(),
                    0, playerTick.totalDamage(), false, false, false, false, null
                );
                return new PlayerPhaseOutcome(defeat, action.getType(), 0, false, false, false, logs);
            }
        }
        int playerDamage = 0;
        boolean playerCrit = false;
        boolean abilityEffective = false;
        boolean ineffective = false;
        double safeTiming = Math.max(0.75, Math.min(1.65, timingMultiplier));
        double bonusCrit = guaranteedCrit ? 1.0 : 0.0;

        switch (action.getType()) {
            case ATTACK -> {
                Element attackElement = Element.of(null, player.getEquippedWeapon().getId());
                double elemMult = ElementalAffinity.multiplier(attackElement, enemy.getElement());
                DamageCalculator.DamageOutcome outcome = damageCalculator.calculate(
                    player, enemy, safeTiming, 0, bonusCrit, false, false
                );
                double scaled = outcome.damage() * elemMult;
                int raw = enemyParried ? Math.max(1, (int) Math.round(scaled * 0.55)) : Math.max(1, (int) Math.round(scaled));
                playerDamage = enemy.takeDamage(raw);
                playerCrit = outcome.critical();
                lastTurnSuperEffective = elemMult > 1.01;
                logs.add(String.format(
                    "%s menyerang %s (%d dmg)%s%s%s.",
                    player.getName(), enemy.getName(), playerDamage,
                    elementEffectivenessTag(elemMult),
                    playerCrit ? " (KRITIS!)" : "",
                    enemyParried ? " [DITANGKIS / ENEMY PARRIED!]" : ""
                ));
                if (enemy.isAlive()) {
                    tryApplyElementalStatus(attackElement, enemy, false, playerCrit, lastTurnSuperEffective, logs);
                    if (enemy.isPhaseTwo() && enemy.getPhaseStance() == BossPhaseStance.COUNTER_STRIKE && playerDamage > 0) {
                        int reflect = Math.max(2, (int) Math.round(playerDamage * 0.15));
                        int taken = player.takeDamage(reflect);
                        logs.add(String.format("Tangkisan Balik %s memantulkan %d kerusakan!", enemy.getName(), taken));
                    }
                }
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
                    logs.add(String.format("%s mengaktifkan %s, membentuk perisai pelindung.", player.getName(), ability.getName()));
                } else {
                    Element attackElement = Element.of(ability.getId(), player.getEquippedWeapon().getId());
                    double elemMult = ElementalAffinity.multiplier(attackElement, enemy.getElement());
                    boolean pierce = ability.getEffectType() == Ability.EffectType.MAGICAL_DAMAGE;
                    double extraCrit = bonusCrit + (ability.getEffectType() == Ability.EffectType.PRIORITY_STRIKE ? 0.15 : 0.0);
                    DamageCalculator.DamageOutcome outcome = damageCalculator.calculate(
                        player, enemy, ability.getPowerMultiplier() * safeTiming, ability.getFlatBonus(), extraCrit, pierce, false
                    );
                    double scaled = outcome.damage() * elemMult;
                    int raw = enemyParried ? Math.max(1, (int) Math.round(scaled * 0.55)) : Math.max(1, (int) Math.round(scaled));
                    playerDamage = enemy.takeDamage(raw);
                    playerCrit = outcome.critical();
                    lastTurnSuperEffective = elemMult > 1.01;
                    abilityEffective = playerDamage >= Math.max(8, player.getEffectiveAttack());
                    logs.add(String.format(
                        "%s memakai %s pada %s (%d dmg)%s%s%s.",
                        player.getName(), ability.getName(), enemy.getName(), playerDamage,
                        elementEffectivenessTag(elemMult),
                        playerCrit ? " (KRITIS!)" : "",
                        enemyParried ? " [DITANGKIS / ENEMY PARRIED!]" : ""
                    ));
                    if (enemy.isAlive()) {
                        tryApplyElementalStatus(attackElement, enemy, true, playerCrit, lastTurnSuperEffective, logs);
                    }
                }
            }
            case ITEM -> {
                Potion potion = (Potion) player.getInventory().findItem(action.getItemId()).orElseThrow();
                player.getInventory().removeItem(potion.getId(), 1);
                int hpAmt = potion.getHpRestore();
                boolean reducedByBoss = enemy.isPhaseTwo()
                    && enemy.getPhaseStance() == BossPhaseStance.BLOOD_PRESSURE
                    && hpAmt > 0;
                if (reducedByBoss) {
                    hpAmt = Math.max(1, (int) Math.round(hpAmt * 0.65));
                }
                int healedHp = player.heal(hpAmt);
                int restoredMp = player.restoreMp(potion.getMpRestore());
                ineffective = (healedHp == 0 && restoredMp == 0);
                if ("magic_power".equals(potion.getId())) {
                    player.setPowerBuff(10);
                    ineffective = false;
                    logs.add("Kekuatan sihir aktif! ATK +10.");
                }
                logs.add(String.format(
                    "%s memakai %s (+%d HP, +%d MP)%s.",
                    player.getName(), potion.getName(), healedHp, restoredMp,
                    reducedByBoss ? " [ditekan Tekanan Darah bos!]" : ""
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
                "%s berhasil dikalahkan! Dapat %d XP dan %d Gold.",
                enemy.getName(), enemy.getXpReward(), enemy.getGoldReward()
            ));
            CombatResult victory = new CombatResult(
                CombatResult.Status.PLAYER_VICTORY, logs, action.getType(),
                playerDamage, 0, playerCrit, false, abilityEffective, ineffective, null
            );
            return new PlayerPhaseOutcome(victory, action.getType(), playerDamage, playerCrit, abilityEffective, ineffective, logs);
        }

        // Periksa transisi Bos Fase 2 (HP <= 50%)
        enemy.tryTriggerPhaseTwo(tendencyTracker).ifPresent(logs::add);

        if (!player.isAlive()) {
            logs.add(player.getName() + " tumbang terkena pantulan serangan!");
            CombatResult defeat = new CombatResult(
                CombatResult.Status.PLAYER_DEFEAT, logs, action.getType(),
                playerDamage, 0, playerCrit, false, abilityEffective, ineffective, null
            );
            return new PlayerPhaseOutcome(defeat, action.getType(), playerDamage, playerCrit, abilityEffective, ineffective, logs);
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

        Entity.StatusTickOutcome statusTick = enemy.tickStatusEffects(random);
        logs.addAll(statusTick.logs());
        if (!enemy.isAlive()) {
            player.grantRewards(enemy.getXpReward(), enemy.getGoldReward());
            logs.add(String.format(
                "%s tumbang oleh efek status! Dapat %d XP dan %d Gold.",
                enemy.getName(), enemy.getXpReward(), enemy.getGoldReward()
            ));
            player.tickAbilityCooldowns();
            return new CombatResult(
                CombatResult.Status.PLAYER_VICTORY, logs, playerPhase.actionType(),
                playerPhase.damageDealt() + statusTick.totalDamage(), 0, playerPhase.criticalHit(),
                false, playerPhase.abilityEffective(), playerPhase.ineffective(), null
            );
        }
        if (statusTick.skipTurn()) {
            player.tickAbilityCooldowns();
            return new CombatResult(
                CombatResult.Status.ONGOING, logs, playerPhase.actionType(),
                playerPhase.damageDealt() + statusTick.totalDamage(), 0, playerPhase.criticalHit(),
                false, playerPhase.abilityEffective(), playerPhase.ineffective(), null
            );
        }

        EnemyIntent intent = enemy.chooseIntent(player, tendencyTracker, random);
        this.lastEnemyDecisionReason = EnemyAI.explainDecision(enemy, intent, tendencyTracker);
        int damageToPlayer = 0;
        boolean defenseSucceeded = false;
        double safeEnemyMult = Math.max(0.70, Math.min(1.45, enemyTimingMultiplier));
        if (statusTick.slowed()) {
            safeEnemyMult *= 0.85;
        }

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
            if (enemy.isPhaseTwo() && enemy.getPhaseStance() == BossPhaseStance.ARCANE_DISRUPT && !parried) {
                int extraDrain = player.drainMp(4);
                if (extraDrain > 0) {
                    msg.append(String.format(" (-%d MP Pemecah Sihir)", extraDrain));
                }
            }
            msg.append(".");
            logs.add(msg.toString());

            // Serangan musuh berelemen berpeluang ringan memicu efek status jika tidak ditangkis
            if (player.isAlive() && !parried && !defenseSucceeded && damageToPlayer > 0
                && enemy.getElement() != Element.NEUTRAL && random.nextDouble() < 0.16) {
                ElementalAffinity.statusFor(enemy.getElement()).ifPresent(eff -> {
                    if (eff != StatusEffect.FREEZE && eff != StatusEffect.SHOCK) {
                        player.applyStatus(eff, 2);
                        logs.add(String.format("%s terkena efek %s dari elemen %s musuh!",
                            player.getName(), eff.getBadge(), enemy.getElement().label));
                    }
                });
            }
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

    private static String elementEffectivenessTag(double multiplier) {
        if (multiplier > 1.01) {
            return " [SANGAT EFEKTIF 1.5x!]";
        }
        if (multiplier < 0.99) {
            return " [Kurang efektif 0.7x]";
        }
        return "";
    }

    private void tryApplyElementalStatus(
        Element attackElement,
        Enemy target,
        boolean isAbility,
        boolean critical,
        boolean superEffective,
        List<String> logs
    ) {
        Optional<StatusEffect> statusOpt = ElementalAffinity.statusFor(attackElement);
        if (statusOpt.isEmpty()) {
            return;
        }
        double chance = (isAbility ? 0.55 : 0.35) + (critical ? 0.20 : 0.0) + (superEffective ? 0.15 : 0.0);
        if (random.nextDouble() < Math.min(0.95, chance)) {
            StatusEffect eff = statusOpt.get();
            target.applyStatus(eff);
            this.lastInflictedStatus = eff;
            int stacks = target.getStatusStacks(eff);
            String stackNote = stacks > 1 ? " (x" + stacks + ")" : "";
            logs.add(String.format("%s terkena status %s%s! (%s)",
                target.getName(), eff.getBadge(), stackNote, eff.getDescription()));
        }
    }
}

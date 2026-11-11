package com.adaptiverpg.combat;

import java.util.Objects;

/**
 * Immutable command object representing a player's chosen turn action.
 */
public final class CombatAction {

    private final CombatActionType type;
    private final String abilityId;
    private final String itemId;

    private CombatAction(CombatActionType type, String abilityId, String itemId) {
        this.type = Objects.requireNonNull(type);
        this.abilityId = abilityId;
        this.itemId = itemId;
    }

    public static CombatAction attack() {
        return new CombatAction(CombatActionType.ATTACK, null, null);
    }

    public static CombatAction ability(String abilityId) {
        return new CombatAction(CombatActionType.ABILITY, Objects.requireNonNull(abilityId), null);
    }

    public static CombatAction item(String itemId) {
        return new CombatAction(CombatActionType.ITEM, null, Objects.requireNonNull(itemId));
    }

    public static CombatAction defend() {
        return new CombatAction(CombatActionType.DEFEND, null, null);
    }

    public static CombatAction flee() {
        return new CombatAction(CombatActionType.FLEE, null, null);
    }

    public CombatActionType getType() { return type; }
    public String getAbilityId() { return abilityId; }
    public String getItemId() { return itemId; }
}

package com.adaptiverpg.inventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Validated player inventory preventing negative quantities and invalid removals.
 */
public final class Inventory {

    public record Slot(Item item, int quantity) {
        public Slot {
            Objects.requireNonNull(item);
            if (quantity <= 0) {
                throw new IllegalArgumentException("Inventory slot quantity must be positive.");
            }
        }
    }

    private final Map<String, Slot> slots = new LinkedHashMap<>();

    public void addItem(Item item, int quantity) {
        Objects.requireNonNull(item, "Item must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to add must be positive: " + quantity);
        }
        Slot existing = slots.get(item.getId());
        if (existing == null) {
            slots.put(item.getId(), new Slot(item, quantity));
        } else {
            slots.put(item.getId(), new Slot(existing.item(), existing.quantity() + quantity));
        }
    }

    public boolean removeItem(String itemId, int quantity) {
        Objects.requireNonNull(itemId, "Item id must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to remove must be positive: " + quantity);
        }
        Slot existing = slots.get(itemId);
        if (existing == null || existing.quantity() < quantity) {
            return false;
        }
        int remaining = existing.quantity() - quantity;
        if (remaining == 0) {
            slots.remove(itemId);
        } else {
            slots.put(itemId, new Slot(existing.item(), remaining));
        }
        return true;
    }

    public int getQuantity(String itemId) {
        Slot slot = slots.get(itemId);
        return slot == null ? 0 : slot.quantity();
    }

    public Optional<Item> findItem(String itemId) {
        Slot slot = slots.get(itemId);
        return slot == null ? Optional.empty() : Optional.of(slot.item());
    }

    public List<Slot> getAllSlots() {
        return Collections.unmodifiableList(new ArrayList<>(slots.values()));
    }

    public List<Slot> getConsumables() {
        List<Slot> result = new ArrayList<>();
        for (Slot slot : slots.values()) {
            if (slot.item() instanceof Potion) {
                result.add(slot);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public List<Slot> getGearItems() {
        List<Slot> result = new ArrayList<>();
        for (Slot slot : slots.values()) {
            if (slot.item() instanceof Weapon || slot.item() instanceof Armor) {
                result.add(slot);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public boolean isEmpty() {
        return slots.isEmpty();
    }

    public void clear() {
        slots.clear();
    }
}

package com.adaptiverpg.inventory;

import java.util.Objects;

/**
 * Base class for all RPG items.
 */
public abstract class Item {

    private final String id;
    private final String name;
    private final String description;
    private final boolean stackable;

    protected Item(String id, String name, String description, boolean stackable) {
        this.id = Objects.requireNonNull(id, "Item id must not be null");
        this.name = Objects.requireNonNull(name, "Item name must not be null");
        this.description = Objects.requireNonNull(description, "Item description must not be null");
        this.stackable = stackable;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public boolean isStackable() { return stackable; }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Item other)) {
            return false;
        }
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return name;
    }
}

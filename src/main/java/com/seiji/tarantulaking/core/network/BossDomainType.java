package com.seiji.tarantulaking.core.network;

/**
 * Identifies which Insect Boss Phase 2 atmosphere/BGM domain is active.
 */
public enum BossDomainType {
    NONE(0),
    POISON_MOON(1),
    UNDERWORLD_MOON(2);

    private final int id;

    BossDomainType(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public static BossDomainType byId(int id) {
        for (BossDomainType type : values()) {
            if (type.id == id) {
                return type;
            }
        }
        return NONE;
    }
}

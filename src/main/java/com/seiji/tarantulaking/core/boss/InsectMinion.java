package com.seiji.tarantulaking.core.boss;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Common interface for minions summoned by any boss in the Insect Boss Series.
 */
public interface InsectMinion {
    @Nullable
    UUID getOwnerBossUUID();

    void setOwnerBossUUID(@Nullable UUID uuid);
}

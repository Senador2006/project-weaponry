package com.betterpvp.throwing;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.betterpvp.config.ServerConfig;

import net.minecraft.world.entity.Entity;

/**
 * One throw (v1.2.0, Etapa F): the real projectile and its Aumentar copies share this, so the same
 * target takes at most {@code augmentMaxHits} of them. Lives only as long as the projectiles.
 */
public final class Volley {
    private final Map<UUID, Integer> hits = new HashMap<>();

    public static int maxHits() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.AUGMENT_MAX_HITS.getAsInt() : 3;
    }

    /** How many of this throw already hit {@code target}. */
    public int hitsOn(Entity target) {
        return hits.getOrDefault(target.getUUID(), 0);
    }

    public boolean canHit(Entity target) {
        return hitsOn(target) < maxHits();
    }

    /** Counts a hit; returns the new total on that target. */
    public int count(Entity target) {
        return hits.merge(target.getUUID(), 1, Integer::sum);
    }
}

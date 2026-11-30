package com.betterpvp.client.particle;

import org.slf4j.Logger;

import com.betterpvp.network.ParticleBurstPayload;
import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;

/**
 * Draws a {@link ParticleBurstPayload}: every point exactly as the vanilla particle packet would
 * (same spread and speed rules), so batching a shape doesn't change how it looks. Particle settings
 * (All / Decreased / Minimal) apply as usual.
 */
public final class ParticleBurstClient {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static void handle(ParticleBurstPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        RandomSource random = level.getRandom();
        float[] points = payload.points();
        int stride = payload.stride();
        try {
            for (int i = 0; i + stride <= points.length; i += stride) {
                double x = payload.x() + points[i];
                double y = payload.y() + points[i + 1];
                double z = payload.z() + points[i + 2];
                if (payload.count() == 0) {
                    double speed = payload.speed();
                    level.addParticle(payload.particle(), false, false, x, y, z,
                            speed * points[i + 3], speed * points[i + 4], speed * points[i + 5]);
                    continue;
                }
                for (int k = 0; k < payload.count(); k++) {
                    level.addParticle(payload.particle(), false, false,
                            x + random.nextGaussian() * payload.xDist(),
                            y + random.nextGaussian() * payload.yDist(),
                            z + random.nextGaussian() * payload.zDist(),
                            random.nextGaussian() * payload.speed(),
                            random.nextGaussian() * payload.speed(),
                            random.nextGaussian() * payload.speed());
                }
            }
        } catch (Throwable e) {
            LOGGER.warn("Could not spawn particle burst {}", payload.particle(), e);
        }
    }

    private ParticleBurstClient() {}
}

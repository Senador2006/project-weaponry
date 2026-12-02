package com.betterpvp;

import org.slf4j.Logger;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModItems;
import com.betterpvp.registry.ModLootModifiers;
import com.betterpvp.registry.ModSounds;
import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Entry point for Project Weaponry (both sides).
 * See docs/DESIGN.md for the full feature design.
 */
@Mod(BetterPvP.MODID)
public class BetterPvP {
    public static final String MODID = "betterpvp";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BetterPvP(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);

        ModAttachments.register(modEventBus);
        com.betterpvp.registry.ModBlocks.register(modEventBus);
        ModEntities.register(modEventBus);
        com.betterpvp.registry.ModDataComponents.register(modEventBus);
        ModItems.register(modEventBus);
        com.betterpvp.registry.ModCreativeTab.register(modEventBus);
        com.betterpvp.registry.ModEffects.register(modEventBus);
        com.betterpvp.registry.ModParticles.register(modEventBus);
        com.betterpvp.registry.ModEnchantmentEffects.register(modEventBus);
        ModLootModifiers.register(modEventBus);
        com.betterpvp.registry.ModFeatures.register(modEventBus);
        ModSounds.register(modEventBus);
        com.betterpvp.gametest.BetterPvPGameTests.register(modEventBus);

        // Server config: balance values and feature toggles (synced to clients).
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Project Weaponry loaded");
    }
}

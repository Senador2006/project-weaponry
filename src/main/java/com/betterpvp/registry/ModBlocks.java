package com.betterpvp.registry;

import com.betterpvp.BetterPvP;
import com.betterpvp.altar.AltarBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's blocks. */
public final class ModBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BetterPvP.MODID);

    // Ritual altars (v0.4.0), one per special item. Only found in the world (each in its own rare
    // structure) and in creative: they can't be crafted, broken in survival nor moved by pistons.

    /** Altar de Sangue: the Tridente de Sangue. */
    public static final DeferredBlock<AltarBlock> BLOOD_ALTAR = altar("blood_altar", AltarBlock.Kind.BLOOD,
            MapColor.COLOR_RED, SoundType.DEEPSLATE_BRICKS, 7);

    /** Altar do Ceifador: the Ceifadora. */
    public static final DeferredBlock<AltarBlock> REAPER_ALTAR = altar("reaper_altar", AltarBlock.Kind.REAPER,
            MapColor.COLOR_CYAN, SoundType.DEEPSLATE_TILES, 5);

    /** Altar do Abismo: the Lâmina do Abismo. */
    public static final DeferredBlock<AltarBlock> ABYSS_ALTAR = altar("abyss_altar", AltarBlock.Kind.ABYSS,
            MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE, 9);

    /** Altar Real: the Coroa. */
    public static final DeferredBlock<AltarBlock> ROYAL_ALTAR = altar("royal_altar", AltarBlock.Kind.ROYAL,
            MapColor.QUARTZ, SoundType.STONE, 10);

    /** Altar da Terra: the Rompe-Terra. */
    public static final DeferredBlock<AltarBlock> EARTH_ALTAR = altar("earth_altar", AltarBlock.Kind.EARTH,
            MapColor.TERRACOTTA_ORANGE, SoundType.TUFF_BRICKS, 8);

    /** Altar do Trovão: the Martelo do Trovão (its ritual only during a thunderstorm). */
    public static final DeferredBlock<AltarBlock> THUNDER_ALTAR = altar("thunder_altar", AltarBlock.Kind.THUNDER,
            MapColor.COLOR_LIGHT_BLUE, SoundType.COPPER, 9);

    /** Altar do Eco: the Besta Sônica. */
    public static final DeferredBlock<AltarBlock> ECHO_ALTAR = altar("echo_altar", AltarBlock.Kind.ECHO,
            MapColor.COLOR_CYAN, SoundType.SCULK_CATALYST, 6);

    /** Altar do Dragão: the Alabarda do Dragão (the one ritual that takes the Dragon Egg). */
    public static final DeferredBlock<AltarBlock> DRAGON_ALTAR = altar("dragon_altar", AltarBlock.Kind.DRAGON,
            MapColor.COLOR_PURPLE, SoundType.STONE, 11);

    /** Altar do Vento (v1.2.0): the Katana Atômica, on the terrace of the Torre do Vento. */
    public static final DeferredBlock<AltarBlock> WIND_ALTAR = altar("wind_altar", AltarBlock.Kind.WIND,
            MapColor.COLOR_LIGHT_GREEN, SoundType.BAMBOO_WOOD, 9);

    private static DeferredBlock<AltarBlock> altar(String name, AltarBlock.Kind kind, MapColor color, SoundType sound, int light) {
        return BLOCKS.registerBlock(name, properties -> new AltarBlock(kind, properties),
                properties -> properties.mapColor(color)
                        .strength(-1.0F, 3600000.0F)
                        .noLootTable()
                        .noOcclusion()
                        .sound(sound)
                        .lightLevel(state -> light)
                        .pushReaction(PushReaction.BLOCK));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }

    private ModBlocks() {}
}

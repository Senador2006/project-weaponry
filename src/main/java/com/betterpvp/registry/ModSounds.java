package com.betterpvp.registry;

import java.util.function.Supplier;

import com.betterpvp.BetterPvP;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The mod's own sound effects (assets/betterpvp/sounds.json). They're synthesized from scratch
 * by tools/sounds/synth.py.
 */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, BetterPvP.MODID);

    // Parry
    public static final Supplier<SoundEvent> PARRY_SUCCESS = register("parry.success");
    public static final Supplier<SoundEvent> PARRY_FAIL = register("parry.fail");
    public static final Supplier<SoundEvent> PARRY_RIPOSTE = register("parry.riposte");
    // Finishers
    public static final Supplier<SoundEvent> FINISHER_START = register("finisher.start");
    public static final Supplier<SoundEvent> FINISHER_IMPACT = register("finisher.impact");
    public static final Supplier<SoundEvent> FINISHER_SLASH = register("finisher.slash");
    public static final Supplier<SoundEvent> FINISHER_WHOOSH = register("finisher.whoosh");
    public static final Supplier<SoundEvent> FINISHER_SLOWMO = register("finisher.slowmo");
    public static final Supplier<SoundEvent> FINISHER_HEARTBEAT = register("finisher.heartbeat");
    public static final Supplier<SoundEvent> FINISHER_KILL = register("finisher.kill");
    // Dual-wield finisher
    public static final Supplier<SoundEvent> DUAL_DASH = register("finisher.dual_dash");
    public static final Supplier<SoundEvent> DUAL_SPIN = register("finisher.dual_spin");
    public static final Supplier<SoundEvent> DUAL_SLASH = register("finisher.dual_slash");
    public static final Supplier<SoundEvent> DUAL_CROSS = register("finisher.dual_cross");
    // Finisher signatures
    public static final Supplier<SoundEvent> IAI = register("finisher.iai");
    public static final Supplier<SoundEvent> SHEATHE = register("finisher.sheathe");
    public static final Supplier<SoundEvent> PIERCE = register("finisher.pierce");
    public static final Supplier<SoundEvent> GROUND_SLAM = register("finisher.ground_slam");
    public static final Supplier<SoundEvent> DIVE = register("finisher.dive");
    public static final Supplier<SoundEvent> BOW_RELEASE = register("finisher.bow_release");
    public static final Supplier<SoundEvent> ARROW_IMPACT = register("finisher.arrow_impact");
    // Weapons
    public static final Supplier<SoundEvent> STAB = register("weapon.stab");
    public static final Supplier<SoundEvent> HEAVY_CHARGE = register("weapon.heavy_charge");
    public static final Supplier<SoundEvent> HEAVY_SWING = register("weapon.heavy_swing");
    public static final Supplier<SoundEvent> HEAVY_HIT = register("weapon.heavy_hit");
    public static final Supplier<SoundEvent> GRAPPLE_FIRE = register("weapon.grapple_fire");
    public static final Supplier<SoundEvent> GRAPPLE_REEL = register("weapon.grapple_reel");
    public static final Supplier<SoundEvent> MACE_THROW = register("weapon.mace_throw");
    // Quick Swap (one per pair)
    public static final Supplier<SoundEvent> SWAP_RUPTURE = register("swap.rupture");
    public static final Supplier<SoundEvent> SWAP_GUARD_BREAK = register("swap.guard_break");
    public static final Supplier<SoundEvent> SWAP_METEOR = register("swap.meteor");
    public static final Supplier<SoundEvent> SWAP_REACH = register("swap.reach");
    public static final Supplier<SoundEvent> SWAP_BOARDING = register("swap.boarding");
    public static final Supplier<SoundEvent> SWAP_REAP = register("swap.reap");
    // Duplas
    public static final Supplier<SoundEvent> GLADIATOR_HARPOON = register("gladiator.harpoon");
    public static final Supplier<SoundEvent> GUARDIAN_COUNTER = register("guardian.counter");
    public static final Supplier<SoundEvent> BULWARK_CHARGE = register("bulwark.charge");

    // Dagger (v0.3.0)
    public static final Supplier<SoundEvent> DAGGER_STEALTH_IN = register("dagger.stealth_in");
    public static final Supplier<SoundEvent> DAGGER_STEALTH_OUT = register("dagger.stealth_out");
    public static final Supplier<SoundEvent> DAGGER_BACKSTAB = register("dagger.backstab");
    // Scythe (v0.3.0)
    public static final Supplier<SoundEvent> SCYTHE_UPPERCUT = register("scythe.uppercut");
    // Katana (v1.2.0): the Corte and the click of the sheath (the finisher's iai and sheathe, played lighter)
    public static final Supplier<SoundEvent> KATANA_SLASH = register("katana.slash");
    public static final Supplier<SoundEvent> KATANA_SHEATHE = register("katana.sheathe");
    // Glove (v0.3.0)
    public static final Supplier<SoundEvent> GLOVE_JAB = register("glove.jab");
    public static final Supplier<SoundEvent> GLOVE_HEAVY = register("glove.heavy");
    public static final Supplier<SoundEvent> GLOVE_BARRAGE = register("glove.barrage");
    // Bandagem
    public static final Supplier<SoundEvent> BANDAGE_USE = register("bandage.use");
    // Sangramento
    public static final Supplier<SoundEvent> BLEEDING_TICK = register("bleeding.tick");

    private static Supplier<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(BetterPvP.MODID, name)));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    private ModSounds() {}
}

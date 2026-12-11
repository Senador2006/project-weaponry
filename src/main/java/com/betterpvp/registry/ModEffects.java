package com.betterpvp.registry;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.BleedingEffect;
import com.betterpvp.combat.FuryEffect;
import com.betterpvp.combat.StolenHeartsEffect;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's status effects. */
public final class ModEffects {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, BetterPvP.MODID);

    /** Sangramento (v0.3.0): damage over time that ignores armor. */
    public static final DeferredHolder<MobEffect, BleedingEffect> BLEEDING = EFFECTS.register("bleeding", BleedingEffect::new);

    /** Tridente de Sangue perk (v0.4.0): max hearts taken from the target... */
    public static final DeferredHolder<MobEffect, StolenHeartsEffect> HEARTS_STOLEN = EFFECTS.register("hearts_stolen", StolenHeartsEffect::stolen);

    /** ...and given to the attacker, for the same time. */
    public static final DeferredHolder<MobEffect, StolenHeartsEffect> HEARTS_GAINED = EFFECTS.register("hearts_gained", StolenHeartsEffect::gained);

    /** Lâmina do Abismo perk (v0.4.0): no knockback; damage, life steal and the Exaustão after it in AbyssBlade. */
    public static final DeferredHolder<MobEffect, FuryEffect> FURY = EFFECTS.register("fury", FuryEffect::new);

    /** Ceifadora (v0.4.0), the opposite of Resistance: +20% damage taken per level (GrimReaper). */
    public static final DeferredHolder<MobEffect, com.betterpvp.combat.PlainEffect> VULNERABILITY = EFFECTS.register("vulnerability",
            () -> new com.betterpvp.combat.PlainEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x7A4A8C));

    /** Ceifadora (v0.4.0), the opposite of Jump Boost: -20% jump strength per level. */
    public static final DeferredHolder<MobEffect, com.betterpvp.combat.PlainEffect> LEADEN_FEET = EFFECTS.register("leaden_feet",
            () -> (com.betterpvp.combat.PlainEffect) new com.betterpvp.combat.PlainEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x4A4F5A)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath(BetterPvP.MODID, "effect.leaden_feet"),
                            -0.2, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Olho do Tempo (v1.3.2): time runs slower for whoever has it (moving, attacking, jumping, falling). */
    public static final DeferredHolder<MobEffect, com.betterpvp.trim.SlowMotionEffect> SLOW_MOTION = EFFECTS.register("slow_motion",
            com.betterpvp.trim.SlowMotionEffect::new);

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    private ModEffects() {}
}

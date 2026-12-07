package com.betterpvp.gadget;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.Bleeding;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModDataComponents;
import com.betterpvp.util.ParticleBurst;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * A Revestimento de Lâmina on a weapon (v1.1.0): the {@code betterpvp:blade_coating} component,
 * its kind and the hits left. Every melee hit that does damage with the coated weapon carries the
 * coating's effect and spends a hit; at 0 the coating is gone. One coating per weapon (a new one
 * replaces it). It adds to the weapon's own enchantments without stacking with the matching one:
 * the fire and the effects keep the longer of the two, never the sum.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public record BladeCoating(Kind kind, int hits) {
    public static final Codec<BladeCoating> CODEC = RecordCodecBuilder.create(i -> i.group(
            Kind.CODEC.fieldOf("kind").forGetter(BladeCoating::kind),
            Codec.intRange(1, 1000).fieldOf("hits").forGetter(BladeCoating::hits)).apply(i, BladeCoating::new));
    public static final StreamCodec<ByteBuf, BladeCoating> STREAM_CODEC = StreamCodec.composite(
            Kind.STREAM_CODEC, BladeCoating::kind, ByteBufCodecs.VAR_INT, BladeCoating::hits, BladeCoating::new);

    /** The four coatings and what each hit does. */
    public enum Kind implements StringRepresentable {
        /** Fire for 4 s (like Fire Aspect I). */
        INCENDIARY(ChatFormatting.GOLD, ParticleTypes.FLAME),
        /** Poison I for 3 s. */
        VENOMOUS(ChatFormatting.DARK_GREEN, ParticleTypes.ITEM_SLIME),
        /** Slowness II for 2 s and some frost on the screen (the powder snow's, never enough to hurt). */
        FROST(ChatFormatting.AQUA, ParticleTypes.SNOWFLAKE),
        /** Sangramento. */
        SERRATED(ChatFormatting.DARK_RED, ParticleTypes.CRIT);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], Kind::ordinal);

        public final ChatFormatting color;
        private final ParticleOptions particle;

        Kind(ChatFormatting color, ParticleOptions particle) {
            this.color = color;
            this.particle = particle;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** "Revestimento Incendiário"... */
        public Component displayName() {
            return Component.translatable("betterpvp.coating." + getSerializedName());
        }
    }

    /** Fire from the Incendiary coating: 4 s. */
    private static final int FIRE_TICKS = 80;
    /** Frost from the Frost coating: the overlay shows, but 140 (where freezing starts to hurt) is never reached. */
    private static final int FROST_TICKS = 100;

    /** Weapons a coating goes on: the melee ones, but not the special weapons of the altars (they have their own effects). */
    public static boolean canCoat(ItemStack stack) {
        if (stack.isEmpty() || WeaponRules.isSpecialWeapon(stack)) {
            return false;
        }
        return WeaponRules.isSword(stack) || WeaponRules.isAxe(stack) || WeaponRules.isMace(stack) || WeaponRules.isSpear(stack)
                || WeaponRules.isDagger(stack) || WeaponRules.isScythe(stack) || WeaponRules.isGlove(stack) || stack.is(Items.TRIDENT)
                || WeaponRules.isKatana(stack) || WeaponRules.isStaff(stack); // v1.2.0 (not the kunai and shuriken: they aren't melee)
    }

    /** What a hit with this coating does to {@code target}. */
    public void strike(ServerLevel level, LivingEntity attacker, LivingEntity target) {
        switch (kind) {
            case INCENDIARY -> target.igniteForTicks(FIRE_TICKS); // keeps the longer fire (Fire Aspect's or this)
            case VENOMOUS -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), attacker);
            case FROST -> {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), attacker);
                target.setTicksFrozen(Math.max(target.getTicksFrozen(), FROST_TICKS));
            }
            case SERRATED -> Bleeding.apply(target, attacker);
        }
        ParticleBurst.of(kind.particle, 8, 0.25, 0.3, 0.25, 0.05).at(target.getX(), target.getY(0.6), target.getZ()).send(level);
    }

    /** A melee hit with a coated weapon: its effect, and one hit fewer. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level) || event.getHealthDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof LivingEntity attacker) || event.getSource().getDirectEntity() != attacker) {
            return; // only melee: the attacker hit with what it holds
        }
        ItemStack weapon = attacker.getMainHandItem();
        BladeCoating coating = weapon.get(ModDataComponents.BLADE_COATING.get());
        if (coating == null) {
            return;
        }
        coating.strike(level, attacker, target);
        if (coating.hits() <= 1) {
            weapon.remove(ModDataComponents.BLADE_COATING.get());
            TrainingDummy.annotate(target, Component.translatable("betterpvp.coating.worn_off", coating.kind().displayName())
                    .withStyle(ChatFormatting.GRAY));
        } else {
            weapon.set(ModDataComponents.BLADE_COATING.get(), new BladeCoating(coating.kind(), coating.hits() - 1));
        }
    }
}

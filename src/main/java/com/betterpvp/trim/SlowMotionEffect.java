package com.betterpvp.trim;

import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModEffects;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Câmera Lenta (v1.3.2, the Olho do Tempo): not Slowness but time itself running slower for the one
 * who has it. With a time scale {@code s} (0.4 = 40%), moving, attacking, jumping, mining and using
 * items all go at {@code s}, and gravity at {@code s²}, so a jump is just as high but takes
 * {@code 1/s} as long, like a slowed-down film. The scale is read from the config when the effect
 * starts.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SlowMotionEffect extends MobEffect {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "effect.slow_motion");
    /** What time scales directly (speeds); gravity goes with the square, see {@link #addAttributeModifiers}. */
    private static final List<Holder<Attribute>> LINEAR = List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED,
            Attributes.ATTACK_SPEED, Attributes.JUMP_STRENGTH, Attributes.BLOCK_BREAK_SPEED);

    public SlowMotionEffect() {
        super(MobEffectCategory.HARMFUL, 0x3FCF7A);
    }

    /** How fast time runs under the effect, 0.1 to 0.9. */
    public static double timeScale() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.TIME_EYE_TIME_SCALE.get() : 0.4;
    }

    @Override
    public void addAttributeModifiers(AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(attributes, amplifier);
        double scale = timeScale();
        for (Holder<Attribute> attribute : LINEAR) {
            set(attributes, attribute, scale - 1.0);
        }
        set(attributes, Attributes.GRAVITY, scale * scale - 1.0);
    }

    @Override
    public void removeAttributeModifiers(AttributeMap attributes) {
        super.removeAttributeModifiers(attributes);
        for (Holder<Attribute> attribute : LINEAR) {
            remove(attributes, attribute);
        }
        remove(attributes, Attributes.GRAVITY);
    }

    private static void set(AttributeMap attributes, Holder<Attribute> attribute, double amount) {
        AttributeInstance instance = attributes.getInstance(attribute);
        if (instance != null) {
            instance.removeModifier(ID);
            instance.addTransientModifier(new AttributeModifier(ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void remove(AttributeMap attributes, Holder<Attribute> attribute) {
        AttributeInstance instance = attributes.getInstance(attribute);
        if (instance != null) {
            instance.removeModifier(ID);
        }
    }

    public static boolean has(LivingEntity entity) {
        return entity.hasEffect(ModEffects.SLOW_MOTION);
    }

    /**
     * Using an item (drawing a bow, eating, raising a shield) slows down too: on the ticks time
     * "skips" for the entity, the use gets one tick longer.
     */
    @SubscribeEvent
    static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        LivingEntity entity = event.getEntity();
        if (!has(entity)) {
            return;
        }
        double lost = 1.0 - timeScale();
        if ((int) (entity.tickCount * lost) != (int) ((entity.tickCount - 1) * lost)) {
            event.setDuration(event.getDuration() + 1);
        }
    }
}

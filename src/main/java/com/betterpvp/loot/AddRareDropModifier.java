package com.betterpvp.loot;

import com.betterpvp.config.ServerConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * The rare vanilla weapons made easier to get (v1.3.3), with the chances in the config's
 * {@code rareDrops}. The tables are in data/betterpvp/loot_modifiers/rare_*.json.
 * <ul>
 * <li>{@code trial_heavy_core} / {@code ominous_heavy_core}: a Heavy Core (the mace's core) in a
 * trial chamber vault's reward, normal or ominous, on top of vanilla's.</li>
 * <li>{@code drowned_trident}: a drowned killed by a player drops a trident. One holding a trident
 * drops that one (with its wear) at {@code drownedHeldTridentChance} instead of vanilla's 8.5%,
 * and then not a second one from its hand.</li>
 * </ul>
 */
public class AddRareDropModifier extends LootModifier {
    public enum Kind implements StringRepresentable {
        TRIAL_HEAVY_CORE("trial_heavy_core"),
        OMINOUS_HEAVY_CORE("ominous_heavy_core"),
        DROWNED_TRIDENT("drowned_trident");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final MapCodec<AddRareDropModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
            .and(Kind.CODEC.fieldOf("kind").forGetter(modifier -> modifier.kind))
            .apply(instance, AddRareDropModifier::new));

    private final Kind kind;

    public AddRareDropModifier(LootItemCondition[] conditions, int priority, Kind kind) {
        super(conditions, priority);
        this.kind = kind;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        RandomSource random = context.getRandom();
        switch (kind) {
            case TRIAL_HEAVY_CORE, OMINOUS_HEAVY_CORE -> {
                if (random.nextDouble() < chance(kind) && generatedLoot.stream().noneMatch(stack -> stack.is(Items.HEAVY_CORE))) {
                    generatedLoot.add(new ItemStack(Items.HEAVY_CORE));
                }
            }
            case DROWNED_TRIDENT -> dropTrident(generatedLoot, context, random);
        }
        return generatedLoot;
    }

    private static void dropTrident(ObjectArrayList<ItemStack> generatedLoot, LootContext context, RandomSource random) {
        if (generatedLoot.stream().anyMatch(stack -> stack.is(Items.TRIDENT))) {
            return;
        }
        Entity entity = context.getOptionalParameter(LootContextParams.THIS_ENTITY);
        ItemStack held = entity instanceof LivingEntity living ? living.getItemBySlot(EquipmentSlot.MAINHAND) : ItemStack.EMPTY;
        if (held.is(Items.TRIDENT)) {
            if (random.nextDouble() < heldChance()) {
                generatedLoot.add(held.copy());
                // the loot table drops before the equipment: no second trident from the hand
                ((LivingEntity) entity).setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        } else if (random.nextDouble() < chance(Kind.DROWNED_TRIDENT)) {
            generatedLoot.add(worn(new ItemStack(Items.TRIDENT), random));
        }
    }

    /** Worn like a mob's dropped equipment (vanilla's formula): rarely new, usually well used. */
    private static ItemStack worn(ItemStack stack, RandomSource random) {
        int max = stack.getMaxDamage();
        if (max > 0) {
            stack.setDamageValue(max - random.nextInt(1 + random.nextInt(Math.max(max - 3, 1))));
        }
        return stack;
    }

    public static double chance(Kind kind) {
        if (!ServerConfig.SPEC.isLoaded()) {
            return switch (kind) {
                case TRIAL_HEAVY_CORE -> 0.05;
                case OMINOUS_HEAVY_CORE -> 0.2;
                case DROWNED_TRIDENT -> 0.05;
            };
        }
        return switch (kind) {
            case TRIAL_HEAVY_CORE -> ServerConfig.TRIAL_HEAVY_CORE_CHANCE.get();
            case OMINOUS_HEAVY_CORE -> ServerConfig.OMINOUS_HEAVY_CORE_CHANCE.get();
            case DROWNED_TRIDENT -> ServerConfig.DROWNED_TRIDENT_CHANCE.get();
        };
    }

    public static double heldChance() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.DROWNED_HELD_TRIDENT_CHANCE.get() : 0.5;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}

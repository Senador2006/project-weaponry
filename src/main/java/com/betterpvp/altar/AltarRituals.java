package com.betterpvp.altar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;
import com.mojang.serialization.JsonOps;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/**
 * The altar rituals (v0.4.0), loaded from {@code data/<namespace>/altar_ritual/*.json} (format in
 * {@link AltarRitual}). Each ritual is done at its own altar ({@link AltarBlock}); the catalyst of a
 * ritual used at another altar only says where it belongs.
 *
 * <p>How a ritual is done: drop the offerings on top of the altar, then use the altar holding the
 * catalyst. If everything is there (and it's night, or a thunderstorm, when the ritual asks for it), the offerings are
 * used up, the player pays the health cost and the catalyst turns into the result, keeping its
 * enchantments, name and other data (repaired). Using the altar with an empty hand lists the rituals.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class AltarRituals {
    private static final FileToIdConverter LISTER = FileToIdConverter.json("altar_ritual");
    /** Where offerings count: the block above the altar, a bit wider so items that roll off still count. */
    private static final double OFFERING_SPREAD = 0.75;

    private static volatile Map<Identifier, AltarRitual> rituals = Map.of();

    public static Map<Identifier, AltarRitual> all() {
        return rituals;
    }

    /** The rituals done at {@code altar}. */
    public static List<AltarRitual> forAltar(net.minecraft.world.level.block.Block altar) {
        return rituals.values().stream().filter(ritual -> ritual.altar().value() == altar).toList();
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "altar_rituals"), new Loader());
    }

    private static final class Loader extends SimplePreparableReloadListener<Map<Identifier, AltarRitual>> {
        @Override
        protected Map<Identifier, AltarRitual> prepare(ResourceManager manager, ProfilerFiller profiler) {
            Map<Identifier, AltarRitual> result = new HashMap<>();
            SimpleJsonResourceReloadListener.scanDirectory(manager, LISTER, getRegistryLookup().createSerializationContext(JsonOps.INSTANCE),
                    AltarRitual.CODEC, result);
            return result;
        }

        @Override
        protected void apply(Map<Identifier, AltarRitual> loaded, ResourceManager manager, ProfilerFiller profiler) {
            rituals = Map.copyOf(loaded);
            BetterPvP.LOGGER.info("Loaded {} altar rituals", loaded.size());
        }
    }

    // ------------------------------------------------------------------ doing a ritual

    /** Outcome of using the altar with an item. */
    public enum Result { DONE, FAILED, NO_RITUAL }

    /** {@code player} used the altar at {@code pos} holding {@code held} in {@code hand}. */
    public static Result tryRitual(ServerLevel level, BlockPos pos, ServerPlayer player, InteractionHand hand, ItemStack held) {
        if (AltarCeremony.isRunning(level, pos)) {
            return Result.FAILED; // one at a time
        }
        List<ItemEntity> onAltar = offeringsOn(level, pos);
        net.minecraft.world.level.block.Block altar = level.getBlockState(pos).getBlock();
        AltarRitual best = null;
        AltarRitual elsewhere = null;
        for (AltarRitual ritual : rituals.values()) {
            if (!ritual.catalyst().test(held)) {
                continue;
            }
            if (ritual.altar().value() != altar) {
                elsewhere = ritual; // this item's ritual is done at another altar
                continue;
            }
            best = ritual;
            if (plan(ritual, onAltar) != null) {
                break;
            }
        }
        if (best == null) {
            if (elsewhere != null) {
                player.sendOverlayMessage(Component.translatable("betterpvp.altar.wrong_altar",
                        elsewhere.altar().value().getName()).withStyle(ChatFormatting.RED));
                fizzle(level, pos);
                return Result.FAILED;
            }
            return Result.NO_RITUAL;
        }
        Map<ItemEntity, Integer> plan = plan(best, onAltar);
        if (plan == null) {
            player.sendSystemMessage(Component.translatable("betterpvp.altar.missing").withStyle(ChatFormatting.RED));
            player.sendSystemMessage(describe(best));
            fizzle(level, pos);
            return Result.FAILED;
        }
        if (best.nightOnly() && !isNight(level)) {
            player.sendOverlayMessage(Component.translatable("betterpvp.altar.needs_night").withStyle(ChatFormatting.RED));
            fizzle(level, pos);
            return Result.FAILED;
        }
        if (best.thunderOnly() && !level.isThundering()) {
            player.sendOverlayMessage(Component.translatable("betterpvp.altar.needs_thunder").withStyle(ChatFormatting.RED));
            fizzle(level, pos);
            return Result.FAILED;
        }
        if (!player.hasInfiniteMaterials() && player.getHealth() - best.healthCost() < 1.0F) {
            player.sendOverlayMessage(Component.translatable("betterpvp.altar.needs_blood", hearts(best.healthCost())).withStyle(ChatFormatting.RED));
            fizzle(level, pos);
            return Result.FAILED;
        }

        int ticks = ServerConfig.ALTAR_CEREMONY_TICKS.getAsInt();
        if (ticks > 0) {
            AltarCeremony.start(level, pos, player, hand, held, best, plan, ticks);
        } else {
            perform(level, pos, player, hand, held, best, plan);
        }
        return Result.DONE;
    }

    /** Night for the rituals; dimensions with a fixed time (Nether, End) always count. */
    public static boolean isNight(ServerLevel level) {
        return level.dimensionType().hasFixedTime() || !level.isBrightOutside();
    }

    /**
     * Does {@code ritual} at once (all checks passed): pays with {@code plan} and the blood, and transforms
     * {@code held}. Since v1.4.0 only without the ceremony ({@code altarCeremonyTicks} = 0).
     */
    public static ItemStack perform(ServerLevel level, BlockPos pos, ServerPlayer player, InteractionHand hand, ItemStack held,
                                    AltarRitual ritual, Map<ItemEntity, Integer> plan) {
        ItemStack result = payAndTransform(level, player, held, ritual, plan);
        if (!give(player, hand, result)) {
            player.drop(result, false);
        }
        celebrate(level, pos, player);
        done(level, pos, player, result);
        return result;
    }

    /** Uses up the offerings, the blood and one {@code held}: what that one became. */
    static ItemStack payAndTransform(ServerLevel level, ServerPlayer player, ItemStack held, AltarRitual ritual, Map<ItemEntity, Integer> plan) {
        // Pay: the offerings, then the blood.
        plan.forEach((entity, count) -> {
            ItemStack stack = entity.getItem().copy();
            stack.shrink(count);
            if (stack.isEmpty()) {
                entity.discard();
            } else {
                entity.setItem(stack);
            }
        });
        // The price is taken straight from the health: no armor, Resistance or spawn protection
        // makes the ritual cheaper (it can't kill: tryRitual checks the health first).
        if (ritual.healthCost() > 0.0F && !player.hasInfiniteMaterials()) {
            player.setHealth(Math.max(1.0F, player.getHealth() - ritual.healthCost()));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0F, 0.7F);
        }

        // The catalyst becomes the result, keeping its data (enchantments, name...), repaired. Enchantments
        // the result can't take (a sword's Sweeping Edge on the Lâmina do Abismo) are dropped.
        ItemStack result = held.transmuteCopy(ritual.result().value(), 1);
        result.remove(DataComponents.DAMAGE);
        if (!result.is(net.minecraft.tags.ItemTags.TRIMMABLE_ARMOR)) {
            result.remove(DataComponents.TRIM); // a trimmed golden helmet: the Coroa takes no trims
        }
        net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(result,
                enchantments -> enchantments.removeIf(enchantment -> !result.supportsEnchantment(enchantment)));
        held.shrink(1);
        return result;
    }

    /** Into {@code hand} if it's free, else into the inventory. False when there's no room: {@code result} is still whole. */
    static boolean give(ServerPlayer player, InteractionHand hand, ItemStack result) {
        if (player.getItemInHand(hand).isEmpty()) {
            player.setItemInHand(hand, result);
            return true;
        }
        // checked here: in creative, add() to a full inventory says yes and throws the item away
        return player.getInventory().getFreeSlot() >= 0 && player.getInventory().add(result);
    }

    static void done(ServerLevel level, BlockPos pos, ServerPlayer player, ItemStack result) {
        player.sendSystemMessage(Component.translatable("betterpvp.altar.done", result.getHoverName()).withStyle(ChatFormatting.DARK_RED));
        com.betterpvp.combat.SpecialItems.announceMade(player, result, level.getBlockState(pos).getBlock());
    }

    /** The item entities lying on top of the altar. */
    public static List<ItemEntity> offeringsOn(ServerLevel level, BlockPos pos) {
        AABB area = new AABB(pos.above()).inflate(OFFERING_SPREAD, 0.5, OFFERING_SPREAD);
        return level.getEntitiesOfClass(ItemEntity.class, area, entity -> entity.isAlive() && !entity.getItem().isEmpty() && !AltarCeremony.isResult(entity));
    }

    /**
     * Which item entities pay for each offering and how many items from each, or null if something
     * is missing. Each offering takes from whatever matches it first; an entity can pay for more
     * than one offering if its stack is big enough.
     */
    public static @Nullable Map<ItemEntity, Integer> plan(AltarRitual ritual, List<ItemEntity> onAltar) {
        Map<ItemEntity, Integer> taken = new HashMap<>();
        for (AltarRitual.Offering offering : ritual.offerings()) {
            int needed = offering.count();
            for (ItemEntity entity : onAltar) {
                if (needed <= 0) {
                    break;
                }
                ItemStack stack = entity.getItem();
                if (!offering.item().test(stack)) {
                    continue;
                }
                int left = stack.getCount() - taken.getOrDefault(entity, 0);
                int use = Math.min(left, needed);
                if (use > 0) {
                    taken.merge(entity, use, Integer::sum);
                    needed -= use;
                }
            }
            if (needed > 0) {
                return null;
            }
        }
        return taken;
    }

    // ------------------------------------------------------------------ text

    /** "Tridente → Tridente de Sangue: 1× Coração do Mar, 4× ... (à noite, custa 5 ❤)". */
    public static Component describe(AltarRitual ritual) {
        MutableComponent line = Component.empty().withStyle(ChatFormatting.GRAY)
                .append(name(ritual.catalyst()).copy().withStyle(ChatFormatting.WHITE))
                .append(" → ")
                .append(new ItemStack(ritual.result()).getHoverName().copy().withStyle(ChatFormatting.DARK_RED))
                .append(": ");
        List<Component> parts = new ArrayList<>();
        for (AltarRitual.Offering offering : ritual.offerings()) {
            parts.add(Component.literal(offering.count() + "× ").append(name(offering.item())));
        }
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                line.append(", ");
            }
            line.append(parts.get(i));
        }
        if (ritual.nightOnly()) {
            line.append(" ").append(Component.translatable("betterpvp.altar.at_night"));
        }
        if (ritual.thunderOnly()) {
            line.append(" ").append(Component.translatable("betterpvp.altar.in_thunder"));
        }
        if (ritual.healthCost() > 0.0F) {
            line.append(" ").append(Component.translatable("betterpvp.altar.cost", hearts(ritual.healthCost())).withStyle(ChatFormatting.RED));
        }
        return line;
    }

    private static Component name(Ingredient ingredient) {
        return ingredient.items().findFirst().map(item -> new ItemStack(item).getHoverName()).orElse(Component.literal("?"));
    }

    private static String hearts(float health) {
        float hearts = health / 2.0F;
        return hearts == Math.floor(hearts) ? String.valueOf((int) hearts) : String.valueOf(hearts);
    }

    // ------------------------------------------------------------------ effects

    private static void fizzle(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.25, 0.1, 0.25, 0.01);
    }

    static void celebrate(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Vec3 top = Vec3.atCenterOf(pos).add(0.0, 0.6, 0.0);
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.snapTo(top.x, pos.getY() + 1.0, top.z);
            level.addFreshEntity(bolt);
        }
        level.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.BLOCKS, 0.5F, 1.4F);
        level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.6F);
        // The altar's own fire: a ring in its colour and its particles climbing in a double spiral.
        if (level.getBlockState(pos).getBlock() instanceof AltarBlock altar) {
            LegendaryEffects.shockRing(level, Vec3.atBottomCenterOf(pos), 4.0, altar.kind().rgb, 0);
            LegendaryEffects.shockRing(level, Vec3.atBottomCenterOf(pos), 2.5, altar.kind().rgb, 5);
            ParticleBurst spiral = ParticleBurst.of(altar.kind().particle(), 0, 0.0, 0.0, 0.0, 1.0);
            for (int i = 0; i < 56; i++) {
                double turn = i / 2 * 0.42 + (i % 2) * Math.PI;
                double x = Math.cos(turn);
                double z = Math.sin(turn);
                spiral.at(top.x + x * 0.75, top.y - 0.4 + i * 0.045, top.z + z * 0.75, -z * 0.03, 0.03, x * 0.03);
            }
            spiral.send(level);
        }
        level.sendParticles(ModParticles.BLOOD.get(), player.getX(), player.getY(0.6), player.getZ(), 25, 0.3, 0.4, 0.3, 0.0); // its price
    }

    private AltarRituals() {}
}

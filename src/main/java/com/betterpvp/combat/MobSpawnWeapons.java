package com.betterpvp.combat;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModItems;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * The new weapons in the mobs' spawn lists (0.3.0). Nothing vanilla is taken out: when a mob
 * spawns holding one of the melee weapons of its vanilla list, the dagger, the scythe and the
 * glove of the same material join that list as equal entries. The mob keeps its vanilla weapon
 * with chance {@code vanilla / (vanilla + 3)} and otherwise gets one of the new ones (with the
 * enchantments vanilla rolled, when they fit). How often a mob gets a weapon at all is vanilla's.
 *
 * <ul>
 * <li>Zombie, Husk, Zombie Villager: iron sword, spear, shovel + iron dagger, scythe, glove.</li>
 * <li>Zombified Piglin, Piglin (its melee half; the crossbow stays 50%): golden sword, spear + golden trio.</li>
 * <li>Piglin Brute: golden axe + golden trio. Wither Skeleton: stone sword + stone trio.
 * Vindicator: iron axe + iron trio.</li>
 * <li>v1.2.0: the katana and the staff of the same material join each list too, as equal entries
 * ({@code mobSpawnKatanaStaff}).</li>
 * </ul>
 * The spawn marks the mob (FinalizeSpawnEvent runs before vanilla picks the equipment) and the
 * roll happens when it joins the level, so mobs placed by world generation get it too.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class MobSpawnWeapons {
    private static final String ROLL_TAG = BetterPvP.MODID + ":roll_spawn_weapon";

    private record Pool(List<Item> vanilla, List<Supplier<? extends Item>> added, List<Supplier<? extends Item>> samurai) {
        Pool(List<Item> vanilla, List<Supplier<? extends Item>> added) {
            this(vanilla, added, samuraiOf(added));
        }

        /** The new weapons in play: the trio, plus the katana and staff of the same material (v1.2.0, {@code mobSpawnKatanaStaff}). */
        List<Supplier<? extends Item>> all() {
            if (!ServerConfig.SPEC.isLoaded() || !ServerConfig.MOB_SPAWN_KATANA_STAFF.getAsBoolean()) {
                return added;
            }
            List<Supplier<? extends Item>> all = new java.util.ArrayList<>(added);
            all.addAll(samurai);
            return all;
        }
    }

    private static List<Supplier<? extends Item>> samuraiOf(List<Supplier<? extends Item>> trio) {
        Supplier<? extends Item> first = trio.get(0);
        if (first == ModItems.IRON_DAGGER) {
            return List.of(ModItems.IRON_KATANA, ModItems.IRON_STAFF);
        }
        if (first == ModItems.GOLDEN_DAGGER) {
            return List.of(ModItems.GOLDEN_KATANA, ModItems.GOLDEN_STAFF);
        }
        return List.of(ModItems.STONE_KATANA, ModItems.STONE_STAFF);
    }

    private static final List<Supplier<? extends Item>> IRON = List.of(ModItems.IRON_DAGGER, ModItems.IRON_SCYTHE, ModItems.IRON_GLOVE);
    private static final List<Supplier<? extends Item>> GOLD = List.of(ModItems.GOLDEN_DAGGER, ModItems.GOLDEN_SCYTHE, ModItems.GOLDEN_GLOVE);
    private static final List<Supplier<? extends Item>> STONE = List.of(ModItems.STONE_DAGGER, ModItems.STONE_SCYTHE, ModItems.STONE_GLOVE);

    private static final Pool ZOMBIE = new Pool(List.of(Items.IRON_SWORD, Items.IRON_SPEAR, Items.IRON_SHOVEL), IRON);
    private static final Pool PIGLIN = new Pool(List.of(Items.GOLDEN_SWORD, Items.GOLDEN_SPEAR), GOLD);
    private static final Map<EntityType<?>, Pool> POOLS = Map.of(
            EntityTypes.ZOMBIE, ZOMBIE,
            EntityTypes.HUSK, ZOMBIE,
            EntityTypes.ZOMBIE_VILLAGER, ZOMBIE,
            EntityTypes.ZOMBIFIED_PIGLIN, PIGLIN,
            EntityTypes.PIGLIN, PIGLIN,
            EntityTypes.PIGLIN_BRUTE, new Pool(List.of(Items.GOLDEN_AXE), GOLD),
            EntityTypes.WITHER_SKELETON, new Pool(List.of(Items.STONE_SWORD), STONE),
            EntityTypes.VINDICATOR, new Pool(List.of(Items.IRON_AXE), IRON));

    /** Marks a mob of a listed type that is spawning (not converting from another mob). */
    @SubscribeEvent
    static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (POOLS.containsKey(mob.getType()) && event.getSpawnType() != EntitySpawnReason.CONVERSION) {
            mob.getPersistentData().putBoolean(ROLL_TAG, true);
        }
    }

    /** Vanilla picked the equipment by now: roll the new weapons in. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)
                || !mob.getPersistentData().getBooleanOr(ROLL_TAG, false)) {
            return;
        }
        mob.getPersistentData().remove(ROLL_TAG);
        if (ServerConfig.MOB_SPAWN_WEAPONS.getAsBoolean()) {
            roll(mob, mob.getRandom());
        }
    }

    /**
     * Rolls {@code mob}'s main-hand weapon against its list with the new weapons in. Returns
     * whether it got a new one (it keeps its weapon if it isn't one of its list's).
     */
    public static boolean roll(Mob mob, RandomSource random) {
        Pool pool = POOLS.get(mob.getType());
        ItemStack held = mob.getMainHandItem();
        if (pool == null || !pool.vanilla().contains(held.getItem())) {
            return false;
        }
        List<Supplier<? extends Item>> added = pool.all();
        int pick = random.nextInt(pool.vanilla().size() + added.size());
        if (pick < pool.vanilla().size()) {
            return false; // a vanilla entry of the list: it stays as vanilla rolled it
        }
        ItemStack weapon = new ItemStack(added.get(pick - pool.vanilla().size()).get());
        ItemEnchantments enchantments = held.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : enchantments.entrySet()) {
            Holder<Enchantment> enchantment = entry.getKey();
            if (enchantment.value().canEnchant(weapon)) {
                weapon.enchant(enchantment, entry.getIntValue());
            }
        }
        mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        return true;
    }

    private MobSpawnWeapons() {}
}

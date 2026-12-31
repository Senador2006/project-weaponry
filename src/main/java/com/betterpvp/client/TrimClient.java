package com.betterpvp.client;

import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.client.finisher.FinisherClient;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.network.CombatActionPayload;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.trim.TrimAbilities;
import com.betterpvp.trim.TrimAbility;
import com.betterpvp.trim.TrimCombo;
import com.betterpvp.trim.TrimLoadout;
import com.betterpvp.trim.TrimSets;
import com.betterpvp.trim.TrimState;
import com.betterpvp.trim.WildAbility;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Client side of Trims for the Win (v1.3.0): the key (the server decides), the trim icon left of
 * the hotbar with its recharge and the time left, the "Conjunto Costa (3/4)" tooltip line on the
 * armor, and the Selvagem's wall climbing (moved here, like the Dash).
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class TrimClient {
    private static final int SLOT = 18;
    /** Hotbar half width (91) + room for the off-hand slot (29) + a margin. */
    private static final int LEFT_OF_CENTER = 91 + 29 + 6;
    private static final int COLOR_BACKGROUND = 0x90000000;
    private static final int COLOR_READY = 0xFF55FFFF;
    private static final int COLOR_ACTIVE = 0xFF55FF55;
    private static final int COLOR_WAITING = 0x60FFFFFF;
    private static final int COLOR_SHADE = 0xA0000000;
    private static final String WILD = TrimPatterns.WILD.identifier().toString();

    // ------------------------------------------------------------------ key

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (ModKeyMappings.TRIM_ABILITY.consumeClick()) {
            LocalPlayer player = minecraft.player;
            if (player != null && minecraft.gui.screen() == null && HorseRaceClient.reopen()) {
                continue; // a Horse Gambler pick left open (v1.3.3)
            }
            if (player != null && minecraft.gui.screen() == null && !FinisherClient.isLocalCinematic()
                    && TrimLoadout.of(player) != null) {
                ClientPacketDistributor.sendToServer(new CombatActionPayload(CombatActionPayload.Action.TRIM_ABILITY));
            }
        }
    }

    // ------------------------------------------------------------------ Selvagem: climbing

    /** Before the local player moves: pushing against a wall climbs it, sneaking holds on, otherwise it slides down slowly. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || !player.getData(ModAttachments.TRIMS).isActive(WILD)
                || player.getAbilities().flying || player.isPassenger() || !WildAbility.againstWall(player)) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double climb = ServerConfig.SPEC.isLoaded() ? ServerConfig.WILD_CLIMB_SPEED.get() : 0.15;
        double y;
        if (player.input.hasForwardImpulse() || player.input.keyPresses.jump()) {
            y = climb;
        } else if (player.input.keyPresses.shift()) {
            y = Math.max(motion.y, 0.0);
        } else {
            y = Math.max(motion.y, -0.15);
        }
        player.setDeltaMovement(motion.x, y, motion.z);
        player.resetFallDistance();
    }

    // ------------------------------------------------------------------ HUD

    @SubscribeEvent
    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "trim_ability"), TrimClient::render);
    }

    /**
     * How much room the trim icon takes left of the hotbar (0 without a set or combination): the
     * Quick Swap slots start that much farther left, so the two never overlap (v1.3.3).
     */
    public static int reservedWidth(LocalPlayer player) {
        return player.isSpectator() || TrimLoadout.of(player) == null ? 0 : SLOT + 4;
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || minecraft.level == null || minecraft.gui.hud.isHidden()) { // F1 hides it too
            return;
        }
        TrimLoadout loadout = TrimLoadout.of(player);
        if (loadout == null) {
            return;
        }
        TrimAbility ability = loadout.ability();
        String id = loadout.id();
        TrimState state = player.getData(ModAttachments.TRIMS);
        long now = minecraft.level.getGameTime();
        int charges = ability.durationTicks() > 0 ? 1 : Math.max(1, ability.charges());
        int ready = state.readyCharges(id, charges, now);
        TrimState.Cooldown next = state.soonest(id, charges);
        int x = graphics.guiWidth() / 2 - LEFT_OF_CENTER - SLOT;
        int y = graphics.guiHeight() - SLOT - 2;

        graphics.fill(x, y, x + SLOT, y + SLOT, COLOR_BACKGROUND);
        graphics.item(new ItemStack(loadout.icon()), x + 1, y + 1);

        String label = null;
        int border;
        if (state.isActive(id)) {
            border = COLOR_ACTIVE;
            long left = Math.max(0L, state.activeEnd - now);
            // the time left drains like a bar under the icon
            long total = Math.max(1L, state.activeEnd - state.activeStart);
            graphics.fill(x, y + SLOT, x + (int) (SLOT * left / total), y + SLOT + 2, COLOR_ACTIVE);
            label = seconds(left);
        } else if (ready == 0 || now < state.warmupEnd) {
            border = COLOR_WAITING;
            long readyAt = ready == 0 ? Math.max(next.readyAt(), state.warmupEnd) : state.warmupEnd;
            long total = now < state.warmupEnd && state.warmupEnd >= readyAt
                    ? Math.max(1, TrimAbilities.warmupTicks())
                    : Math.max(1, next.total());
            long left = readyAt - now;
            int shade = (int) Math.min(SLOT - 2, (SLOT - 2) * left / total);
            graphics.fill(x + 1, y + 1 + (SLOT - 2 - shade), x + SLOT - 1, y + SLOT - 1, COLOR_SHADE);
            label = seconds(left);
        } else {
            border = COLOR_READY;
        }
        graphics.fill(x, y, x + SLOT, y + 1, border);
        graphics.fill(x, y + SLOT - 1, x + SLOT, y + SLOT, border);
        graphics.fill(x, y, x + 1, y + SLOT, border);
        graphics.fill(x + SLOT - 1, y, x + SLOT, y + SLOT, border);

        if (label != null) {
            graphics.text(minecraft.font, label, x + SLOT - minecraft.font.width(label), y + SLOT - 8, 0xFFFFFFFF, true);
        }
        // stored charges (Explorador): how many are ready, top left
        if (charges > 1 && !state.isActive(id)) {
            graphics.text(minecraft.font, String.valueOf(ready), x + 2, y + 1, ready > 0 ? 0xFFFFFF55 : 0xFFAAAAAA, true);
        }
        // which key uses it, over the icon
        String key = ModKeyMappings.TRIM_ABILITY.getTranslatedKeyMessage().getString();
        graphics.text(minecraft.font, key, x + (SLOT - minecraft.font.width(key)) / 2, y - 10, border | 0xFF000000, true);
    }

    private static String seconds(long ticks) {
        return String.valueOf((ticks + 19) / 20);
    }

    // ------------------------------------------------------------------ tooltip

    /**
     * Under the vanilla trim lines: "Conjunto Costa (3/4)"; with 4/4 also the ability and what it
     * does. A piece of the combination the player wears (v1.3.1) shows the combination's instead.
     */
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        ArmorTrim trim = TrimSets.trim(stack);
        ResourceKey<TrimPattern> pattern = TrimSets.pattern(stack);
        TrimAbility ability = TrimAbilities.get(pattern);
        if (trim == null || ability == null) {
            return;
        }
        String name = TrimSets.name(pattern);
        Player player = event.getEntity();
        int worn = player == null ? 0 : TrimSets.count(player, pattern);
        TrimLoadout loadout = player == null ? null : TrimLoadout.of(player);
        TrimCombo combo = loadout == null ? null : loadout.combo();
        if (combo != null && !isWornPiece(player, combo, stack)) {
            combo = null;
        }
        List<Component> tooltip = event.getToolTip();
        int at = afterTrimLines(tooltip, trim);
        MutableComponent setLine = Component.translatable("betterpvp.trim.set", Component.translatable("betterpvp.trim.name." + name), worn)
                .withStyle(worn >= 4 && combo == null ? ChatFormatting.AQUA : ChatFormatting.DARK_AQUA);
        tooltip.add(at++, setLine.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.translatable("betterpvp.trim.tier." + ability.tier()).withStyle(ChatFormatting.DARK_GRAY)));
        if (combo != null) {
            tooltip.add(at++, Component.translatable("betterpvp.trim.combo", Component.translatable("betterpvp.trim.name." + combo.name()))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            name = combo.name();
        } else if (worn < 4) {
            return;
        }
        tooltip.add(at++, Component.literal(" ").append(Component.translatable("betterpvp.trim.ability." + name,
                ModKeyMappings.TRIM_ABILITY.getTranslatedKeyMessage())).withStyle(ChatFormatting.GOLD));
        tooltip.add(at, Component.literal(" ").append(Component.translatable("betterpvp.trim.ability." + name + ".desc"))
                .withStyle(ChatFormatting.GRAY));
    }

    /** Whether {@code stack} is one of the pieces of {@code combo} that {@code player} has on (or a copy of one). */
    private static boolean isWornPiece(Player player, TrimCombo combo, ItemStack stack) {
        for (EquipmentSlot slot : TrimSets.ARMOR) {
            if (combo.matches(slot, stack) && (player.getItemBySlot(slot) == stack || ItemStack.matches(player.getItemBySlot(slot), stack))) {
                return true;
            }
        }
        return false;
    }

    /** The index right after the vanilla trim's material line, or the end. */
    private static int afterTrimLines(List<Component> tooltip, ArmorTrim trim) {
        String material = trim.material().value().description().getString().trim();
        for (int i = tooltip.size() - 1; i >= 0; i--) {
            if (tooltip.get(i).getString().trim().equals(material)) {
                return i + 1;
            }
        }
        return tooltip.size();
    }

    private TrimClient() {}
}

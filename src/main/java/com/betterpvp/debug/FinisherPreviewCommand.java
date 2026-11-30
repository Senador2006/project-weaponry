package com.betterpvp.debug;

import java.util.Locale;

import com.betterpvp.BetterPvP;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.finisher.FinisherTimeline;
import com.betterpvp.finisher.FinisherType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /betterpvp finisher <type> [distance]}: spawns a weakened husk in front of the player
 * and plays that finisher on it right away (no combo needed). For iterating on the cutscenes.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class FinisherPreviewCommand {
    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> finisher = Commands.literal("finisher");
        for (FinisherType type : FinisherType.values()) {
            finisher.then(Commands.literal(type.name().toLowerCase(Locale.ROOT))
                    .executes(ctx -> run(ctx, type, defaultDistance(type)))
                    .then(Commands.argument("distance", DoubleArgumentType.doubleArg(2.0, 48.0))
                            .executes(ctx -> run(ctx, type, DoubleArgumentType.getDouble(ctx, "distance")))));
        }
        event.getDispatcher().register(Commands.literal("betterpvp")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(finisher));
    }

    private static double defaultDistance(FinisherType type) {
        return type.ranged ? 12.0 : 3.0;
    }

    private static int run(CommandContext<CommandSourceStack> ctx, FinisherType type, double distance) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        float yaw = player.getYRot();
        Vec3 forward = FinisherTimeline.forward(yaw);
        Vec3 spot = player.position().add(forward.scale(distance));
        Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        if (husk == null) {
            return 0;
        }
        husk.snapTo(spot.x, spot.y, spot.z, yaw + 180.0F, 0.0F);
        husk.setYHeadRot(yaw + 180.0F);
        husk.setYBodyRot(yaw + 180.0F);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        husk.setHealth(1.0F);
        // The CartPvP preview uses the "shot a TNT minecart" opening, with the cart beside the husk.
        Vec3 propOrigin = type == FinisherType.CART
                ? spot.add(new Vec3(-forward.z, 0.0, forward.x).scale(3.0)) : null;
        if (!FinisherManager.preview(player, husk, type, propOrigin)) {
            husk.discard();
            ctx.getSource().sendFailure(Component.literal("A finisher is already playing."));
            return 0;
        }
        return 1;
    }

    private FinisherPreviewCommand() {}
}

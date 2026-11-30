package com.betterpvp.dummy;

import com.betterpvp.registry.ModEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PostSpawnProcessor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Places a training dummy on the clicked block, facing the player (like the armor stand). */
public class TrainingDummyItem extends Item {
    public TrainingDummyItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getClickedFace() == Direction.DOWN) {
            return InteractionResult.FAIL;
        }
        Level level = context.getLevel();
        BlockPos pos = new BlockPlaceContext(context).getClickedPos();
        ItemStack stack = context.getItemInHand();
        EntityType<TrainingDummy> type = ModEntities.TRAINING_DUMMY.get();
        Vec3 bottom = Vec3.atBottomCenterOf(pos);
        AABB box = type.getDimensions().makeBoundingBox(bottom.x(), bottom.y(), bottom.z());
        if (!level.noCollision(null, box) || !level.getEntities(null, box).isEmpty()) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel serverLevel) {
            PostSpawnProcessor<TrainingDummy> config = EntityType.createDefaultStackConfig(serverLevel, stack, context.getPlayer());
            TrainingDummy dummy = type.create(serverLevel, config, pos, EntitySpawnReason.SPAWN_ITEM_USE, true, true);
            if (dummy == null) {
                return InteractionResult.FAIL;
            }
            // Faces the player, snapped to 45°.
            float yaw = Mth.floor((Mth.wrapDegrees(context.getRotation() - 180.0F) + 22.5F) / 45.0F) * 45.0F;
            dummy.snapTo(dummy.getX(), dummy.getY(), dummy.getZ(), yaw, 0.0F);
            dummy.setYBodyRot(yaw);
            dummy.setYHeadRot(yaw);
            dummy.setAnchor(dummy.position(), yaw);
            serverLevel.addFreshEntityWithPassengers(dummy);
            level.playSound(null, dummy.getX(), dummy.getY(), dummy.getZ(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.BLOCKS, 0.75F, 0.8F);
            dummy.gameEvent(GameEvent.ENTITY_PLACE, context.getPlayer());
        }
        stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}

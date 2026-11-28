package com.wasteline.vehicle;

import com.wasteline.registry.WastelineEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Places an empty car (no parts, no fuel) on the ground. For admins and creative mode. */
public class CarItem extends Item {
    public CarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos above = ctx.getClickedPos().relative(ctx.getClickedFace());
        Car car = WastelineEntities.CAR.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (car == null) {
            return InteractionResult.FAIL;
        }
        float yaw = ctx.getPlayer() != null ? ctx.getPlayer().getYRot() : 0f;
        car.snapTo(above.getX() + 0.5, above.getY(), above.getZ() + 0.5, yaw, 0f);
        if (!level.noCollision(car, car.getBoundingBox())) {
            return InteractionResult.FAIL;
        }
        level.addFreshEntity(car);
        if (ctx.getPlayer() == null || !ctx.getPlayer().isCreative()) {
            ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}

package com.wasteline.vehicle;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A car. Sneak + use opens the parts compartment (battery, spark plug, radiator, four wheels);
 * use with a jerrycan to refuel; use to get in (driver, then one passenger). Like a boat, the
 * driver's client moves the car and the server checks fuel and parts.
 */
public class Car extends Entity {
    private static final EntityDataAccessor<Float> DATA_FUEL = SynchedEntityData.defineId(Car.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_READY = SynchedEntityData.defineId(Car.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RADIATOR = SynchedEntityData.defineId(Car.class, EntityDataSerializers.BOOLEAN);
    public static final int PART_SLOTS = 9;

    private boolean loading;
    private final SimpleContainer parts = new SimpleContainer(PART_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (!loading) {
                refreshParts();
            }
        }
    };
    private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);

    // Driving (on the driver's client).
    private boolean inputLeft, inputRight, inputForward, inputBack;
    private float speed;
    // Wheel animation (client only).
    private float wheelSpin, wheelSpinO;
    // Fuel accounting (server).
    private double lastX, lastZ;

    public Car(EntityType<? extends Car> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FUEL, 0f);
        builder.define(DATA_READY, false);
        builder.define(DATA_RADIATOR, false);
    }

    // ------------------------------------------------------------ state

    public float fuel() { return entityData.get(DATA_FUEL); }
    public boolean ready() { return entityData.get(DATA_READY); }
    public float speed() { return speed; }

    /** Wheel rotation in radians, interpolated for rendering. */
    public float wheelSpin(float partialTicks) {
        return Mth.lerp(partialTicks, wheelSpinO, wheelSpin);
    }
    public SimpleContainer parts() { return parts; }

    public void setFuel(float litres) {
        entityData.set(DATA_FUEL, Mth.clamp(litres, 0f, WastelineConfig.CAR_TANK.get().floatValue()));
        refreshParts();
    }

    /** Fills the parts compartment and tank as the car is found in the world. */
    public void stock(CarRules.Found found) {
        for (int i = 0; i < PART_SLOTS; i++) {
            parts.setItem(i, i < found.parts().size() ? found.parts().get(i).copy() : ItemStack.EMPTY);
        }
        setFuel(found.fuel());
    }

    /** Recomputes whether the car can run (server side; synced to clients). */
    public void refreshParts() {
        if (level().isClientSide()) {
            return;
        }
        CarRules.Parts p = CarRules.Parts.of(contents());
        entityData.set(DATA_READY, CarRules.ready(p, fuel()));
        entityData.set(DATA_RADIATOR, p.radiator());
    }

    public List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < parts.getContainerSize(); i++) {
            out.add(parts.getItem(i));
        }
        return out;
    }

    public void setInput(boolean left, boolean right, boolean forward, boolean back) {
        inputLeft = left;
        inputRight = right;
        inputForward = forward;
        inputBack = back;
    }

    // ------------------------------------------------------------ ticking and movement

    @Override
    public void tick() {
        super.tick();
        interpolation.interpolate();
        if (level().isClientSide()) {
            wheelSpinO = wheelSpin;
            double dx = getX() - xo, dz = getZ() - zo;
            double moved = Math.sqrt(dx * dx + dz * dz);
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            double forward = -Mth.sin(yaw) * dx + Mth.cos(yaw) * dz;
            wheelSpin += (float) (Math.signum(forward) * moved / 0.25); // wheel radius 0.25 blocks
        }
        if (isLocalInstanceAuthoritative()) {
            drive();
            move(MoverType.SELF, getDeltaMovement());
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        if (level() instanceof ServerLevel) {
            burnFuel();
        }
    }

    private void drive() {
        CarRules.Tuning t = CarRules.Tuning.fromConfig();
        boolean driven = getControllingPassenger() instanceof Player;
        boolean flooded = isFlooded(); // water over the engine stalls it
        speed = CarRules.speed(speed, driven && inputForward, driven && inputBack, ready() && !flooded,
                entityData.get(DATA_RADIATOR), t);
        if (isInWater()) {
            speed *= 0.85f;
        }
        if (driven) {
            float delta = CarRules.turn(speed, inputLeft, inputRight, t);
            setYRot(getYRot() + delta);
            for (Entity p : getPassengers()) { // passengers turn with the car
                p.setYRot(p.getYRot() + delta);
                p.setYHeadRot(p.getYHeadRot() + delta);
            }
        }
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double vy = onGround() ? -0.04 : getDeltaMovement().y - 0.08;
        setDeltaMovement(-Mth.sin(yaw) * speed, vy, Mth.cos(yaw) * speed);
        if (horizontalCollision) {
            speed *= 0.5f;
        }
    }

    /** True when water is deep enough to drown the engine. */
    public boolean isFlooded() {
        return getFluidHeight(net.minecraft.tags.FluidTags.WATER) > WastelineConfig.CAR_FLOOD_DEPTH.get();
    }

    /** Burns fuel for the distance moved since the last call (server, once per tick, only while driven). */
    public void burnFuel() {
        double dx = getX() - lastX, dz = getZ() - lastZ;
        lastX = getX();
        lastZ = getZ();
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.01 && moved < 4.0 && getControllingPassenger() != null) {
            float before = fuel();
            float after = before - CarRules.fuelUsed(moved, WastelineConfig.CAR_FUEL_PER_BLOCK.get());
            if (after <= 0f || (int) before != (int) after) {
                setFuel(after); // sync at most once per litre, and when the tank runs dry
            } else {
                entityData.set(DATA_FUEL, after);
            }
        }
    }

    @Override
    public @Nullable InterpolationHandler getInterpolation() {
        return interpolation;
    }

    @Override
    public float maxUpStep() {
        return 1.0f;
    }

    // ------------------------------------------------------------ passengers

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof LivingEntity e ? e : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int index = getPassengers().indexOf(passenger);
        return new Vec3(index == 0 ? 0.35 : -0.35, dimensions.height() * 0.52, 0.1).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    /** Step out to the left or right of the car, never onto the roof if there is room. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        Vec3 side = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw)).scale(getBbWidth() * 0.5 + passenger.getBbWidth());
        for (Vec3 offset : new Vec3[] {side, side.reverse()}) {
            for (int dy = 0; dy <= 1; dy++) {
                Vec3 target = new Vec3(getX() + offset.x, Math.floor(getY()) + dy, getZ() + offset.z);
                if (net.minecraft.world.entity.vehicle.DismountHelper.canDismountTo(level(), target, passenger,
                        net.minecraft.world.entity.Pose.STANDING)) {
                    return target;
                }
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player.isSecondaryUseActive()) {
            if (player instanceof ServerPlayer sp) {
                sp.openMenu(new SimpleMenuProvider(this::partsMenu, Component.translatable("entity.wasteline.car")));
            }
            return InteractionResult.SUCCESS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(WastelineItems.JERRYCAN.get())) {
            if (!level().isClientSide()) {
                refuel(player, held);
            }
            return InteractionResult.SUCCESS;
        }
        if (CarRules.isPart(held)) {
            if (player instanceof ServerPlayer sp) {
                install(sp, held);
            }
            return InteractionResult.SUCCESS;
        }
        if (!level().isClientSide()) {
            if (!ready() && player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(status(), true); // tell the driver why it won't start
            }
            return player.startRiding(this) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    /** Right-click with a part: fits as many as the car needs (four wheels at most) and says what's left. */
    public void install(ServerPlayer player, ItemStack held) {
        Component partName = held.getHoverName();
        int room = CarRules.room(CarRules.Parts.of(contents()), held);
        if (room <= 0) {
            player.sendSystemMessage(Component.translatable("message.wasteline.car_has_part", held.getHoverName()), true);
            return;
        }
        int moving = Math.min(room, held.getCount());
        ItemStack add = held.copyWithCount(moving);
        for (int i = 0; i < PART_SLOTS && !add.isEmpty(); i++) {
            ItemStack slot = parts.getItem(i);
            if (slot.isEmpty()) {
                parts.setItem(i, add);
                add = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(slot, add) && slot.getCount() < slot.getMaxStackSize()) {
                int n = Math.min(add.getCount(), slot.getMaxStackSize() - slot.getCount());
                slot.grow(n);
                add.shrink(n);
                parts.setChanged();
            }
        }
        int fitted = moving - add.getCount();
        if (fitted <= 0) {
            player.sendSystemMessage(Component.translatable("message.wasteline.car_compartment_full"), true);
            return;
        }
        if (!player.isCreative()) {
            held.shrink(fitted);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 0.8f, 1.2f);
        player.sendSystemMessage(Component.translatable("message.wasteline.car_part_fitted", partName)
                .append(" ").append(status()), true);
    }

    /** "Ready to drive", or what the car still needs. */
    public Component status() {
        java.util.List<String> missing = CarRules.missing(CarRules.Parts.of(contents()), fuel());
        if (missing.isEmpty()) {
            return Component.translatable("message.wasteline.car_ready");
        }
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        for (int i = 0; i < missing.size(); i++) {
            if (i > 0) list.append(", ");
            list.append(Component.translatable(missing.get(i)));
        }
        return Component.translatable("message.wasteline.car_needs", list);
    }

    /** The parts compartment: a one-row chest whose fitted parts are bolted in. */
    public ChestMenu partsMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player viewer) {
        return new ChestMenu(
                net.minecraft.world.inventory.MenuType.GENERIC_9x1, id, inv, parts, 1) {
            @Override
            public boolean stillValid(Player who) {
                return Car.this.isAlive() && who.distanceToSqr(Car.this) < 64;
            }

            // Fitted parts are bolted in: taking one out needs a lug wrench.
            @Override
            public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput input, Player who) {
                if (slot >= 0 && slot < PART_SLOTS && getSlot(slot).hasItem() && !canRemoveParts(who)) {
                    if (who instanceof ServerPlayer sp) {
                        sp.sendSystemMessage(Component.translatable("message.wasteline.parts_bolted"), true);
                    }
                    sendAllDataToRemote();
                    return;
                }
                super.clicked(slot, button, input, who);
            }

            @Override
            public boolean canTakeItemForPickAll(ItemStack carried, net.minecraft.world.inventory.Slot target) {
                return (target.container != parts || canRemoveParts(viewer)) && super.canTakeItemForPickAll(carried, target);
            }
        };
    }

    /** Removing fitted parts needs a lug wrench in the inventory (or creative mode). */
    public static boolean canRemoveParts(Player player) {
        return player.isCreative() || player.getInventory().contains(s -> s.is(WastelineItems.LUG_WRENCH.get()));
    }

    private void refuel(Player player, ItemStack can) {
        float inCan = can.getOrDefault(WastelineItems.FUEL.get(), 0f);
        float room = WastelineConfig.CAR_TANK.get().floatValue() - fuel();
        float pour = Math.min(inCan, room);
        if (pour <= 0f) {
            return;
        }
        can.set(WastelineItems.FUEL.get(), inCan - pour);
        setFuel(fuel() + pour);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.8f, 0.7f);
        if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable("message.wasteline.refueled", Math.round(fuel())), true);
    }

    // ------------------------------------------------------------ damage: only creative players can remove a car

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() instanceof Player p && p.isCreative()) {
            for (ItemStack s : contents()) {
                if (!s.isEmpty()) {
                    spawnAtLocation(level, s);
                }
            }
            discard();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------ saving

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        entityData.set(DATA_FUEL, input.getFloatOr("fuel", 0f));
        List<ItemStack> saved = input.read("parts", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        NonNullList<ItemStack> list = NonNullList.withSize(PART_SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < Math.min(PART_SLOTS, saved.size()); i++) {
            list.set(i, saved.get(i));
        }
        loading = true;
        for (int i = 0; i < PART_SLOTS; i++) {
            parts.setItem(i, list.get(i));
        }
        loading = false;
        refreshParts();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putFloat("fuel", fuel());
        output.store("parts", ItemStack.OPTIONAL_CODEC.listOf(), contents());
    }
}

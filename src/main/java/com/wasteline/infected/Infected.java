package com.wasteline.infected;

import java.util.EnumSet;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.InfectedStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An infected. Built on the vanilla zombie body, with its own senses: it sees
 * survivors in a cone (worse at night and against crouching), hears noises,
 * searches where it last saw or heard something, and can't open doors, climb
 * ladders or burn in daylight.
 */
public class Infected extends Zombie {
    private final InfectedKind kind;

    // Senses and memory (not saved: a reloaded infected starts fresh).
    private @Nullable BlockPos interest;
    private long interestUntil;
    private long lastSeen;
    private @Nullable Vec3 lastSeenPos;
    private long nextScream;

    public Infected(EntityType<? extends Zombie> type, Level level, InfectedKind kind) {
        super(type, level);
        this.kind = kind;
        this.setCanBreakDoors(false);
    }

    public InfectedKind kind() {
        return kind;
    }

    // ------------------------------------------------------------ vanilla zombie behaviour switched off

    @Override protected boolean isSunSensitive() { return false; }
    @Override protected boolean convertsInWater() { return false; }
    @Override public boolean onClimbable() { return false; }
    @Override public boolean isBaby() { return false; }
    @Override public void setBaby(boolean baby) { }
    @Override public boolean canBreakDoors() { return false; }

    // ------------------------------------------------------------ bodies and loot

    /** The body stays on the ground for {@code infectedBodySeconds} instead of vanishing after a second. */
    @Override
    protected void tickDeath() {
        deathTime++;
        int keep = Math.max(20, com.wasteline.config.WastelineConfig.INFECTED_BODY_SECONDS.get() * 20);
        if (deathTime >= keep && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    /** Sometimes carries something that fits who they were: police gear, military kit, medical supplies... */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (getRandom().nextDouble() >= com.wasteline.config.WastelineConfig.INFECTED_LOOT_CHANCE.get()) {
            return;
        }
        ItemStack loot = InfectedLoot.roll(kind, getRandom());
        if (!loot.isEmpty()) {
            spawnAtLocation(level, loot);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new ZombieAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(4, new InvestigateGoal(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new SightTargetGoal(this));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        // Undo the vanilla zombie extras (equipment, loot pickup, reinforcements); apply our stats.
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND) {
                setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        setCanPickUpLoot(false);
        applyStats();
        return data;
    }

    /** Sets base attributes from the wasteline:infected_stats data map for this type. */
    public void applyStats() {
        InfectedStats s = stats();
        set(Attributes.MAX_HEALTH, s.health());
        set(Attributes.ARMOR, s.armor());
        set(Attributes.ATTACK_DAMAGE, s.damage());
        set(Attributes.MOVEMENT_SPEED, s.speed());
        set(Attributes.FOLLOW_RANGE, 48.0);
        set(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
        setHealth(getMaxHealth());
    }

    private void set(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance a = getAttribute(attribute);
        if (a != null) {
            a.setBaseValue(value);
        }
    }

    public InfectedStats stats() {
        InfectedStats s = getType().builtInRegistryHolder().getData(WastelineDataMaps.INFECTED_STATS);
        return s != null ? s : InfectedStats.DEFAULT;
    }

    // ------------------------------------------------------------ senses

    /** Draws this infected toward a position (a noise, a scream), unless it is already chasing someone. */
    public void alert(BlockPos pos) {
        if (getTarget() == null) {
            interest = pos.immutable();
            interestUntil = level().getGameTime() + WastelineConfig.SEARCH_SECONDS.get() * 20L;
        }
    }

    public @Nullable BlockPos interest() {
        return interest != null && level().getGameTime() < interestUntil ? interest : null;
    }

    /** Alerts every infected within {@code radius} of {@code pos}. Returns how many heard it. */
    public static int alertNear(ServerLevel level, BlockPos pos, double radius) {
        if (radius <= 0) {
            return 0;
        }
        List<Infected> heard = level.getEntitiesOfClass(Infected.class, new AABB(pos).inflate(radius),
                i -> i.isAlive() && i.distanceToSqr(Vec3.atCenterOf(pos)) <= radius * radius);
        heard.forEach(i -> i.alert(pos));
        return heard.size();
    }

    boolean canSee(Player p, boolean needCone) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive()) {
            return false;
        }
        return Senses.sees(Senses.Sight.fromConfig(), stats().sight(), getEyePosition(), getViewVector(1f),
                p.getEyePosition(), p.isCrouching() || p.isShiftKeyDown(), level().isDarkOutside(), hasLineOfSight(p), needCone);
    }

    /** A screamer that spots a survivor calls in every infected around. */
    public void onSpotted(Player target) {
        if (kind == InfectedKind.SCREAMER && level() instanceof ServerLevel server && server.getGameTime() >= nextScream) {
            nextScream = server.getGameTime() + WastelineConfig.SCREAMER_COOLDOWN_SECONDS.get() * 20L;
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 3.0f, 0.6f);
            alertNear(server, target.blockPosition(), WastelineConfig.SCREAMER_RADIUS.get());
        }
    }

    /** Picks the nearest survivor it can see; forgets a target unseen for too long, then searches. */
    static final class SightTargetGoal extends Goal {
        private final Infected mob;

        SightTargetGoal(Infected mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (mob.tickCount % 5 != 0) {
                return false;
            }
            double range = Senses.effectiveRange(Senses.Sight.fromConfig(), mob.stats().sight(), false, false);
            Player best = null;
            double bestDist = Double.MAX_VALUE;
            for (Player p : mob.level().players()) {
                double d = p.distanceToSqr(mob);
                if (d <= range * range && d < bestDist && mob.canSee(p, true)) {
                    best = p;
                    bestDist = d;
                }
            }
            if (best != null) {
                mob.setTarget(best);
                mob.lastSeen = mob.level().getGameTime();
                mob.lastSeenPos = best.position();
                return true;
            }
            return false;
        }

        @Override
        public void start() {
            if (mob.getTarget() instanceof Player p) {
                mob.onSpotted(p);
            }
        }

        @Override
        public boolean canContinueToUse() {
            if (!(mob.getTarget() instanceof Player p) || !p.isAlive() || p.isCreative() || p.isSpectator()) {
                return false;
            }
            long now = mob.level().getGameTime();
            if (mob.canSee(p, false)) {
                mob.lastSeen = now;
                mob.lastSeenPos = p.position();
            }
            return !Senses.lost(now, mob.lastSeen, WastelineConfig.LOSE_TARGET_SECONDS.get() * 20);
        }

        @Override
        public void stop() {
            if (mob.lastSeenPos != null) {
                mob.setTarget(null);
                mob.alert(BlockPos.containing(mob.lastSeenPos));
            } else {
                mob.setTarget(null);
            }
        }
    }

    /** Walks to a point of interest and looks around there for a while. */
    static final class InvestigateGoal extends Goal {
        private final Infected mob;

        InvestigateGoal(Infected mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return mob.getTarget() == null && mob.interest() != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            BlockPos p = mob.interest();
            if (p != null) {
                mob.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0);
            }
        }

        @Override
        public void tick() {
            BlockPos p = mob.interest();
            if (p == null || !mob.getNavigation().isDone() || mob.tickCount % 40 != 0) {
                return;
            }
            // Arrived: search around the spot.
            int dx = mob.getRandom().nextInt(13) - 6, dz = mob.getRandom().nextInt(13) - 6;
            mob.getNavigation().moveTo(p.getX() + dx + 0.5, p.getY(), p.getZ() + dz + 0.5, 0.8);
        }

        @Override
        public void stop() {
            mob.interest = null;
        }
    }
}

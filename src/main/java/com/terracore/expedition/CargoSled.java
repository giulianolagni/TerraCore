package com.terracore.expedition;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.core.Landmarks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Trenó com um baú. Desliza na neve e no gelo e quase não anda fora deles.
 *
 * <p>É um barco com baú do jogo, do qual aproveita o inventário, a direção, a corda e a flutuação; muda o atrito, sobe
 * degraus e troca o remo pelo impulso do condutor, da ladeira e dos animais atrelados. Como no barco, quem calcula o
 * movimento é o cliente do condutor ou, sem condutor, o servidor.
 */
public final class CargoSled extends AbstractChestBoat {
    /** Animais que podem puxar o trenó depois de domados. */
    public static final TagKey<EntityType<?>> PULLERS = TagKey.create(Registries.ENTITY_TYPE, TerraCore.id("sled_pullers"));

    private static final int TEAM_INTERVAL_TICKS = 10;
    private static final int HORSE_STRENGTH = 3;
    /** Até esta altura do chão o trenó ainda conta como apoiado: ao descer um degrau ele não perde o embalo. */
    private static final double GLIDE_HEIGHT = 1.25;
    private static final double DESCENT = -0.4;
    private static final double PROBE_DISTANCE = 1.5;
    private static final double SPRAY_SPEED = 0.15;
    private static final float TURN_TO_ROPE = 0.2F;
    /** Intervalo em que o lugar marcado acompanha um trenó puxado sem condutor. */
    private static final int LANDMARK_INTERVAL_TICKS = 40;
    private static final double LANDMARK_STEP = 2;

    private List<Mob> team = List.of();
    private int steering;
    /** Posição do último lugar marcado, para não mexer nos dados do mundo com o trenó parado. */
    private Vec3 landmark = Vec3.ZERO;

    CargoSled(EntityType<? extends CargoSled> type, Level level) {
        super(type, level, ExpeditionContent.CARGO_SLED_ITEM::asItem);
    }

    private static boolean isEnabled() {
        return ServerConfig.INSTANCE.expedition.isEnabled();
    }

    private static double speedMultiplier() {
        return ServerConfig.INSTANCE.expedition.sledSpeedMultiplier.getAsDouble();
    }

    /** Animais domados amarrados ao trenó. A lista é atualizada a cada meio segundo. */
    public List<Mob> team() {
        return this.team;
    }

    /** Força dos animais atrelados, em lobos. Um lobo sentado não puxa. */
    int teamStrength() {
        int strength = 0;
        for (Mob puller : this.team) {
            if (puller instanceof AbstractHorse) {
                strength += HORSE_STRENGTH;
            } else if (!(puller instanceof TamableAnimal pet && pet.isInSittingPose())) {
                strength++;
            }
        }
        return strength;
    }

    /** Se o animal pode puxar um trenó: da tag e domado. */
    public static boolean canPull(Entity entity) {
        return entity instanceof Mob && entity.is(PULLERS) && switch (entity) {
            case TamableAnimal pet -> pet.isTame();
            case AbstractHorse horse -> horse.isTamed();
            default -> true;
        };
    }

    private void updateTeam() {
        if (this.tickCount % TEAM_INTERVAL_TICKS == 1) {
            List<Mob> found = new ArrayList<>();
            for (Leashable leashed : Leashable.leashableLeashedTo(this)) {
                if (leashed instanceof Mob mob && canPull(mob)) {
                    found.add(mob);
                }
            }
            this.team = List.copyOf(found);
        } else if (this.team.stream().anyMatch(mob -> mob.isRemoved() || mob.getLeashHolder() != this)) {
            this.team = this.team.stream().filter(mob -> !mob.isRemoved() && mob.getLeashHolder() == this).toList();
        }
    }

    @Override
    public void tick() {
        this.updateTeam();
        if (this.isLocalInstanceAuthoritative() && isEnabled() && !this.isInWater()) {
            this.slide();
        }
        super.tick();
        if (this.level().isClientSide()) {
            this.spray();
        } else if (this.tickCount % LANDMARK_INTERVAL_TICKS == 0 && !this.landmark.closerThan(this.position(), LANDMARK_STEP)) {
            this.moveLandmark();
        }
    }

    /** Quem desce do trenó o deixa estacionado ali. */
    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (passenger instanceof Player driver && this.level() instanceof ServerLevel level) {
            this.landmark = this.position();
            Landmarks.get(level.getServer()).put(new Landmarks.Landmark(this.getUUID(), driver.getUUID(), Landmarks.Kind.SLED,
                    GlobalPos.of(level.dimension(), this.blockPosition())));
        }
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (passenger instanceof Player) {
            this.forgetLandmark();
        }
    }

    /** Destruído, o trenó sai do mapa. Descarregado com o chunk, continua onde ficou. */
    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        if (reason.shouldDestroy()) {
            this.forgetLandmark();
        }
    }

    private void moveLandmark() {
        if (this.level() instanceof ServerLevel level) {
            this.landmark = this.position();
            Landmarks.get(level.getServer()).move(this.getUUID(), GlobalPos.of(level.dimension(), this.blockPosition()));
        }
    }

    private void forgetLandmark() {
        if (this.level() instanceof ServerLevel level) {
            Landmarks.get(level.getServer()).remove(this.getUUID());
        }
    }

    /** Soma o impulso do condutor, da ladeira e dos animais. O atrito é aplicado pelo barco. */
    private void slide() {
        double ground = this.groundBelow(this.getX(), this.getZ());
        if (Double.isNaN(ground)) {
            return;
        }
        Vec3 motion = this.getDeltaMovement();
        if (this.getControllingPassenger() instanceof Player) {
            Vec3 heading = this.heading();
            motion = motion.add(heading.scale(SledMath.thrust(this.steering, this.teamStrength(), this.slope(heading), speedMultiplier())));
        } else if (!this.team.isEmpty()) {
            motion = motion.add(this.towedBy(this.team));
        }
        if (this.getY() - ground > 0.01 && motion.y <= 0 && motion.horizontalDistanceSqr() > 1.0E-4) {
            motion = new Vec3(motion.x, Math.min(motion.y, DESCENT), motion.z);
        }
        this.setDeltaMovement(SledMath.limit(motion, speedMultiplier()));
    }

    /** Arrasta o trenó sem condutor atrás dos animais, como o de um cavaleiro que segue à frente. */
    private Vec3 towedBy(List<Mob> pullers) {
        Vec3 pull = Vec3.ZERO;
        for (Mob puller : pullers) {
            Vec3 rope = puller.position().subtract(this.position()).multiply(1, 0, 1);
            double force = SledMath.tow(rope.length(), speedMultiplier());
            if (force > 0) {
                pull = pull.add(rope.normalize().scale(force / pullers.size()));
            }
        }
        if (pull.lengthSqr() > 0) {
            float angle = (float) Math.toDegrees(Math.atan2(-pull.x, pull.z));
            this.setYRot(this.getYRot() + Mth.wrapDegrees(angle - this.getYRot()) * TURN_TO_ROPE);
        }
        return pull;
    }

    /** Direção em que os esquis apontam. */
    Vec3 heading() {
        return Vec3.directionFromRotation(0, this.getYRot());
    }

    /** Quanto o terreno desce para a frente, em blocos por bloco. Um buraco ou uma parede contam como plano. */
    private double slope(Vec3 heading) {
        double ahead = this.groundBelow(this.getX() + heading.x * PROBE_DISTANCE, this.getZ() + heading.z * PROBE_DISTANCE);
        double behind = this.groundBelow(this.getX() - heading.x * PROBE_DISTANCE, this.getZ() - heading.z * PROBE_DISTANCE);
        return Double.isNaN(ahead) || Double.isNaN(behind) ? 0 : (behind - ahead) / (2 * PROBE_DISTANCE);
    }

    /** Altura do chão na coluna, procurada de um degrau acima a dois abaixo do trenó, ou NaN. */
    private double groundBelow(double x, double z) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, this.getY() + 1, z).mutable();
        CollisionContext context = CollisionContext.of(this);
        for (int step = 0; step < 4; step++) {
            VoxelShape shape = this.level().getBlockState(pos).getCollisionShape(this.level(), pos, context);
            if (!shape.isEmpty()) {
                return pos.getY() + shape.max(Direction.Axis.Y);
            }
            pos.move(Direction.DOWN);
        }
        return Double.NaN;
    }

    /** O barco usa este valor como a fração da velocidade que resta a cada tick; zero significa no ar. */
    @Override
    public float getGroundFriction() {
        if (!isEnabled()) {
            return super.getGroundFriction();
        }
        AABB box = this.getBoundingBox();
        int icy = 0;
        int snowy = 0;
        int bare = 0;
        for (BlockPos column : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.minY, box.maxZ))) {
            @Nullable BlockState floor = this.floorAt(column);
            if (floor == null) {
                continue;
            }
            if (floor.is(BlockTags.ICE)) {
                icy++;
            } else if (floor.is(BlockTags.SNOW)) {
                snowy++;
            } else {
                bare++;
            }
        }
        return SledMath.drag(icy, snowy, bare);
    }

    /** O que os esquis tocam na coluna. Uma camada fina de neve não tem colisão, mas cobre o chão. */
    private @Nullable BlockState floorAt(BlockPos column) {
        CollisionContext context = CollisionContext.of(this);
        BlockPos.MutableBlockPos pos = column.mutable();
        while (pos.getY() + 1 >= this.getY() - GLIDE_HEIGHT) {
            BlockState state = this.level().getBlockState(pos);
            if (state.is(BlockTags.SNOW)) {
                return state;
            }
            VoxelShape shape = state.getCollisionShape(this.level(), pos, context);
            if (!shape.isEmpty()) {
                return this.getY() - (pos.getY() + shape.max(Direction.Axis.Y)) <= GLIDE_HEIGHT ? state : null;
            }
            pos.move(Direction.DOWN);
        }
        return null;
    }

    /** A neve levantada pelos esquis. */
    private void spray() {
        double speed = this.position().subtract(this.xo, this.yo, this.zo).horizontalDistance();
        if (speed < SPRAY_SPEED || !isEnabled()) {
            return;
        }
        @Nullable BlockState floor = this.floorAt(this.blockPosition());
        if (floor != null && (floor.is(BlockTags.SNOW) || floor.is(BlockTags.ICE))) {
            Vec3 heading = this.heading();
            for (int side = -1; side <= 1; side += 2) {
                double x = this.getX() - heading.x * 0.7 + heading.z * 0.45 * side;
                double z = this.getZ() - heading.z * 0.7 - heading.x * 0.45 * side;
                this.level().addParticle(ParticleTypes.SNOWFLAKE, x, this.getY() + 0.1, z, heading.z * 0.05 * side, 0.05, -heading.x * 0.05 * side);
            }
        }
    }

    /** O barco só recebe as curvas: o remo dele é trocado por {@link SledMath#thrust}. */
    @Override
    public void setInput(boolean left, boolean right, boolean up, boolean down) {
        this.steering = up == down ? 0 : up ? 1 : -1;
        super.setInput(left, right, false, false);
    }

    @Override
    protected @Nullable SoundEvent getPaddleSound() {
        return null;
    }

    @Override
    public float maxUpStep() {
        return 1;
    }

    @Override
    protected double rideHeight(EntityDimensions dimensions) {
        return dimensions.height() * 0.45;
    }

    @Override
    protected float getSinglePassengerXOffset() {
        return 0.25F;
    }

    /** Barcos recolhem os animais em que esbarram. O trenó não, ou os próprios lobos subiriam nele. */
    @Override
    public boolean hasEnoughSpaceFor(Entity entity) {
        return false;
    }

    private boolean isHitched(@Nullable Entity entity) {
        return entity instanceof Leashable leashable && leashable.getLeashHolder() == this;
    }

    @Override
    public boolean canCollideWith(Entity entity) {
        return !this.isHitched(entity) && super.canCollideWith(entity);
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return !this.isHitched(other);
    }

    @Override
    public void push(Entity entity) {
        if (!this.isHitched(entity)) {
            super.push(entity);
        }
    }
}

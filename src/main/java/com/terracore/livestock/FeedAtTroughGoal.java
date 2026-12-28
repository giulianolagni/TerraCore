package com.terracore.livestock;

import com.terracore.config.ServerConfig;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import org.jspecify.annotations.Nullable;

/** Leva o animal com fome a um cocho próximo com feno, onde ele come uma porção. */
final class FeedAtTroughGoal extends Goal {
    private static final int RANGE = 8;
    private static final int SEARCH_TICKS = 100;
    /** Desiste se outros animais ocupam o caminho. */
    private static final int MAX_WALK_TICKS = 300;
    private static final int REPATH_TICKS = 20;
    /** Do centro do cocho aos pés do animal. */
    private static final double REACH = 2;
    private static final float SPEED = 1.1F;

    private final Animal animal;
    private long nextSearch;
    private long giveUpAt;
    private @Nullable BlockPos trough;

    FeedAtTroughGoal(Animal animal) {
        this.animal = animal;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        ServerLevel level = getServerLevel(this.animal);
        long now = level.getGameTime();
        if (now < this.nextSearch || !this.isHungry(level)) {
            return false;
        }
        this.nextSearch = now + SEARCH_TICKS + this.animal.getRandom().nextInt(SEARCH_TICKS);
        this.trough = this.findTrough(level);
        return this.trough != null;
    }

    /** No frio o animal come uma vez por dia. A ovelha tosquiada come também para a lã voltar a crescer. */
    private boolean isHungry(ServerLevel level) {
        if (!ServerConfig.INSTANCE.livestock.isEnabled()) {
            return false;
        }
        return !Livestock.isFed(this.animal) && Livestock.suffersFromCold(level, this.animal.blockPosition())
                || this.animal instanceof Sheep sheep && sheep.isSheared() && !Livestock.isStressed(sheep);
    }

    private @Nullable BlockPos findTrough(ServerLevel level) {
        @Nullable BlockPos found = level.getPoiManager().findClosest(type -> type.is(LivestockContent.HAY_TROUGH_POI), pos -> hasHay(level, pos),
                this.animal.blockPosition(), RANGE, PoiManager.Occupancy.ANY).orElse(null);
        if (found == null || this.isAt(found)) {
            return found;
        }
        @Nullable Path path = this.animal.getNavigation().createPath(found, 1);
        return path != null && path.canReach() ? found : null;
    }

    private static boolean hasHay(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof HayTroughBlock && state.getValue(HayTroughBlock.HAY) > 0;
    }

    @Override
    public void start() {
        this.giveUpAt = this.animal.level().getGameTime() + MAX_WALK_TICKS;
    }

    @Override
    public boolean canContinueToUse() {
        ServerLevel level = getServerLevel(this.animal);
        return this.trough != null && level.getGameTime() < this.giveUpAt && hasHay(level, this.trough);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.trough == null) {
            return;
        }
        if (this.isAt(this.trough)) {
            this.eat(getServerLevel(this.animal), this.trough);
            this.trough = null;
        } else if ((this.giveUpAt - this.animal.level().getGameTime()) % REPATH_TICKS == 0) {
            this.walkTo(this.trough);
        }
    }

    @Override
    public void stop() {
        this.trough = null;
        this.animal.getNavigation().stop();
    }

    /** Os animais movidos por {@code Brain}, como a cabra, só obedecem ao destino guardado na memória. */
    private void walkTo(BlockPos pos) {
        var brain = this.animal.getBrain();
        if (brain.checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED)) {
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new BlockPosTracker(pos), SPEED, 1));
        } else {
            this.animal.getNavigation().moveTo(this.animal.getNavigation().createPath(pos, 1), SPEED);
        }
    }

    private boolean isAt(BlockPos pos) {
        return pos.closerToCenterThan(this.animal.position(), REACH);
    }

    private void eat(ServerLevel level, BlockPos pos) {
        if (ServerConfig.INSTANCE.livestock.hayConsumptionMultiplier.getAsDouble() > 0) {
            HayTroughBlock.takePortion(level, pos);
        }
        this.animal.getLookControl().setLookAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.WHEAT), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                8, 0.2, 0.1, 0.2, 0.05);
        this.animal.playSound(SoundEvents.GENERIC_EAT.value(), 0.6F, 1);
        // Primeiro a recuperação, para a lã de uma ovelha abrigada já poder crescer.
        Livestock.feed(level, this.animal);
        this.animal.ate();
    }
}

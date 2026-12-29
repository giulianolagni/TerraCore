package com.terracore.village;

import com.terracore.climate.Climate;
import com.terracore.climate.Cover;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.pathfinder.Path;
import org.jspecify.annotations.Nullable;

/**
 * Leva o aldeão exposto para casa ou, sem uma que sirva, para o local de trabalho ou a cobertura mais próxima. Se nada
 * está ao alcance, procura de novo depois. Já abrigado, ele só dá alguns passos debaixo do teto.
 *
 * <p>O {@code InsideBrownianWalk} do jogo não serve aqui: ele testa o céu no bloco do chão, que é sempre escuro, e por
 * isso também leva para fora.
 */
final class GoUnderCover extends Behavior<Villager> {
    private static final int RETRY_TICKS = 60;
    private static final int MAX_DISTANCE = 48;
    private static final float SPEED = 0.7F;
    private static final int MAX_STROLL = 3;
    private static final float STROLL_SPEED = 0.4F;

    private long nextSearch;
    private @Nullable WalkTarget target;

    GoUnderCover() {
        super(Map.of(MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT, MemoryModuleType.HOME, MemoryStatus.REGISTERED,
                MemoryModuleType.JOB_SITE, MemoryStatus.REGISTERED));
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        long now = level.getGameTime();
        if (now < this.nextSearch || villager.isTrading()) {
            return false;
        }
        this.nextSearch = now + RETRY_TICKS + villager.getRandom().nextInt(RETRY_TICKS);
        this.target = Climate.isUnderOpenSky(level, villager.blockPosition()) ? findShelter(level, villager) : stroll(level, villager);
        return this.target != null;
    }

    /** Em linha reta e passo a passo, para o caminho nunca sair da cobertura. */
    private static @Nullable WalkTarget stroll(ServerLevel level, Villager villager) {
        Direction direction = Direction.Plane.HORIZONTAL.getRandomDirection(villager.getRandom());
        BlockPos pos = villager.blockPosition();
        int steps = 0;
        while (steps < MAX_STROLL && Cover.isCoveredGround(level, pos.relative(direction))) {
            pos = pos.relative(direction);
            steps++;
        }
        return steps == 0 ? null : new WalkTarget(pos, STROLL_SPEED, 0);
    }

    private static @Nullable WalkTarget findShelter(ServerLevel level, Villager villager) {
        for (var memory : List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE)) {
            @Nullable BlockPos pos = coveredPlace(level, villager, memory);
            if (pos != null) {
                return new WalkTarget(pos, SPEED, 1);
            }
        }
        @Nullable Path path = Cover.findPath(level, villager);
        return path == null ? null : new WalkTarget(path.getTarget(), SPEED, 0);
    }

    /** Ao lado do lugar e ainda exposto, chegar mais perto não adianta. */
    private static @Nullable BlockPos coveredPlace(ServerLevel level, Villager villager, MemoryModuleType<GlobalPos> memory) {
        @Nullable GlobalPos place = villager.getBrain().getMemory(memory).orElse(null);
        if (place == null || place.dimension() != level.dimension()) {
            return null;
        }
        BlockPos pos = place.pos();
        if (!pos.closerThan(villager.blockPosition(), MAX_DISTANCE) || pos.closerThan(villager.blockPosition(), 2)
                || !level.isLoaded(pos) || Climate.isUnderOpenSky(level, pos.above())) {
            return null;
        }
        @Nullable Path path = villager.getNavigation().createPath(pos, 1);
        return path != null && path.canReach() ? pos : null;
    }

    @Override
    protected void start(ServerLevel level, Villager villager, long time) {
        villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, this.target);
    }
}

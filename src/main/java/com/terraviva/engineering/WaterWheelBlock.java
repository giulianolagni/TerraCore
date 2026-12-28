package com.terraviva.engineering;

import com.terraviva.climate.Climate;
import com.terraviva.config.ServerConfig;
import com.terraviva.shelter.Shelters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * Roda d'água. A correnteza em volta a faz girar: ela emite redstone e ergue água para os tanques vizinhos, como o da
 * caldeira. No frio congela e para, a menos que um radiador ou uma fonte de calor aqueça a água.
 */
public final class WaterWheelBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty FLOW = IntegerProperty.create("flow", 0, WheelMath.MAX_FLOW);
    public static final BooleanProperty FROZEN = BooleanProperty.create("frozen");
    private static final int INTERVAL_TICKS = 20;

    WaterWheelBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FLOW, 0).setValue(FROZEN, false));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, INTERVAL_TICKS);
        BlockState updated = this.update(state, level, pos);
        if (updated != state) {
            level.setBlockAndUpdate(pos, updated);
            if (updated.getValue(FROZEN) != state.getValue(FROZEN)) {
                level.playSound(null, pos, updated.getValue(FROZEN) ? SoundEvents.PLAYER_HURT_FREEZE : SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 0.8F);
            }
        }
        this.pump(updated, level, pos);
    }

    /** O tick agendado é salvo com o chunk; este o recupera se algum comando criou o bloco sem avisá-lo. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    private BlockState update(BlockState state, ServerLevel level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.engineering;
        if (!config.isEnabled()) {
            return state.setValue(FLOW, 0).setValue(FROZEN, false);
        }
        boolean frozen = config.waterWheelFreezes.getAsBoolean() && WheelMath.isFrozen(state.getValue(FROZEN), celsius(level, pos));
        return state.setValue(FLOW, WheelMath.flow(countStreams(level, pos))).setValue(FROZEN, frozen);
    }

    private static double celsius(ServerLevel level, BlockPos pos) {
        return Climate.waterTemperature(level, pos) + Shelters.radiantHeat(level, pos);
    }

    /** Lados com água corrente. Água parada não move a roda. */
    private static int countStreams(ServerLevel level, BlockPos pos) {
        int streams = 0;
        for (Direction direction : Direction.values()) {
            BlockPos side = pos.relative(direction);
            if (level.isLoaded(side)) {
                FluidState fluid = level.getFluidState(side);
                if (fluid.is(FluidTags.WATER) && !fluid.isSource()) {
                    streams++;
                }
            }
        }
        return streams;
    }

    private void pump(BlockState state, ServerLevel level, BlockPos pos) {
        int amount = WheelMath.pumped(state.getValue(FLOW), state.getValue(FROZEN));
        for (Direction direction : Direction.values()) {
            BlockPos side = pos.relative(direction);
            if (amount <= 0 || !level.isLoaded(side)) {
                continue;
            }
            @Nullable ResourceHandler<FluidResource> tank = level.getCapability(Capabilities.Fluid.BLOCK, side, direction.getOpposite());
            if (tank != null) {
                try (Transaction transaction = Transaction.openRoot()) {
                    amount -= tank.insert(FluidResource.of(Fluids.WATER), amount, transaction);
                    transaction.commit();
                }
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!ServerConfig.INSTANCE.engineering.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            String key = state.getValue(FROZEN) ? "terraviva.water_wheel.frozen"
                    : state.getValue(FLOW) == 0 ? "terraviva.water_wheel.still" : "terraviva.water_wheel.turning";
            player.sendOverlayMessage(Component.translatable(key, WheelMath.signal(state.getValue(FLOW), state.getValue(FROZEN)), Math.round(celsius(serverLevel, pos))));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int ownSignal(BlockState state, BlockGetter level, BlockPos pos) {
        return WheelMath.signal(state.getValue(FLOW), state.getValue(FROZEN));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return this.ownSignal(state, level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FLOW, FROZEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(FROZEN) && state.getValue(FLOW) > 0) {
            MachineFx.sound(level, pos, random, SoundEvents.WATER_AMBIENT, 12, 1.1F);
            MachineFx.particles(level, pos, random, ParticleTypes.SPLASH, 2, 0.2, 1.2, 0.05);
        }
    }
}

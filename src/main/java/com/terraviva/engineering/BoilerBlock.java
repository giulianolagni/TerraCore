package com.terraviva.engineering;

import com.terraviva.config.ServerConfig;
import com.terraviva.thermal.ClimateSuit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import org.jspecify.annotations.Nullable;

/**
 * Caldeira a vapor. Sem tela: um clique com combustível ou balde a abastece, a mão vazia lê os medidores e o traje
 * climatizado se recarrega nela. Funis e tubos de outros mods também a abastecem.
 */
public final class BoilerBlock extends BaseEntityBlock implements HeatConductor {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    BoilerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    public HeatNode heatNode() {
        return HeatNode.BOILER;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!ServerConfig.INSTANCE.engineering.isEnabled() || !(level.getBlockEntity(pos) instanceof BoilerBlockEntity boiler)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (stack.is(EngineeringContent.HEATING_FUEL)) {
            if (level instanceof ServerLevel serverLevel) {
                return boiler.addFuel(serverLevel, stack, player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.CONSUME;
            }
            return InteractionResult.SUCCESS;
        }
        if (ClimateSuit.isRechargeable(stack)) {
            if (!level.isClientSide()) {
                boiler.recharge(stack, player);
            }
            return InteractionResult.SUCCESS;
        }
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection(), null)
                ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!ServerConfig.INSTANCE.engineering.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof BoilerBlockEntity boiler) {
            player.sendOverlayMessage(boiler.report(serverLevel));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) {
            HeatNetworks.invalidate(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        HeatNetworks.invalidate(level, pos);
        level.updateNeighbourForOutputSignal(pos, this);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** Pressão, de 0 a 15. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof BoilerBlockEntity boiler ? HeatMath.signal(boiler.pressure()) : 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoilerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel serverLevel
                ? createTickerHelper(type, EngineeringContent.BOILER_ENTITY.get(), (ignored, pos, current, boiler) -> boiler.serverTick(serverLevel, pos, current))
                : null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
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
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT)) {
            MachineFx.sound(level, pos, random, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, 8, 0.7F);
            MachineFx.particles(level, pos, random, ParticleTypes.CLOUD, 0.5, 1.05, 0.4, 0.05);
        }
    }
}

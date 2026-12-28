package com.terracore.livestock;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Cocho que guarda feno para os animais próximos. O conteúdo fica no estado do bloco, uma porção por trigo. */
public final class HayTroughBlock extends Block {
    /** Dois fardos de feno. */
    public static final int CAPACITY = 18;
    public static final IntegerProperty HAY = IntegerProperty.create("hay", 0, CAPACITY);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    private static final VoxelShape ALONG_X = Block.box(0, 0, 2, 16, 10, 14);
    private static final VoxelShape ALONG_Z = Block.box(2, 0, 0, 14, 10, 16);

    HayTroughBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(HAY, 0).setValue(AXIS, Direction.Axis.X));
    }

    /** Tira uma porção, se houver. */
    static void takePortion(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof HayTroughBlock && state.getValue(HAY) > 0) {
            level.setBlockAndUpdate(pos, state.setValue(HAY, state.getValue(HAY) - 1));
        }
    }

    /** Quanto o cocho parece cheio, de 0, vazio, a 3. */
    public static int fillStage(int hay) {
        return Math.ceilDiv(hay * 3, CAPACITY);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        @Nullable Integer portions = stack.typeHolder().getData(LivestockContent.FEED);
        if (portions == null) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        int hay = state.getValue(HAY) + portions;
        if (hay > CAPACITY) {
            // Um fardo não se divide: só entra se couber inteiro.
            showContents(level, state, player);
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide()) {
            BlockState filled = state.setValue(HAY, hay);
            level.setBlockAndUpdate(pos, filled);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, filled));
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.8F, 1);
            stack.consume(1, player);
            showContents(level, filled, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        showContents(level, state, player);
        return InteractionResult.SUCCESS;
    }

    private static void showContents(Level level, BlockState state, Player player) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(Component.translatable("terracore.hay_trough.contents", state.getValue(HAY), CAPACITY));
        }
    }

    /** O feno restante volta como trigo. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (state.getValue(HAY) > 0) {
            drops.add(new ItemStack(Items.WHEAT, state.getValue(HAY)));
        }
        return drops;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean quarterTurn = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarterTurn ? state.cycle(AXIS) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return Math.ceilDiv(state.getValue(HAY) * 15, CAPACITY);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HAY, AXIS);
    }
}

package com.terracore.shelter;

import com.terracore.core.Landmarks;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Pedaço da tenda portátil. O estado diz qual célula é, então de qualquer uma se acha a tenda inteira: quebrar um pedaço
 * derruba todos, e o item cai uma só vez, da célula da porta, que o guarda.
 *
 * <p>Não é um caso especial do abrigo: os panos têm faces cheias e barram o ar, a chuva e o vento como qualquer parede.
 */
public final class TentBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty SIDE = IntegerProperty.create("side", 0, TentLayout.SIZE - 1);
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 0, TentLayout.SIZE - 1);
    public static final IntegerProperty LAYER = IntegerProperty.create("layer", 0, TentLayout.HEIGHT - 1);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    private static final int THICKNESS = 1;
    /** Sem avisar os vizinhos: as células são postas e tiradas em conjunto. */
    private static final int SILENTLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final Function<BlockState, VoxelShape> shapes;

    TentBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SIDE, 1).setValue(DEPTH, 0)
                .setValue(LAYER, 0).setValue(OPEN, false));
        this.shapes = this.getShapeForEachState(TentBlock::shapeOf);
    }

    private static VoxelShape shapeOf(BlockState state) {
        VoxelShape shape = Shapes.empty();
        for (Direction side : cell(state).panels(state.getValue(FACING), state.getValue(OPEN))) {
            shape = Shapes.or(shape, panel(side));
        }
        return shape;
    }

    private static VoxelShape panel(Direction side) {
        return switch (side) {
            case NORTH -> Block.box(0, 0, 0, 16, 16, THICKNESS);
            case SOUTH -> Block.box(0, 0, 16 - THICKNESS, 16, 16, 16);
            case WEST -> Block.box(0, 0, 0, THICKNESS, 16, 16);
            case EAST -> Block.box(16 - THICKNESS, 0, 0, 16, 16, 16);
            case UP -> Block.box(0, 16 - THICKNESS, 0, 16, 16, 16);
            case DOWN -> Block.box(0, 0, 0, 16, THICKNESS, 16);
        };
    }

    private static TentLayout.Cell cell(BlockState state) {
        return new TentLayout.Cell(state.getValue(SIDE), state.getValue(DEPTH), state.getValue(LAYER));
    }

    private BlockState stateOf(TentLayout.Cell cell, Direction facing, boolean open) {
        return this.defaultBlockState().setValue(FACING, facing).setValue(SIDE, cell.side()).setValue(DEPTH, cell.depth())
                .setValue(LAYER, cell.layer()).setValue(OPEN, open);
    }

    /** Se há espaço livre e chão firme para a tenda inteira. */
    static boolean canPitch(Level level, BlockPos anchor, Direction facing) {
        BlockPos middle = TentLayout.middle(anchor, facing);
        return isFree(level, middle) && hasFloor(level, middle) && TentLayout.CELLS.stream().allMatch(cell -> {
            BlockPos pos = cell.at(anchor, facing);
            return isFree(level, pos) && (cell.layer() > 0 || hasFloor(level, pos));
        });
    }

    private static boolean isFree(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return level.isInsideBuildHeight(pos.getY()) && level.getWorldBorder().isWithinBounds(pos)
                && state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private static boolean hasFloor(Level level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** Arma a tenda com a porta em {@code anchor}, virada para {@code facing}, e guarda nela o item. */
    void pitch(ServerLevel level, BlockPos anchor, Direction facing, ItemStack item) {
        level.setBlock(TentLayout.middle(anchor, facing), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (TentLayout.Cell cell : TentLayout.CELLS) {
            level.setBlock(cell.at(anchor, facing), this.stateOf(cell, facing, false), SILENTLY);
        }
        if (level.getBlockEntity(anchor) instanceof TentBlockEntity tent) {
            tent.store(item);
        }
        TentLayout.CELLS.forEach(cell -> level.updateNeighborsAt(cell.at(anchor, facing), this));
        level.playSound(null, anchor, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1, 0.7F);
    }

    /** Tira os pedaços que restam. O item cai junto com a célula da porta, se ainda estiver guardado nela. */
    private void collapse(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        BlockPos anchor = cell(state).anchor(pos, facing);
        for (TentLayout.Cell cell : TentLayout.CELLS) {
            BlockPos part = cell.at(anchor, facing);
            if (level.isLoaded(part) && this.isPart(level.getBlockState(part), cell, facing)) {
                level.setBlock(part, Blocks.AIR.defaultBlockState(), SILENTLY);
            }
        }
        Landmarks.tentStruck(level, anchor);
        // Só agora, com tudo removido, cai o que se apoiava nos panos, como a neve do teto.
        for (TentLayout.Cell cell : TentLayout.CELLS) {
            BlockPos part = cell.at(anchor, facing);
            level.updateNeighborsAt(part, this);
            level.getBlockState(part).updateNeighbourShapes(level, part, Block.UPDATE_ALL);
        }
    }

    /** Duas tendas encostadas não se confundem: a célula e a direção também precisam bater. */
    private boolean isPart(BlockState state, TentLayout.Cell cell, Direction facing) {
        return state.is(this) && state.getValue(FACING) == facing && cell(state).equals(cell);
    }

    private static @Nullable TentBlockEntity storage(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(cell(state).anchor(pos, state.getValue(FACING))) instanceof TentBlockEntity tent ? tent : null;
    }

    /** Agachado e de mão vazia, desmonta. De pé, abre e fecha a porta. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            if (level instanceof ServerLevel serverLevel) {
                this.strike(serverLevel, pos, state, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (!cell(state).isDoor()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("terracore.tent.hint"));
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel serverLevel) {
            this.toggleDoor(serverLevel, pos, state);
        }
        return InteractionResult.SUCCESS;
    }

    private void toggleDoor(ServerLevel level, BlockPos pos, BlockState state) {
        boolean open = !state.getValue(OPEN);
        BlockPos other = state.getValue(LAYER) == 0 ? pos.above() : pos.below();
        for (BlockPos part : List.of(pos, other)) {
            BlockState current = level.getBlockState(part);
            if (current.is(this) && cell(current).isDoor()) {
                level.setBlock(part, current.setValue(OPEN, open), SILENTLY);
            }
        }
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.7F, open ? 1.1F : 0.9F);
    }

    private void strike(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        @Nullable TentBlockEntity tent = storage(level, pos, state);
        ItemStack item = tent == null ? ItemStack.EMPTY : tent.take();
        this.collapse(level, pos, state);
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1, 0.6F);
        // No criativo o item não foi gasto ao armar.
        if (!item.isEmpty() && !player.hasInfiniteMaterials()) {
            player.getInventory().placeItemBackInInventory(item, Prediction.SERVER_ONLY);
        }
    }

    /** No criativo, quebrar não solta o item, como nos outros blocos. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.hasInfiniteMaterials()) {
            @Nullable TentBlockEntity tent = storage(level, pos, state);
            if (tent != null) {
                tent.take();
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        this.collapse(level, pos, state);
    }

    /** Só a célula da porta guarda o item. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return cell(state).isDoor() && state.getValue(LAYER) == 0 ? new TentBlockEntity(pos, state) : null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SIDE, DEPTH, LAYER, OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}

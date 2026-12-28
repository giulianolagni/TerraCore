package com.terracore.food;

import com.terracore.TerraCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Panela de ferro: cozinha sobre o fogo e prepara bebidas geladas longe dele. */
public final class IronPotBlock extends PreparationBlock {
    /** Blocos que aquecem a panela posta em cima deles. Os que têm {@code lit} precisam estar acesos. */
    public static final TagKey<Block> HEATS_POTS = TagKey.create(Registries.BLOCK, TerraCore.id("heats_pots"));
    /** Sobre algo que não a sustenta, como uma fogueira, a panela fica em uma trempe. */
    public static final BooleanProperty TRIVET = BooleanProperty.create("trivet");

    private static final VoxelShape SHAPE = Block.column(12, 0, 10);
    private static final double SURFACE = 0.6;

    IronPotBlock(BlockBehaviour.Properties properties) {
        super(properties, KitchenContent.IRON_POT_ENTITY);
        this.registerDefaultState(this.defaultBlockState().setValue(TRIVET, false));
    }

    static boolean isHeated(LevelReader level, BlockPos pos) {
        BlockState fire = level.getBlockState(pos.below());
        return fire.is(HEATS_POTS) && fire.getValueOrElse(BlockStateProperties.LIT, true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TRIVET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(TRIVET, needsTrivet(context.getLevel(), context.getClickedPos()));
    }

    private static boolean needsTrivet(LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return directionToNeighbour == Direction.DOWN ? state.setValue(TRIVET, needsTrivet(level, pos)) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(WORKING) || !isHeated(level, pos)) {
            return;
        }
        double x = pos.getX() + 0.3 + random.nextDouble() * 0.4;
        double z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
        level.addParticle(ParticleTypes.WHITE_SMOKE, x, pos.getY() + SURFACE, z, 0, 0.03, 0);
        level.addParticle(ParticleTypes.BUBBLE_POP, x, pos.getY() + SURFACE, z, 0, 0.01, 0);
        if (random.nextInt(6) == 0) {
            level.playLocalSound(pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.4F, 0.6F + random.nextFloat() * 0.3F, false);
        }
    }
}

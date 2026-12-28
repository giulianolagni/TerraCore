package com.terracore.forge;

import com.terracore.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rebolo de afiação: cada clique com uma lâmina é uma passada, que gasta um ponto de durabilidade e aumenta o fio. */
public final class SharpeningWheelBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    /** Segurar o botão repete as passadas neste ritmo. */
    private static final int STROKE_TICKS = 8;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    SharpeningWheelBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ForgeContent.SHARPENABLE) || !stack.isDamageableItem() || !ServerConfig.INSTANCE.forge.isEnabled()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel serverLevel) {
            sharpen(serverLevel, pos, player, stack);
        }
        return InteractionResult.SUCCESS;
    }

    private static void sharpen(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        int capacity = ForgeMath.edgeCapacity(stack.getMaxDamage());
        int edge = Sharpness.of(stack).edge();
        if (edge >= capacity) {
            player.sendOverlayMessage(Component.translatable("terracore.sharpening.full"));
            return;
        }
        // O desgaste vem antes, porque ele próprio consome fio. A última passada nunca quebra a ferramenta.
        stack.hurtWithoutBreaking(1, player);
        Sharpness.set(stack, ForgeMath.sharpen(edge, capacity));
        player.getCooldowns().addCooldown(stack, STROKE_TICKS);
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6F, 1.1F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 8, 0.15, 0.05, 0.15, 0.1);
        player.sendOverlayMessage(Component.translatable("terracore.sharpening.progress", Math.round(Sharpness.remaining(stack) * 100)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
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
}

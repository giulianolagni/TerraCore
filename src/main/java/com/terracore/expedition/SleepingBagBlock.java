package com.terracore.expedition;

import com.terracore.config.ServerConfig;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Saco de dormir: uma cama de um bloco só, para caber no meio da tenda, que nunca muda o ponto de renascimento.
 *
 * <p>Ocupa o bloco da cabeça; os pés passam por cima do vizinho, como no desenho. Agachar e usar o recolhe.
 */
public final class SleepingBagBlock extends AbstractBedBlock {
    private static final VoxelShape SHAPE = Block.column(16, 0, 3);

    SleepingBagBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(PART, BedPart.HEAD));
    }

    @Override
    protected EnvironmentAttribute<BedRule> getBedEnvironmentAttribute() {
        return EnvironmentAttributes.STRAW_BED_RULE;
    }

    /** Segue a cama de palha no que diz respeito a poder dormir. Onde ela explodiria, o saco só recusa. */
    @Override
    public BedRule getBedRule(Level level, BlockPos pos) {
        BedRule place = super.getBedRule(level, pos);
        Optional<Component> message = place.canSleep() == BedRule.Rule.NEVER
                ? Optional.of(Component.translatable("terracore.sleeping_bag.not_here")) : place.errorMessage();
        return new BedRule(place.canSleep(), BedRule.Rule.NEVER, false, false, message);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS_SERVER;
        }
        if (state.getValue(OCCUPIED)) {
            player.sendOverlayMessage(Component.translatable("block.minecraft.bed.occupied"));
        } else if (player.isSecondaryUseActive()) {
            this.rollUp(level, pos, player);
        } else if (!ServerConfig.INSTANCE.expedition.isEnabled()) {
            player.sendOverlayMessage(Component.translatable("terracore.sleeping_bag.disabled"));
        } else {
            player.startSleepInBed(this, state, this.getBedRule(level, pos), pos).ifLeft(problem -> {
                if (problem.message() != null) {
                    player.sendOverlayMessage(problem.message());
                }
            });
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private void rollUp(Level level, BlockPos pos, Player player) {
        level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.8F, 1.2F);
        player.getInventory().placeItemBackInInventory(new ItemStack(this), Prediction.SERVER_ONLY);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    /** Não há uma segunda metade para pôr. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return directionToNeighbour == Direction.DOWN && !this.canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected InteractionResult destroyOnUse(BlockState state, Level level, BlockPos pos, Player player) {
        return InteractionResult.CONSUME;
    }

    @Override
    protected void destroyOnLeave(Level level, BlockPos pos) {
    }
}

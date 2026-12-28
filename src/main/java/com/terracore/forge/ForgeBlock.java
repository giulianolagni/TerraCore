package com.terracore.forge;

import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import org.jspecify.annotations.Nullable;

/** Forja sem tela: um clique com carvão a alimenta, e cada clique com uma peça de metal a leva às brasas. */
public final class ForgeBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final int STROKE_TICKS = 10;
    private static final int CRACKLE_INTERVAL = 8;

    ForgeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!ServerConfig.INSTANCE.forge.isEnabled()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (stack.is(ForgeContent.FORGE_FUEL)) {
            if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof ForgeBlockEntity forge) {
                return forge.addFuel(serverLevel, stack, player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.CONSUME;
            }
            return InteractionResult.SUCCESS;
        }
        if (!stack.is(ForgeContent.TEMPERABLE)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel serverLevel) {
            if (state.getValue(LIT)) {
                heat(serverLevel, pos, player, stack);
            } else {
                player.sendOverlayMessage(Component.translatable("terracore.forge.unlit"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void heat(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        long now = level.getGameTime();
        float celsius = ForgeMath.heated(MetalHeat.celsius(stack, now), ServerConfig.INSTANCE.forge.heatingRateMultiplier.getAsDouble());
        MetalHeat.set(stack, celsius, now);
        player.getCooldowns().addCooldown(stack, STROKE_TICKS);
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.3F, 0.8F + celsius / ForgeMath.MAX_CELSIUS * 0.6F);
        level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 3, 0.2, 0, 0.2, 0);
        player.sendOverlayMessage(HotMetal.describe(celsius));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ForgeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, ForgeContent.FORGE_ENTITY.get(), (serverLevel, pos, current, entity) -> entity.serverTick(serverLevel, pos, current));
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

    /** Só é chamado no cliente, e por isso segue a config visual do jogador. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        var visual = ClientConfig.INSTANCE.visual;
        if (!state.getValue(LIT) || !visual.isEnabled()) {
            return;
        }
        float volume = (float) visual.ambientSoundMultiplier.getAsDouble();
        if (volume > 0 && random.nextInt(CRACKLE_INTERVAL) == 0) {
            level.playLocalSound(pos, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, volume, 0.9F, false);
        }
        int particles = (int) (visual.particleDensityMultiplier.getAsDouble() + random.nextDouble());
        for (int i = 0; i < particles; i++) {
            addEmber(level, pos, random, ParticleTypes.SMALL_FLAME, 0.01);
            addEmber(level, pos, random, ParticleTypes.SMOKE, 0.03);
        }
    }

    private static void addEmber(Level level, BlockPos pos, RandomSource random, ParticleOptions particle, double rise) {
        level.addParticle(particle, pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 1.05, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, rise, 0);
    }
}

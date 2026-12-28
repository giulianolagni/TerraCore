package com.terraviva.engineering;

import com.mojang.serialization.Codec;
import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import com.terraviva.core.Fuel;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/**
 * Fogueira reforçada: aquece mais e mais longe que a comum, mas consome lenha. Cada combustível dura oito vezes o que
 * duraria em uma fornalha.
 *
 * <p>Usa a entidade de bloco da fogueira do jogo, que já assa e desenha a comida. A reserva de lenha é um attachment dela.
 */
public final class ReinforcedCampfireBlock extends CampfireBlock {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraViva.MOD_ID);

    /** Ticks de fogo que restam. */
    private static final Supplier<AttachmentType<Double>> FUEL = ATTACHMENT_TYPES.register("campfire_fuel",
            () -> AttachmentType.builder(() -> 0.0).serialize(Codec.DOUBLE.fieldOf("ticks")).build());

    private static final int BURN_FACTOR = 8;
    /** Dois dias de fogo. Um combustível maior só entra com a fogueira vazia. */
    private static final double MAX_FUEL_TICKS = 48000;
    private static final double TICKS_PER_HOUR = 1000;
    private static final int SAVE_INTERVAL = 20;

    ReinforcedCampfireBlock(BlockBehaviour.Properties properties) {
        super(true, 1, properties);
        this.registerDefaultState(this.defaultBlockState().setValue(LIT, false));
    }

    /** Ticks de fogo que restam na fogueira da posição. */
    public static double fuelTicks(Level level, BlockPos pos) {
        @Nullable BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? 0 : entity.getExistingData(FUEL).orElse(0.0);
    }

    /** Sem o módulo ela é uma fogueira comum, que nasce acesa e nunca se apaga. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        @Nullable BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(LIT, state.getValue(LIT) && !ServerConfig.INSTANCE.engineering.isEnabled());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(EngineeringContent.HEATING_FUEL) || !ServerConfig.INSTANCE.engineering.isEnabled() || state.getValue(WATERLOGGED)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel serverLevel) {
            return addFuel(serverLevel, pos, state, stack, player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean addFuel(ServerLevel level, BlockPos pos, BlockState state, ItemStack stack, Player player) {
        @Nullable BlockEntity entity = level.getBlockEntity(pos);
        double fuel = fuelTicks(level, pos);
        int ticks = Fuel.burnTicks(level, pos, state, stack) * BURN_FACTOR;
        if (entity == null || ticks <= 0 || fuel > 0 && fuel + ticks > MAX_FUEL_TICKS) {
            return false;
        }
        entity.setData(FUEL, fuel + ticks);
        entity.setChanged();
        stack.consume(1, player);
        level.setBlockAndUpdate(pos, state.setValue(LIT, true));
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 0.9F);
        player.sendOverlayMessage(burnTime(fuel + ticks));
        return true;
    }

    private static Component burnTime(double ticks) {
        return Component.translatable("terraviva.campfire.fuel", Math.round(ticks / TICKS_PER_HOUR));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!ServerConfig.INSTANCE.engineering.isEnabled()) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide()) {
            double fuel = fuelTicks(level, pos);
            player.sendOverlayMessage(fuel > 0 ? burnTime(fuel) : Component.translatable("terraviva.campfire.empty"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        @Nullable BlockEntityTicker<T> cooking = super.getTicker(level, state, type);
        if (cooking == null || !state.getValue(LIT) || !(level instanceof ServerLevel serverLevel)) {
            return cooking;
        }
        return (ignored, pos, current, entity) -> {
            cooking.tick(serverLevel, pos, current, entity);
            burn(serverLevel, pos, current, entity);
        };
    }

    /** Uma pederneira acende a fogueira mesmo vazia, mas sem lenha ela se apaga logo em seguida. */
    private static void burn(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity) {
        var config = ServerConfig.INSTANCE.engineering;
        if (!config.isEnabled()) {
            return;
        }
        double left = Math.max(0, entity.getData(FUEL) - config.fuelConsumptionMultiplier.getAsDouble());
        entity.setData(FUEL, left);
        if (left <= 0) {
            level.setBlockAndUpdate(pos, state.setValue(LIT, false));
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 0.9F);
        } else if (level.getGameTime() % SAVE_INTERVAL == 0) {
            entity.setChanged();
        }
    }
}

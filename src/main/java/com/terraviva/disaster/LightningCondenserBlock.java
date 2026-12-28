package com.terraviva.disaster;

import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Para-raios de longo alcance que guarda a carga de cada raio, colhida com um clique. Com o módulo desligado, funciona
 * como um para-raios comum.
 */
public final class LightningCondenserBlock extends LightningRodBlock {
    public static final int MAX_CHARGE = 5;
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, MAX_CHARGE);
    /** Sorteada uma vez por carga colhida. */
    public static final ResourceKey<LootTable> HARVEST = ResourceKey.create(Registries.LOOT_TABLE, TerraViva.id("harvest/lightning_condenser"));

    LightningCondenserBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(CHARGE, 0));
    }

    /**
     * Onde o raio cai, com os condensadores levados em conta. Dentro do alcance, um condensador vence os para-raios
     * comuns. Só valem os que estão em chunks ativos: nos demais o raio ficaria parado, sem carregar nada.
     *
     * @param vanilla o bloco acima do para-raios que o jogo escolheu
     */
    public static Optional<BlockPos> findTarget(ServerLevel level, BlockPos center, Optional<BlockPos> vanilla) {
        boolean improved = ServerConfig.INSTANCE.disaster.isEnabled();
        int radius = improved ? ServerConfig.INSTANCE.disaster.lightningCondenserRadius.getAsInt() : RANGE;
        Optional<BlockPos> condenser = ChunkPos.rangeClosed(ChunkPos.containing(center), radius / 16 + 1)
                .filter(chunk -> level.hasChunk(chunk.x(), chunk.z()))
                .flatMap(chunk -> level.getPoiManager().getInChunk(type -> type.is(DisasterContent.CONDENSER_POI), chunk, PoiManager.Occupancy.ANY))
                .map(PoiRecord::getPos)
                .filter(pos -> pos.distSqr(center) <= (double) radius * radius
                        && level.isPositionEntityTicking(pos)
                        && pos.getY() == level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - 1)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(center)))
                .map(BlockPos::above);
        if (condenser.isEmpty() || vanilla.isEmpty()) {
            return condenser.or(() -> vanilla);
        }
        return improved || condenser.get().distSqr(center) <= vanilla.get().distSqr(center) ? condenser : vanilla;
    }

    @Override
    public void onLightningStrike(BlockState state, Level level, BlockPos pos) {
        int gained = ServerConfig.INSTANCE.disaster.isEnabled() ? 1 : 0;
        super.onLightningStrike(state.setValue(CHARGE, Math.min(MAX_CHARGE, state.getValue(CHARGE) + gained)), level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!ServerConfig.INSTANCE.disaster.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            int charge = state.getValue(CHARGE);
            if (charge == 0) {
                player.sendOverlayMessage(Component.translatable("terraviva.condenser.empty"));
            } else {
                harvest(serverLevel, pos, state, player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void harvest(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        int charge = state.getValue(CHARGE);
        for (int i = 0; i < charge; i++) {
            Block.dropFromBlockInteractLootTable(level, HARVEST, pos, state, null, ItemStack.EMPTY, player,
                    (dropLevel, stack) -> Block.popResource(dropLevel, pos, stack));
        }
        BlockState empty = state.setValue(CHARGE, 0);
        level.setBlockAndUpdate(pos, empty);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, empty));
        level.playSound(null, pos, SoundEvents.TRIDENT_RETURN, SoundSource.BLOCKS, 0.8F, 1.4F);
        player.sendOverlayMessage(Component.translatable("terraviva.condenser.harvested", charge, MAX_CHARGE));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return state.getValue(CHARGE) * 15 / MAX_CHARGE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CHARGE);
    }
}

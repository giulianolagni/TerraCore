package com.terracore.ecology;

import com.terracore.TerraCore;
import com.terracore.agriculture.CropGrowth;
import com.terracore.agriculture.Harvest;
import com.terracore.agriculture.Soils;
import com.terracore.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * Planta silvestre que brota, amadurece e se espalha na sua estação e murcha até a raiz no resto do ano.
 *
 * <p>As estações vêm das tags do calendário agrícola, então uma estufa também a mantém viva. Com o módulo de ecologia
 * desligado ela cresce o ano todo e não se espalha.
 */
public final class SeasonalPlantBlock extends VegetationBlock implements BonemealableBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final int DORMANT = 0;
    public static final int RIPE = 3;
    /** Idade depois da colheita: a planta continua viva. */
    private static final int HARVESTED = 1;

    private static final int GROWTH_ODDS = 5;
    private static final float WITHER_CHANCE = 0.25F;
    private static final double SPREAD_CHANCE = 0.05;
    private static final int SPREAD_RANGE = 2;
    private static final int CROWDING_RANGE = 4;
    private static final int MAX_NEIGHBORS = 4;

    private static final VoxelShape DORMANT_SHAPE = Block.column(8, 0, 4);
    private static final VoxelShape SPROUT_SHAPE = Block.column(10, 0, 8);
    private static final VoxelShape GROWN_SHAPE = Block.column(12, 0, 14);

    private final int minLight;
    private final ResourceKey<LootTable> harvest;

    /** @param minLight luz de que a planta precisa para crescer */
    SeasonalPlantBlock(Properties properties, String name, int minLight) {
        super(properties);
        this.minLight = minLight;
        this.harvest = ResourceKey.create(Registries.LOOT_TABLE, TerraCore.id("harvest/" + name));
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, DORMANT));
    }

    /** O que a colheita com a mão rende. */
    public ResourceKey<LootTable> harvestTable() {
        return this.harvest;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AGE)) {
            case DORMANT -> DORMANT_SHAPE;
            case HARVESTED -> SPROUT_SHAPE;
            default -> GROWN_SHAPE;
        };
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (ServerConfig.INSTANCE.ecology.isEnabled() && !CropGrowth.thrives(level, pos, state)) {
            if (age > DORMANT && random.nextFloat() < WITHER_CHANCE) {
                level.setBlock(pos, state.setValue(AGE, age - 1), Block.UPDATE_CLIENTS);
            }
            return;
        }
        if (level.getRawBrightness(pos, 0) < this.minLight) {
            return;
        }
        // O evento cobra da planta o ritmo do módulo de agricultura, também ao se espalhar.
        if (age < RIPE) {
            if (CommonHooks.canCropGrow(level, pos, state, random.nextInt(GROWTH_ODDS) == 0)) {
                BlockState grown = state.setValue(AGE, age + 1);
                level.setBlock(pos, grown, Block.UPDATE_CLIENTS);
                CommonHooks.fireCropGrowPost(level, pos, state);
                level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(grown));
            }
        } else if (CommonHooks.canCropGrow(level, pos, state, random.nextDouble() < spreadChance())) {
            this.spread(level, pos, random);
        }
    }

    private static double spreadChance() {
        var config = ServerConfig.INSTANCE.ecology;
        return config.isEnabled() ? SPREAD_CHANCE * config.vegetationSpreadMultiplier.getAsDouble() : 0;
    }

    /** Lança uma muda por perto. A planta não invade plantações nem passa de uma pequena moita. */
    private void spread(ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos target = pos.offset(random.nextIntBetweenInclusive(-SPREAD_RANGE, SPREAD_RANGE), random.nextIntBetweenInclusive(-1, 1),
                random.nextIntBetweenInclusive(-SPREAD_RANGE, SPREAD_RANGE));
        if (!level.isAreaLoaded(pos, CROWDING_RANGE) || !level.getBlockState(target).isAir()
                || Soils.isFarmland(level.getBlockState(target.below())) || !this.defaultBlockState().canSurvive(level, target)) {
            return;
        }
        long neighbors = BlockPos.betweenClosedStream(pos.offset(-CROWDING_RANGE, -1, -CROWDING_RANGE), pos.offset(CROWDING_RANGE, 1, CROWDING_RANGE))
                .filter(near -> !near.equals(pos) && level.getBlockState(near).is(this)).count();
        if (neighbors < MAX_NEIGHBORS) {
            level.setBlockAndUpdate(target, this.defaultBlockState());
        }
    }

    /** Com farinha de osso na mão, uma planta ainda verde deixa o item agir. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        return state.getValue(AGE) < RIPE && stack.is(Items.BONE_MEAL) ? InteractionResult.PASS
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) < RIPE) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (level instanceof ServerLevel server) {
            List<ItemStack> picks = new ArrayList<>();
            Block.dropFromBlockInteractLootTable(server, this.harvest, pos, state, null, null, player, (dropLevel, stack) -> picks.add(stack));
            Harvest.pick(server, pos, state, picks).forEach(stack -> Block.popResource(server, pos, stack));
            server.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8F + server.getRandom().nextFloat() * 0.4F);
            BlockState picked = state.setValue(AGE, HARVESTED);
            server.setBlock(pos, picked, Block.UPDATE_CLIENTS);
            server.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, picked));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return state.getValue(AGE) < RIPE;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        level.setBlock(pos, state.setValue(AGE, Math.min(RIPE, state.getValue(AGE) + 1)), Block.UPDATE_CLIENTS);
    }
}

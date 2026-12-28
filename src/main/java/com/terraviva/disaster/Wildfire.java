package com.terraviva.disaster;

import com.terraviva.TerraViva;
import com.terraviva.climate.Climate;
import com.terraviva.config.ServerConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;

/** Focos de incêndio da onda de calor. Só começam em vegetação seca, de dia e ao ar livre; o fogo do jogo faz o resto. */
public final class Wildfire {
    /** Vegetação que pode pegar fogo sozinha. */
    public static final TagKey<Block> DRY_VEGETATION = TagKey.create(Registries.BLOCK, TerraViva.id("dry_vegetation"));

    /** Em média, uma tentativa a cada tantos ticks por grupo de jogadores. Só dá em algo quando cai em vegetação. */
    private static final double INTERVAL = 2400;
    private static final int RANGE = 48;

    private Wildfire() {
    }

    static void tick(ServerLevel level, List<ServerPlayer> witnesses, double strength) {
        double chance = strength * ServerConfig.INSTANCE.disaster.wildfireRiskMultiplier.getAsDouble() / INTERVAL;
        if (chance <= 0 || !level.isBrightOutside()) {
            return;
        }
        for (ServerPlayer player : Witnesses.onePerRegion(witnesses, 2 * RANGE)) {
            if (level.getRandom().nextDouble() < chance) {
                BlockPos column = Witnesses.randomColumn(player, RANGE, level.getRandom());
                if (level.isPositionEntityTicking(column)) {
                    ignite(level, column);
                }
            }
        }
    }

    /** Põe fogo na vegetação do topo da coluna, se ela estiver seca. Retorna se começou um incêndio. */
    public static boolean ignite(ServerLevel level, BlockPos column) {
        BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column).below();
        BlockState plant = level.getBlockState(top);
        if (!ServerConfig.INSTANCE.disaster.blockDamageEnabled.getAsBoolean()
                || !plant.is(DRY_VEGETATION)
                || Climate.dryness(level, top) <= 0
                || level.isRaining()
                || level.getBiome(top).is(Tags.Biomes.IS_WET)
                || !level.canSpreadFireAround(top)) {
            return false;
        }
        BlockPos fire = top;
        if (!plant.getCollisionShape(level, top).isEmpty()) {
            fire = top.above();
        } else if (plant.getBlock() instanceof DoublePlantBlock && plant.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            fire = top.below();
        }
        BlockState flames = BaseFireBlock.getState(level, fire);
        return flames.canSurvive(level, fire) && level.setBlockAndUpdate(fire, flames);
    }
}

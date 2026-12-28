package com.terracore.season;

import com.terracore.config.ServerConfig;
import com.terracore.core.HeatZones;
import com.terracore.core.Humidity;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;

/**
 * Aplica a estação à superfície do mundo, uma coluna por vez: congela e degela, acumula neve, forma e seca lama e
 * evapora poças.
 *
 * <p>Só o bloco mais alto da coluna muda, então nada debaixo de um teto é afetado. Do gelo, só {@link Blocks#ICE}
 * derrete: gelo compactado, azul, quebradiço, cristais e pingentes são formações permanentes.
 *
 * @param raining       se está chovendo ou nevando na dimensão
 * @param maxSnowLayers camadas de neve que o auge do inverno acumula
 */
public record SurfaceUpdater(ServerLevel level, SeasonState state, boolean raining, int maxSnowLayers, RandomSource random) {
    /** Fendas podem expor cavernas ao céu: abaixo desta profundidade a coluna é tratada como subterrânea. */
    private static final int MAX_DEPTH_BELOW_SEA = 8;
    private static final int MAX_BLOCK_LIGHT = 10;

    private static final float SNOW_CHANCE = 0.35F;
    private static final float MIN_CHANGE_CHANCE = 0.1F;
    private static final float MAX_CHANGE_CHANCE = 0.6F;
    private static final float SUMMER_THAW_BONUS = 0.3F;

    private static final float MUD_START_CHANCE = 0.01F;
    private static final float MUD_SPREAD_CHANCE = 0.25F;
    private static final int MAX_MUD_PER_CHUNK = 40;
    private static final float WET_BIOME_DOWNFALL = 0.6F;
    private static final int MOISTURE_RANGE = 3;
    private static final float MUD_DRY_CHANCE = 0.15F;
    private static final float MUD_SUMMER_DRY_CHANCE = 0.5F;

    private static final int MAX_PUDDLE_SIZE = 3;
    private static final float PUDDLE_DRY_CHANCE = 0.15F;
    /** Alcance da irrigação das plantações do jogo. */
    private static final int IRRIGATION_RANGE = 4;

    /** Maior distância lida em volta da coluna: a ponta de uma poça e a irrigação a partir dela. */
    private static final int NEIGHBOR_RANGE = MAX_PUDDLE_SIZE - 1 + IRRIGATION_RANGE;

    /** Contexto real da dimensão neste tick. */
    static SurfaceUpdater forLevel(ServerLevel level) {
        return new SurfaceUpdater(level, Seasons.get(level), level.isRaining(),
                ServerConfig.INSTANCE.season.maxSnowLayers.getAsInt(), level.getRandom());
    }

    /** Atualiza a coluna. Cada chamada muda no máximo um passo, e a maioria não muda nada. */
    public void update(LevelChunk chunk, int x, int z) {
        BlockPos ground = new BlockPos(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        if (!this.state.active()
                || ground.getY() < Math.max(this.level.getMinY(), this.level.getSeaLevel() - MAX_DEPTH_BELOW_SEA)
                || !this.level.isAreaLoaded(ground, NEIGHBOR_RANGE)) {
            return;
        }
        if (this.dryMud(chunk, ground)) {
            return;
        }
        BlockPos top = ground.above();
        Holder<Biome> biome = this.level.getBiome(top);
        float temperature = SeasonalClimate.temperature(this.level, biome.value(), top, this.state);
        if (SeasonalClimate.isSeasonal(biome)) {
            this.updateIceAndSnow(biome.value(), ground, top, temperature);
        }
        if (temperature < SeasonalClimate.FREEZING) {
            return;
        }
        if (this.state.is(Season.SPRING) && this.raining) {
            this.formMud(chunk, biome.value(), ground, top);
        } else if (this.state.is(Season.SUMMER) && !this.raining) {
            this.evaporatePuddle(biome, ground);
        }
    }

    private void updateIceAndSnow(Biome biome, BlockPos ground, BlockPos top, float temperature) {
        boolean naturallyCold = biome.coldEnoughToSnow(top, this.level.getSeaLevel());
        boolean freezing = temperature < SeasonalClimate.FREEZING;
        if (freezing && HeatZones.preventsFreezing(this.level, ground)) {
            return;
        }
        if (freezing && !naturallyCold) {
            this.freezeWater(ground, temperature);
        }
        if (freezing && this.raining && biome.hasPrecipitation() && (!naturallyCold || this.state.is(Season.WINTER))) {
            this.accumulateSnow(top);
        } else if (naturallyCold && !this.state.is(Season.WINTER)) {
            // A cobertura natural destes biomas é permanente; só o excesso do inverno derrete.
            this.thawSnow(top, temperature, Math.max(1, this.level.getGameRules().get(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT)));
        } else if (!freezing) {
            this.thawSnow(top, temperature, 0);
            this.thawIce(ground, temperature);
        }
    }

    /** Congela da margem para o centro, como o jogo faz nos biomas frios. */
    private void freezeWater(BlockPos pos, float temperature) {
        if (this.isStillWater(pos)
                && this.level.getBrightness(LightLayer.BLOCK, pos) < MAX_BLOCK_LIGHT
                && !this.isSurroundedByWater(pos)
                && this.random.nextFloat() < changeChance(SeasonalClimate.FREEZING - temperature)) {
            this.level.setBlockAndUpdate(pos, Blocks.ICE.defaultBlockState());
        }
    }

    private void accumulateSnow(BlockPos pos) {
        BlockState current = this.level.getBlockState(pos);
        BlockState oneLayer = Blocks.SNOW.defaultBlockState();
        int layers = current.is(Blocks.SNOW) ? current.getValue(SnowLayerBlock.LAYERS) : 0;
        if (layers >= this.snowLimit()
                || layers == 0 && !current.isAir()
                || !this.level.isInsideBuildHeight(pos.getY())
                || this.level.getBrightness(LightLayer.BLOCK, pos) >= MAX_BLOCK_LIGHT
                || !oneLayer.canSurvive(this.level, pos)
                || this.random.nextFloat() >= SNOW_CHANCE) {
            return;
        }
        BlockState deeper = oneLayer.setValue(SnowLayerBlock.LAYERS, layers + 1);
        Block.pushEntitiesUp(current, deeper, this.level, pos);
        this.level.setBlockAndUpdate(pos, deeper);
    }

    /** Limite de camadas da fase atual. A regra de jogo em zero desliga o acúmulo também aqui. */
    private int snowLimit() {
        int gameRule = this.level.getGameRules().get(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT);
        if (gameRule == 0 || !this.state.is(Season.WINTER)) {
            return gameRule;
        }
        int seasonal = this.state.phase() == SeasonPhase.EARLY_WINTER ? Math.ceilDiv(this.maxSnowLayers, 2) : this.maxSnowLayers;
        return Math.max(gameRule, seasonal);
    }

    private void thawSnow(BlockPos pos, float temperature, int remainingLayers) {
        BlockState snow = this.level.getBlockState(pos);
        if (!snow.is(Blocks.SNOW)) {
            return;
        }
        int layers = snow.getValue(SnowLayerBlock.LAYERS);
        if (layers > remainingLayers && this.random.nextFloat() < this.thawChance(temperature)) {
            this.level.setBlockAndUpdate(pos, layers == 1
                    ? Blocks.AIR.defaultBlockState()
                    : snow.setValue(SnowLayerBlock.LAYERS, layers - 1));
        }
    }

    /** Derrete o gelo de lagos e rios. Gelo sem contenção em volta parece construção, e derretê-lo causaria inundação. */
    private void thawIce(BlockPos pos, float temperature) {
        if (this.level.getBlockState(pos).is(Blocks.ICE)
                && isContained(this.level, pos)
                && this.random.nextFloat() < this.thawChance(temperature)) {
            this.level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }
    }

    private float thawChance(float temperature) {
        float chance = changeChance(temperature - SeasonalClimate.FREEZING);
        return this.state.is(Season.SUMMER) ? chance + SUMMER_THAW_BONUS : chance;
    }

    /** Quanto mais longe do ponto de congelamento, mais rápida a mudança. */
    private static float changeChance(float degreesFromFreezing) {
        return Math.clamp(degreesFromFreezing, MIN_CHANGE_CHANCE, MAX_CHANGE_CHANCE);
    }

    private void formMud(LevelChunk chunk, Biome biome, BlockPos pos, BlockPos above) {
        BlockState soil = this.level.getBlockState(pos);
        if (!soil.is(Blocks.GRASS_BLOCK) && !soil.is(BlockTags.CONVERTIBLE_TO_MUD)
                || !this.level.getBlockState(above).isAir()
                || biome.getPrecipitationAt(above, this.level.getSeaLevel()) != Biome.Precipitation.RAIN) {
            return;
        }
        // Lama nova é rara, mas se espalha: o resultado são manchas, e não blocos salpicados.
        boolean nextToMud = Direction.Plane.HORIZONTAL.stream().anyMatch(side -> this.level.getBlockState(pos.relative(side)).is(Blocks.MUD));
        if (this.random.nextFloat() < (nextToMud ? MUD_SPREAD_CHANCE : MUD_START_CHANCE)
                && SeasonalMud.of(chunk).originals().size() < MAX_MUD_PER_CHUNK
                && this.isMoist(biome, pos)) {
            SeasonalMud.remember(chunk, pos, soil);
            this.level.setBlockAndUpdate(pos, Blocks.MUD.defaultBlockState());
        }
    }

    private boolean isMoist(Biome biome, BlockPos pos) {
        return biome.getModifiedClimateSettings().downfall() >= WET_BIOME_DOWNFALL
                || BlockPos.betweenClosedStream(pos.offset(-MOISTURE_RANGE, -1, -MOISTURE_RANGE), pos.offset(MOISTURE_RANGE, 0, MOISTURE_RANGE))
                        .anyMatch(this.level::isWaterAt);
    }

    /** Devolve o solo original quando a chuva para. Retorna se a posição era lama criada pelo mod. */
    private boolean dryMud(LevelChunk chunk, BlockPos pos) {
        Optional<BlockState> original = Optional.ofNullable(SeasonalMud.of(chunk).originals().get(pos));
        if (original.isEmpty()) {
            return false;
        }
        BlockState mud = this.level.getBlockState(pos);
        if (!mud.is(Blocks.MUD)) {
            SeasonalMud.forget(chunk, pos);
            return false;
        }
        boolean stillWet = this.raining && this.state.is(Season.SPRING);
        if (!stillWet && this.dries(pos, this.state.is(Season.SUMMER) ? MUD_SUMMER_DRY_CHANCE : MUD_DRY_CHANCE)) {
            BlockState soil = Block.updateFromNeighbourShapes(original.get(), this.level, pos);
            SeasonalMud.forget(chunk, pos);
            Block.pushEntitiesUp(mud, soil, this.level, pos);
            this.level.setBlockAndUpdate(pos, soil);
        }
        return true;
    }

    /** Sorteia se a água da posição evapora nesta visita. O ar úmido a segura e o seco a leva mais depressa. */
    private boolean dries(BlockPos pos, float chance) {
        return this.random.nextFloat() < chance * Humidity.dryingFactor(Humidity.of(this.level, pos));
    }

    private void evaporatePuddle(Holder<Biome> biome, BlockPos pos) {
        if (!this.isStillWater(pos)
                || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(Tags.Biomes.IS_SWAMP)
                || !this.dries(pos, PUDDLE_DRY_CHANCE)) {
            return;
        }
        // A poça some inteira de uma vez: com uma fonte a menos, as vizinhas a encheriam de novo.
        Set<BlockPos> puddle = this.findPuddle(pos);
        if (!puddle.isEmpty() && puddle.stream().noneMatch(this::isUsedByPlants)) {
            puddle.forEach(water -> this.level.setBlockAndUpdate(water, Blocks.AIR.defaultBlockState()));
        }
    }

    /** Água ligada à posição, ou vazio se ela for grande, funda, coberta ou não estiver sobre solo natural. */
    private Set<BlockPos> findPuddle(BlockPos start) {
        Set<BlockPos> puddle = new LinkedHashSet<>();
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        pending.add(start);
        while (!pending.isEmpty()) {
            BlockPos pos = pending.remove();
            if (!this.level.isWaterAt(pos) || !puddle.add(pos)) {
                continue;
            }
            if (puddle.size() > MAX_PUDDLE_SIZE
                    || !(this.level.getBlockState(pos).getBlock() instanceof LiquidBlock)
                    || !this.level.canSeeSky(pos.above())
                    || this.level.isWaterAt(pos.above())
                    || !isNaturalBed(this.level.getBlockState(pos.below()))) {
                return Set.of();
            }
            Direction.Plane.HORIZONTAL.forEach(side -> pending.add(pos.relative(side)));
        }
        return puddle;
    }

    private static boolean isNaturalBed(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY);
    }

    /** A config de irrigação pode levar a água mais longe que o jogo. Se não dá para ver até lá, a poça é preservada. */
    private boolean isUsedByPlants(BlockPos water) {
        var agriculture = ServerConfig.INSTANCE.agriculture;
        int range = agriculture.isEnabled() ? Math.max(IRRIGATION_RANGE, agriculture.irrigationRadius.getAsInt()) : IRRIGATION_RANGE;
        if (range > IRRIGATION_RANGE && !this.level.isAreaLoaded(water, range)) {
            return true;
        }
        return BlockPos.betweenClosedStream(water.offset(-range, -1, -range), water.offset(range, 1, range))
                .map(this.level::getBlockState)
                .anyMatch(state -> state.getBlock() instanceof FarmlandBlock || state.is(Blocks.SUGAR_CANE));
    }

    private boolean isStillWater(BlockPos pos) {
        BlockState state = this.level.getBlockState(pos);
        return state.getBlock() instanceof LiquidBlock && state.getFluidState().isSourceOfType(Fluids.WATER);
    }

    private boolean isSurroundedByWater(BlockPos pos) {
        return Direction.Plane.HORIZONTAL.stream().allMatch(side -> this.level.isWaterAt(pos.relative(side)));
    }

    /** Se o gelo da posição pode virar água sem que ela escorra. */
    public static boolean isContained(ServerLevel level, BlockPos pos) {
        return holdsWater(level, pos, Direction.DOWN)
                && Direction.Plane.HORIZONTAL.stream().allMatch(side -> holdsWater(level, pos, side));
    }

    private static boolean holdsWater(ServerLevel level, BlockPos pos, Direction side) {
        BlockPos neighbor = pos.relative(side);
        BlockState state = level.getBlockState(neighbor);
        return state.is(Blocks.ICE) || level.isWaterAt(neighbor) || state.isFaceSturdy(level, neighbor, side.getOpposite());
    }
}

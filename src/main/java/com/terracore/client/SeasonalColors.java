package com.terracore.client;

import com.terracore.config.ClientConfig;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Tinge a grama e as folhas conforme a estação e redesenha os chunks quando a cor muda.
 *
 * <p>Os {@link ColorResolver} rodam nas threads que montam os chunks, por isso só leem {@link #current}, imutável.
 */
final class SeasonalColors {
    /** Passos de cor por ano: a diferença entre dois passos não é perceptível, e redesenhar tem custo. */
    private static final int STEPS_PER_YEAR = 96;
    private static final int COLUMNS_PER_TICK = 6;
    private static final int BIRCH_COLOR = 0xFF80A755;

    private static final ColorResolver GRASS = (biome, x, z) -> tint(SeasonalTint.GRASS, biome.getGrassColor(x, z), biome);
    private static final ColorResolver FOLIAGE = (biome, x, z) -> tint(SeasonalTint.FOLIAGE, biome.getFoliageColor(), biome);
    private static final ColorResolver BIRCH = (biome, x, z) -> tint(SeasonalTint.BIRCH, BIRCH_COLOR, biome);

    private static volatile Look current = Look.NONE;

    /** Colunas de chunks que ainda mostram a cor anterior, das mais distantes para as mais próximas. */
    private static final List<ChunkPos> outdated = new ArrayList<>();
    private static @Nullable ClientLevel lastLevel;

    private SeasonalColors() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((RegisterColorHandlersEvent.ColorResolvers event) -> List.of(GRASS, FOLIAGE, BIRCH).forEach(event::register));
        modBus.addListener(SeasonalColors::registerTintSources);
    }

    /** Abeto, selva, acácia e mangue são perenes e mantêm a cor original. */
    private static void registerTintSources(RegisterColorHandlersEvent.BlockTintSources event) {
        wrap(event, SeasonalTint.GRASS, GRASS, Blocks.GRASS_BLOCK, Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN, Blocks.BUSH);
        wrap(event, SeasonalTint.FOLIAGE, FOLIAGE, Blocks.OAK_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.VINE);
        wrap(event, SeasonalTint.BIRCH, BIRCH, Blocks.BIRCH_LEAVES);
    }

    private static void wrap(RegisterColorHandlersEvent.BlockTintSources event, SeasonalTint palette, ColorResolver resolver, Block... blocks) {
        for (Block block : blocks) {
            List<BlockTintSource> sources = event.getBlockColors().getTintSources(block.defaultBlockState());
            event.register(sources.stream().<BlockTintSource>map(source -> new SeasonalSource(source, palette, resolver)).toList(), block);
        }
    }

    private static int tint(SeasonalTint palette, int color, Biome biome) {
        Look look = current;
        return look.strength == 0
                ? color
                : palette.apply(color, (double) look.step / STEPS_PER_YEAR, look.strength * SeasonalTint.biomeStrength(biome.getBaseTemperature()));
    }

    /** Chamado a cada tick do cliente. Só redesenha quando o passo de cor ou a config muda. */
    static void tick(ClientLevel level) {
        Look look = Look.of(Seasons.get(level));
        if (level != lastLevel) {
            // Um mundo recém-carregado ainda não tem chunks desenhados com a cor anterior.
            lastLevel = level;
            outdated.clear();
        }
        if (!look.equals(current)) {
            current = look;
            level.clearTintCaches();
            markViewOutdated();
        }
        for (int i = 0; i < COLUMNS_PER_TICK && !outdated.isEmpty(); i++) {
            ChunkPos pos = outdated.removeLast();
            level.setSectionRangeDirty(pos.x(), level.getMinSectionY(), pos.z(), pos.x(), level.getMaxSectionY(), pos.z());
        }
    }

    static void clear() {
        current = Look.NONE;
        lastLevel = null;
        outdated.clear();
    }

    private static void markViewOutdated() {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos camera = BlockPos.containing(minecraft.gameRenderer.mainCamera().position());
        int centerX = SectionPos.blockToSectionCoord(camera.getX());
        int centerZ = SectionPos.blockToSectionCoord(camera.getZ());
        int radius = minecraft.options.getEffectiveRenderDistance() + 1;
        outdated.clear();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                outdated.add(new ChunkPos(centerX + x, centerZ + z));
            }
        }
        outdated.sort(Comparator.comparingInt((ChunkPos pos) -> Math.max(Math.abs(pos.x() - centerX), Math.abs(pos.z() - centerZ))).reversed());
    }

    /** Aparência atual da vegetação. */
    private record Look(int step, double strength) {
        private static final Look NONE = new Look(0, 0);

        private static Look of(SeasonState state) {
            var config = ClientConfig.INSTANCE.visual;
            if (!state.active() || !config.isEnabled()) {
                return NONE;
            }
            return new Look((int) (state.date().yearProgress() * STEPS_PER_YEAR), config.seasonalTintMultiplier.getAsDouble());
        }
    }

    /** Troca só a cor no mundo; item, partículas e propriedades seguem a fonte original. */
    record SeasonalSource(BlockTintSource original, SeasonalTint palette, ColorResolver resolver) implements BlockTintSource {
        @Override
        public int color(BlockState state) {
            return this.original.color(state);
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            boolean upperHalf = state.hasProperty(DoublePlantBlock.HALF) && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
            return level.getBlockTint(upperHalf ? pos.below() : pos, this.resolver);
        }

        @Override
        public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            // As partículas do bloco de grama são de terra e não recebem cor.
            return state.is(Blocks.GRASS_BLOCK) ? this.original.colorAsTerrainParticle(state, level, pos) : this.colorInWorld(state, level, pos);
        }

        @Override
        public Set<Property<?>> relevantProperties() {
            return this.original.relevantProperties();
        }
    }
}

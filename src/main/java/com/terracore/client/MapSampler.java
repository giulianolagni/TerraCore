package com.terracore.client;

import com.terracore.atlas.MapLayers;
import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapRegion.Column;
import com.terracore.atlas.MapRegion.Vegetation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** Lê do mundo o que se vê de cima em uma coluna, na superfície ou em uma fatia das cavernas. */
final class MapSampler {
    private static final int MAX_WATER_DEPTH = 24;
    /** Até onde se enxerga abaixo da fatia: do teto do Nether ainda se vê o mar de lava. */
    private static final int MAX_DROP = 96;
    /** Rocha maciça e vão sem fundo à vista, nas fatias. */
    private static final int ROCK = 0x1C1C22;
    private static final int ABYSS = 0x08080C;

    private final BlockPalette palette = new BlockPalette();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos floor = new BlockPos.MutableBlockPos();

    void refresh(Minecraft minecraft) {
        this.palette.refresh(minecraft);
    }

    /** Cor da textura com a do bioma por cima. */
    static int multiply(int color, int tint) {
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            result |= (color >> shift & 0xFF) * (tint >> shift & 0xFF) / 255 << shift;
        }
        return result;
    }

    /** Nulo onde não há nada até o fundo do mundo, como no vazio do End. */
    @Nullable Column surface(ClientLevel level, LevelChunk chunk, int x, int z) {
        this.pos.set(x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), z);
        BlockState state = chunk.getBlockState(this.pos);
        // Vidro, tochas e outros blocos sem cor no mapa do jogo deixam ver o que está embaixo.
        while (state.getMapColor(level, this.pos) == MapColor.NONE) {
            this.pos.move(0, -1, 0);
            if (this.pos.getY() < level.getMinY()) {
                return null;
            }
            state = chunk.getBlockState(this.pos);
        }
        int ground = Math.min(this.pos.getY(), chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15));
        return this.describe(level, chunk, state, ground);
    }

    /** Chão da caverna visto a partir do alto da fatia. */
    Column cave(ClientLevel level, LevelChunk chunk, int x, int z, int slice) {
        int bottom = Math.max(level.getMinY(), MapLayers.bottomOf(slice));
        this.pos.set(x, Math.min(level.getMaxY(), MapLayers.topOf(slice)), z);
        BlockState state = chunk.getBlockState(this.pos);
        while (this.isSolid(level, state)) {
            this.pos.move(0, -1, 0);
            if (this.pos.getY() < bottom) {
                return Column.plain(ROCK, bottom);
            }
            state = chunk.getBlockState(this.pos);
        }
        int lowest = Math.max(level.getMinY(), bottom - MAX_DROP);
        while (!this.isSolid(level, state) && state.getFluidState().isEmpty()) {
            this.pos.move(0, -1, 0);
            if (this.pos.getY() < lowest) {
                return Column.plain(ABYSS, lowest);
            }
            state = chunk.getBlockState(this.pos);
        }
        return this.describe(level, chunk, state, this.pos.getY());
    }

    private boolean isSolid(ClientLevel level, BlockState state) {
        return !state.isAir() && !state.getCollisionShape(level, this.pos).isEmpty();
    }

    private Column describe(ClientLevel level, LevelChunk chunk, BlockState state, int height) {
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty() && !this.isSolid(level, state)) {
            int color = this.palette.fluid(level, this.pos, state, fluid);
            return fluid.is(FluidTags.WATER) ? Column.water(this.overFloor(level, chunk, color), height) : Column.plain(color, height);
        }
        BlockPalette.Look look = this.palette.of(level, this.pos, state);
        @Nullable BlockTintSource source = look.tintIndex() < 0 ? null
                : Minecraft.getInstance().getBlockColors().getTintSource(state, look.tintIndex());
        if (source instanceof SeasonalColors.SeasonalSource seasonal) {
            Vegetation vegetation = MapShading.vegetationOf(seasonal.palette());
            double strength = SeasonalTint.biomeStrength(level.getBiome(this.pos).value().getBaseTemperature());
            return new Column(multiply(look.rgb(), seasonal.original().colorInWorld(state, level, this.pos)), gray(look.rgb()), height,
                    vegetation, (int) Math.round(strength * MapRegion.MAX_STRENGTH), false);
        }
        return Column.plain(source == null ? look.rgb() : multiply(look.rgb(), source.colorInWorld(state, level, this.pos)), height);
    }

    private int overFloor(ClientLevel level, LevelChunk chunk, int water) {
        this.floor.set(this.pos);
        int depth = 0;
        BlockState state;
        do {
            this.floor.move(0, -1, 0);
            depth++;
            state = chunk.getBlockState(this.floor);
        } while (depth < MAX_WATER_DEPTH && this.floor.getY() > level.getMinY() && state.getFluidState().is(FluidTags.WATER));
        return MapShading.waterOver(water, this.palette.of(level, this.floor, state).rgb(), depth);
    }

    private static int gray(int color) {
        return ((color >> 16 & 0xFF) + (color >> 8 & 0xFF) + (color & 0xFF)) / 3;
    }
}

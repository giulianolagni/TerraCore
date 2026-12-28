package com.terraviva.shelter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * Mundo desenhado em texto, uma camada por vez, de baixo para cima; cada linha é um z e cada coluna, um x. Fora do desenho
 * há só ar e, abaixo dele, chão.
 *
 * <p>{@code #} parede, {@code .} ar, {@code F} fogueira, {@code f} fornalha acesa, {@code ?} chunk não carregado.
 */
final class AsciiGrid implements AirGrid {
    static final ThermalBlock CAMPFIRE = new ThermalBlock(12, 1);
    static final ThermalBlock FURNACE = new ThermalBlock(8, 0.35F);
    static final double WALL_INSULATION = 0.5;

    private final String[][] layers;

    AsciiGrid(String... layers) {
        this.layers = new String[layers.length][];
        for (int y = 0; y < layers.length; y++) {
            this.layers[y] = layers[y].split("/");
        }
    }

    private char at(long pos) {
        int x = BlockPos.getX(pos);
        int y = BlockPos.getY(pos);
        int z = BlockPos.getZ(pos);
        if (y < 0) {
            return '#';
        }
        boolean inside = y < this.layers.length && z >= 0 && z < this.layers[y].length && x >= 0 && x < this.layers[y][z].length();
        return inside ? this.layers[y][z].charAt(x) : '.';
    }

    private boolean isSolid(long pos) {
        char block = this.at(pos);
        return block == '#' || block == 'f';
    }

    @Override
    public boolean isLoaded(long pos) {
        return this.at(pos) != '?';
    }

    @Override
    public boolean flows(long from, Direction direction) {
        return !this.isSolid(from) && !this.isSolid(BlockPos.offset(from, direction));
    }

    @Override
    public boolean seesSky(long pos) {
        for (int y = BlockPos.getY(pos); y < this.layers.length; y++) {
            if (this.isSolid(BlockPos.asLong(BlockPos.getX(pos), y, BlockPos.getZ(pos)))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public double insulation(long from, Direction direction) {
        return WALL_INSULATION;
    }

    @Override
    public @Nullable ThermalBlock thermalBlock(long pos) {
        return switch (this.at(pos)) {
            case 'F' -> CAMPFIRE;
            case 'f' -> FURNACE;
            default -> null;
        };
    }
}

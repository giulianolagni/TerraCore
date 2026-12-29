package com.terracore.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * Cor de cada bloco visto de cima: a média da textura da face superior. Vem dos modelos carregados, então segue os pacotes
 * de recursos e vale para blocos de qualquer mod.
 */
final class BlockPalette {
    private static final int MIN_ALPHA = 26;

    private final Map<BlockState, Look> looks = new IdentityHashMap<>();
    private final Map<TextureAtlasSprite, Integer> averages = new IdentityHashMap<>();
    private final RandomSource random = RandomSource.create();
    private @Nullable BlockStateModelSet models;

    /**
     * @param rgb       média da textura, ainda sem a cor do bioma
     * @param tintIndex camada da cor do bioma, ou -1 se o bloco não a recebe
     */
    record Look(int rgb, int tintIndex) {
    }

    /** Recarregar os recursos troca os modelos, e as cores guardadas deixam de valer. */
    void refresh(Minecraft minecraft) {
        BlockStateModelSet loaded = minecraft.getModelManager().getBlockStateModelSet();
        if (loaded != this.models) {
            this.models = loaded;
            this.looks.clear();
            this.averages.clear();
        }
    }

    Look of(ClientLevel level, BlockPos pos, BlockState state) {
        @Nullable Look known = this.looks.get(state);
        if (known == null) {
            known = this.compute(level, pos, state);
            this.looks.put(state, known);
        }
        return known;
    }

    /** Cor de um líquido, já com a do bioma. */
    int fluid(ClientLevel level, BlockPos pos, BlockState state, FluidState fluid) {
        FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid);
        int average = this.average(model.stillMaterial().sprite());
        return model.fluidTintSource() == null ? average
                : MapSampler.multiply(average, model.fluidTintSource().colorInWorld(fluid, state, level, pos));
    }

    private Look compute(ClientLevel level, BlockPos pos, BlockState state) {
        BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(level, pos, state, this.random, parts);
        @Nullable BakedQuad top = topOf(parts, Direction.UP);
        if (top == null) {
            // Plantas e blocos que não encostam na face de cima do cubo.
            top = topOf(parts, null);
        }
        if (top == null) {
            return new Look(this.average(model.particleMaterial(level, pos, state).sprite()), -1);
        }
        return new Look(this.average(top.materialInfo().sprite()), top.materialInfo().tintIndex());
    }

    private static @Nullable BakedQuad topOf(List<BlockStateModelPart> parts, @Nullable Direction side) {
        @Nullable BakedQuad any = null;
        for (BlockStateModelPart part : parts) {
            for (BakedQuad quad : part.getQuads(side)) {
                if (side != null || quad.direction() == Direction.UP) {
                    return quad;
                }
                any = any == null ? quad : any;
            }
        }
        return any;
    }

    private int average(TextureAtlasSprite sprite) {
        return this.averages.computeIfAbsent(sprite, key -> averageOf(key.contents().getOriginalImage()));
    }

    /** Média dos pixels visíveis. */
    private static int averageOf(NativeImage image) {
        long red = 0;
        long green = 0;
        long blue = 0;
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getPixel(x, y);
                if (ARGB.alpha(color) >= MIN_ALPHA) {
                    red += ARGB.red(color);
                    green += ARGB.green(color);
                    blue += ARGB.blue(color);
                    count++;
                }
            }
        }
        return count == 0 ? 0 : ARGB.color(0, (int) (red / count), (int) (green / count), (int) (blue / count));
    }
}

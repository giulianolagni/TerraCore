package com.terracore.atlas;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Nomes de dimensões e biomas para o jogador. O jogo não traduz os das dimensões. */
public final class AtlasDimensions {
    private AtlasDimensions() {
    }

    /** As de outros mods usam a tradução que eles tiverem ou, na falta dela, o próprio identificador arrumado. */
    public static Component name(ResourceKey<Level> dimension) {
        if (dimension == Level.OVERWORLD) {
            return Component.translatable("terracore.dimension.overworld");
        }
        if (dimension == Level.NETHER) {
            return Component.translatable("terracore.dimension.the_nether");
        }
        if (dimension == Level.END) {
            return Component.translatable("terracore.dimension.the_end");
        }
        return Component.translatableWithFallback(dimension.identifier().toLanguageKey("dimension"), readable(dimension.identifier()));
    }

    public static Component biomeName(Identifier biome) {
        return Component.translatableWithFallback(biome.toLanguageKey("biome"), readable(biome));
    }

    static String readable(Identifier id) {
        return Arrays.stream(id.getPath().split("[_/]+")).filter(word -> !word.isEmpty())
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1)).collect(Collectors.joining(" "));
    }
}

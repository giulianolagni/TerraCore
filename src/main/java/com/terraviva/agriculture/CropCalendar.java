package com.terraviva.agriculture;

import com.terraviva.TerraViva;
import com.terraviva.season.Season;
import com.terraviva.season.SeasonState;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Estações férteis de cada planta, definidas pelas tags de bloco {@code terraviva:crops/<estação>}.
 *
 * <p>Uma planta pode estar em várias tags. A que não está em nenhuma, como a de outro mod sem suporte, cresce o ano todo.
 */
public final class CropCalendar {
    /** Plantas que o módulo de agricultura controla. Todo {@link CropBlock} também conta, mesmo fora da tag. */
    public static final TagKey<Block> CROPS = tag("crops");
    /** Plantas que atravessam a geada. */
    public static final TagKey<Block> FROST_HARDY = tag("crops/frost_hardy");

    private static final Map<Season, TagKey<Block>> FERTILE = new EnumMap<>(Season.class);

    static {
        for (Season season : Season.values()) {
            FERTILE.put(season, tag("crops/" + season.name().toLowerCase(Locale.ROOT)));
        }
    }

    private CropCalendar() {
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, TerraViva.id(path));
    }

    public static TagKey<Block> fertileIn(Season season) {
        return FERTILE.get(season);
    }

    public static boolean isCrop(BlockState state) {
        return state.is(CROPS) || state.getBlock() instanceof CropBlock;
    }

    /** Estações férteis da planta. Vazio significa o ano todo. */
    public static Set<Season> seasonsOf(BlockState state) {
        Set<Season> seasons = EnumSet.noneOf(Season.class);
        FERTILE.forEach((season, tag) -> {
            if (state.is(tag)) {
                seasons.add(season);
            }
        });
        return Collections.unmodifiableSet(seasons);
    }

    /** Se a planta cresce normalmente agora. Onde não há estações, sempre cresce. */
    public static boolean isInSeason(BlockState state, SeasonState season) {
        return !season.active() || state.is(FERTILE.get(season.phase().season())) || seasonsOf(state).isEmpty();
    }
}

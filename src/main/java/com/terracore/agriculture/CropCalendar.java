package com.terracore.agriculture;

import com.terracore.TerraCore;
import com.terracore.season.Season;
import com.terracore.season.SeasonState;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.jspecify.annotations.Nullable;

/**
 * Estações férteis de cada planta, definidas pelas tags de bloco {@code terracore:crops/<estação>}.
 *
 * <p>Uma planta pode estar em várias tags. A que não está em nenhuma, como a de outro mod sem suporte, cresce o ano todo.
 */
public final class CropCalendar {
    /** Plantas que o módulo de agricultura controla, com as das estações. Todo {@link CropBlock} também conta, mesmo fora da tag. */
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
        return TagKey.create(Registries.BLOCK, TerraCore.id(path));
    }

    public static TagKey<Block> fertileIn(Season season) {
        return FERTILE.get(season);
    }

    public static boolean isCrop(BlockState state) {
        return state.is(CROPS) || state.getBlock() instanceof CropBlock;
    }

    /** Propriedade que guarda o crescimento da planta, se ela cresce em etapas. */
    private static @Nullable IntegerProperty ageProperty(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                return age;
            }
        }
        return null;
    }

    /** A planta pronta para colher, ou o mesmo estado se ela não cresce em etapas. */
    public static BlockState mature(BlockState state) {
        @Nullable IntegerProperty age = ageProperty(state);
        return age == null ? state : state.setValue(age, Collections.max(age.getPossibleValues()));
    }

    /** Quanto a planta já cresceu, de 0 a 1. As que não crescem em etapas não têm resposta. */
    public static OptionalDouble growth(BlockState state) {
        @Nullable IntegerProperty age = ageProperty(state);
        return age == null ? OptionalDouble.empty() : OptionalDouble.of((double) state.getValue(age) / Collections.max(age.getPossibleValues()));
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

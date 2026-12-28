package com.terraviva.agriculture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terraviva.season.Season;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.SeasonState;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Confere as tags do calendário com os datapacks carregados por um servidor. */
@ExtendWith(EphemeralTestServerProvider.class)
class CropCalendarTest {
    private static final int DAYS_PER_SEASON = 24;

    private static SeasonState middleOf(Season season) {
        return SeasonState.of(new SeasonDate((season.ordinal() * DAYS_PER_SEASON + DAYS_PER_SEASON / 2L) * SeasonDate.TICKS_PER_DAY, DAYS_PER_SEASON), 1);
    }

    private static Set<Season> seasonsOf(Block block) {
        return CropCalendar.seasonsOf(block.defaultBlockState());
    }

    @Test
    void everyVanillaFarmCropHasASeasonAndADemand(MinecraftServer server) {
        List<Block> crops = BuiltInRegistries.BLOCK.stream().filter(block -> block.defaultBlockState().is(BlockTags.CROPS)).toList();
        assertTrue(crops.size() >= 8, crops.toString());
        for (Block crop : crops) {
            assertTrue(CropCalendar.isCrop(crop.defaultBlockState()), crop.toString());
            assertFalse(seasonsOf(crop).isEmpty(), crop + " não tem estação");
            assertTrue(seasonsOf(crop).size() < Season.values().length, crop + " cresce o ano todo");
            assertTrue(crop.builtInRegistryHolder().getData(Soils.DEMAND) != null, crop + " não consome o solo");
        }
    }

    @Test
    void calendarFollowsTheTags(MinecraftServer server) {
        assertEquals(EnumSet.of(Season.SPRING, Season.SUMMER), seasonsOf(Blocks.WHEAT));
        assertEquals(EnumSet.of(Season.SPRING, Season.AUTUMN), seasonsOf(Blocks.CARROTS));
        assertEquals(seasonsOf(Blocks.MELON_STEM), seasonsOf(Blocks.ATTACHED_MELON_STEM));
        for (Season season : Season.values()) {
            SeasonState now = middleOf(season);
            assertTrue(now.is(season));
            assertEquals(season == Season.SPRING || season == Season.SUMMER, CropCalendar.isInSeason(Blocks.WHEAT.defaultBlockState(), now), season.name());
            assertTrue(CropCalendar.isInSeason(Blocks.NETHER_WART.defaultBlockState(), now), "o fungo não tem estação");
        }
        assertTrue(CropCalendar.isInSeason(Blocks.WHEAT.defaultBlockState(), SeasonState.INACTIVE), "sem estações tudo cresce");
    }

    @Test
    void greenhouseGlazingLetsTheSunIn(MinecraftServer server) {
        assertTrue(Blocks.GLASS.defaultBlockState().is(Greenhouses.GLAZING));
        assertTrue(Blocks.GLASS_PANE.defaultBlockState().is(Greenhouses.GLAZING));
        assertFalse(Blocks.TINTED_GLASS.defaultBlockState().is(Greenhouses.GLAZING));
        assertFalse(Blocks.STONE.defaultBlockState().is(Greenhouses.GLAZING));
    }
}

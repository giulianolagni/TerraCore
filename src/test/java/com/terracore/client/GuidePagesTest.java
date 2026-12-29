package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.terracore.TerraCore;
import com.terracore.guide.GuideCategory;
import com.terracore.guide.GuideRecipe;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Precisa do servidor porque os componentes dos itens só existem com os dados carregados. */
@ExtendWith(EphemeralTestServerProvider.class)
class GuidePagesTest {
    private static List<ItemStackTemplate> options(Item... items) {
        return Stream.of(items).map(item -> ItemStackTemplate.fromNonEmptyStack(new ItemStack(item))).toList();
    }

    private static GuideRecipe recipe(GuideCategory category, int width, int height, int inputs) {
        return new GuideRecipe(TerraCore.id("test"), category, width, height, IntStream.range(0, inputs).mapToObj(input -> options(Items.STICK)).toList(),
                List.of(options(Items.STONE)), 0, 0, false, List.of());
    }

    @Test
    void shapedRecipesKeepTheirShape(MinecraftServer server) {
        GuideRecipe door = recipe(GuideCategory.CRAFTING, 2, 3, 6);
        assertEquals(List.of(0, 1, 3, 4, 6, 7), IntStream.range(0, 6).map(input -> GuidePages.cell(door, input)).boxed().toList());
        assertEquals(3, GuidePages.rows(door));
        GuideRecipe shapeless = recipe(GuideCategory.CRAFTING, 0, 0, 4);
        assertEquals(List.of(0, 1, 2, 3), IntStream.range(0, 4).map(input -> GuidePages.cell(shapeless, input)).boxed().toList());
    }

    @Test
    void stationsUseOnlyTheRowsTheyNeed(MinecraftServer server) {
        assertEquals(1, GuidePages.rows(recipe(GuideCategory.SMELTING, 0, 0, 1)));
        assertEquals(1, GuidePages.columns(recipe(GuideCategory.SMELTING, 0, 0, 1)));
        assertEquals(2, GuidePages.rows(recipe(GuideCategory.IRON_POT, 0, 0, 5)));
    }

    @Test
    void everyRecipeGetsAPage(MinecraftServer server) {
        assertEquals(List.of(), GuidePages.paginate(List.of(), 100));
        assertEquals(List.of(List.of(0, 1), List.of(2)), GuidePages.paginate(List.of(50, 50, 10), 100));
        assertEquals(List.of(List.of(0), List.of(1), List.of(2)), GuidePages.paginate(List.of(10, 500, 10), 100), "a mais alta que a página fica sozinha");
    }

    @Test
    void consultedItemStaysStillWhileTheOthersCycle(MinecraftServer server) {
        List<ItemStackTemplate> planks = options(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS);
        List<ItemStackTemplate> pair = options(Items.STONE, Items.DIRT);
        for (long millis : new long[] {0, 999, 1000, 2500, 7000}) {
            GuidePages.Shown focused = new GuidePages.Shown(planks, 2, millis);
            assertEquals(2, focused.in(planks));
            assertEquals((int) (millis / 1000 % 2), focused.in(pair));
            assertEquals((int) (millis / 1000 % 3), new GuidePages.Shown(null, 0, millis).in(planks));
        }
    }
}

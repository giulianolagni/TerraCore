package com.terracore.guide;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.TerraCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** O caminho do índice até o cliente. O conteúdo dele é verificado nos GameTests, que têm um mundo. */
@ExtendWith(EphemeralTestServerProvider.class)
class GuideCodecTest {
    private static Stream<ItemStack> planks() {
        return Stream.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS).map(ItemStack::new);
    }

    private static GuideRecipe slab(int number) {
        return GuideRecipe.of(TerraCore.id("slab/" + number), GuideCategory.CRAFTING).shape(3, 1).input(planks()).input(planks()).input(planks())
                .output(new ItemStack(Items.OAK_SLAB, 6)).transferable(true).build();
    }

    private static GuideRecipe roast() {
        return GuideRecipe.of(TerraCore.id("roast"), GuideCategory.SMELTING).input(new ItemStack(Items.BEEF)).input(Stream.empty())
                .output(new ItemStack(Items.COOKED_BEEF)).ticks(200).experience(0.35F).note(Component.translatable("terracore.guide.note.salting", 8)).build();
    }

    @Test
    void bytesRestoreTheSameRecipes(MinecraftServer server) {
        List<GuideRecipe> recipes = List.of(slab(0), roast());
        List<GuideRecipe> decoded = GuideCodec.decode(server.registryAccess(), GuideCodec.encode(server.registryAccess(), recipes));
        assertEquals(recipes, decoded);
        assertEquals(1, decoded.get(1).ingredients().size(), "um espaço vazio não é ingrediente");
    }

    /** Cem receitas com as mesmas tábuas escrevem a lista uma vez só. */
    @Test
    void repeatedAlternativesAreWrittenOnce(MinecraftServer server) {
        RegistryAccess registries = server.registryAccess();
        List<GuideRecipe> many = new ArrayList<>();
        for (int number = 100; number < 200; number++) {
            many.add(slab(number));
        }
        int one = GuideCodec.encode(registries, many.subList(0, 1)).length;
        int growth = (GuideCodec.encode(registries, many).length - one) / 99;
        assertTrue(growth < 45, growth + " bytes por receita");
    }

    @Test
    void partsAreJoinedInOrder(MinecraftServer server) {
        RegistryAccess registries = server.registryAccess();
        List<GuideRecipe> recipes = List.of(slab(0), roast());
        byte[] bytes = GuideCodec.encode(registries, recipes);
        List<RecipeIndexPayload> parts = RecipeIndexPayload.split(bytes, 20);
        assertTrue(parts.size() > 2);
        GuideReceiver receiver = new GuideReceiver();
        // Um envio interrompido não estraga o seguinte.
        assertEquals(Optional.empty(), receiver.accept(parts.get(0), registries));
        assertEquals(Optional.empty(), receiver.accept(parts.get(2), registries), "um pedaço fora de ordem é ignorado");
        Optional<GuideIndex> index = Optional.empty();
        for (RecipeIndexPayload part : parts) {
            assertTrue(index.isEmpty(), "terminou antes da hora");
            index = receiver.accept(part, registries);
        }
        assertEquals(recipes, index.orElseThrow().recipes());
    }

    @Test
    void bytesAreSplitWithoutLoss() {
        assertEquals(1, RecipeIndexPayload.split(new byte[0], 100).size(), "um índice vazio também precisa chegar");
        assertEquals(List.of(100, 100, 50), RecipeIndexPayload.split(new byte[250], 100).stream().map(part -> part.data().length).toList());
        assertArrayEquals(new byte[] {4, 5}, RecipeIndexPayload.split(new byte[] {1, 2, 3, 4, 5}, 3).get(1).data());
    }

    @Test
    void indexFindsRecipesUsesAndStations(MinecraftServer server) {
        GuideRecipe slab = slab(0);
        GuideRecipe roast = roast();
        GuideIndex index = new GuideIndex(List.of(slab, roast));
        assertEquals(Map.of(GuideCategory.CRAFTING, List.of(slab)), index.recipesFor(Items.OAK_SLAB));
        assertEquals(Map.of(GuideCategory.CRAFTING, List.of(slab)), index.usesOf(Items.SPRUCE_PLANKS));
        assertEquals(Map.of(GuideCategory.SMELTING, List.of(roast)), index.usesOf(Items.FURNACE), "a fornalha mostra tudo o que se faz nela");
        assertEquals(Map.of(), index.usesOf(Items.SMOKER), "sem páginas, sem aba");
        assertEquals(Map.of(), index.recipesFor(Items.BEDROCK));
    }

    @Test
    void gridSizeDecidesWhatFits(MinecraftServer server) {
        assertTrue(slab(0).fits(3, 3) && !slab(0).fits(2, 2), "três de largura não cabem na grade do inventário");
        GuideRecipe loose = GuideRecipe.of(TerraCore.id("loose"), GuideCategory.CRAFTING).input(planks()).input(planks()).input(planks()).input(planks())
                .output(new ItemStack(Items.STICK)).build();
        assertTrue(loose.fits(2, 2));
    }
}

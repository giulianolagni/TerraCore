package com.terracore.gametest;

import com.terracore.config.ServerConfig;
import com.terracore.core.CryogenicCore;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.KitchenContent;
import com.terracore.forge.ForgeContent;
import com.terracore.forge.Sharpness;
import com.terracore.forge.Tempering;
import com.terracore.guide.CheatItemPayload;
import com.terracore.guide.GuideBuilder;
import com.terracore.guide.GuideCategory;
import com.terracore.guide.GuideIndex;
import com.terracore.guide.GuideReceiver;
import com.terracore.guide.GuideRecipe;
import com.terracore.guide.RecipeIndexPayload;
import com.terracore.guide.TransferRecipePayload;
import com.terracore.health.HealthContent;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Guia de receitas: o índice que o servidor monta e envia, o preenchimento da bancada e o modo de pegar itens. */
@ForEachTest(idPrefix = "guide_", groups = "guide")
public final class GuideGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos TABLE = new BlockPos(4, 1, 4);
    private static final BlockPos BESIDE = new BlockPos(4, 1, 2);
    private static final Identifier PICKAXE = Identifier.withDefaultNamespace("wooden_pickaxe");

    private GuideGameTests() {
    }

    private static GuideIndex index(ExtendedGameTestHelper helper) {
        return new GuideIndex(GuideBuilder.build(helper.getLevel().getServer().overworld()));
    }

    private static GuideRecipe only(ExtendedGameTestHelper helper, Map<GuideCategory, List<GuideRecipe>> groups, GuideCategory category) {
        List<GuideRecipe> recipes = groups.getOrDefault(category, List.of());
        helper.assertValueEqual(recipes.size(), 1, "páginas em " + category);
        return recipes.getFirst();
    }

    private static Set<Item> items(List<List<ItemStackTemplate>> slots) {
        return slots.stream().flatMap(List::stream).map(option -> option.item().value()).collect(Collectors.toSet());
    }

    private static ItemStack result(GuideRecipe recipe) {
        return recipe.outputs().getFirst().getFirst().create();
    }

    private static List<String> notes(GuideRecipe recipe) {
        return recipe.notes().stream().map(note -> ((TranslatableContents) note.getContents()).getKey()).toList();
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Todas as abas têm páginas completas, e cada bancada ou máquina lista tudo o que é feito nela")
    static void everyTabHasPages(DynamicTest test) {
        test.onGameTest(helper -> {
            GuideIndex index = index(helper);
            helper.assertValueEqual(index.recipes().stream().map(GuideRecipe::category).collect(Collectors.toSet()), EnumSet.allOf(GuideCategory.class), "abas");
            for (GuideRecipe recipe : index.recipes()) {
                helper.assertFalse(recipe.ingredients().isEmpty(), recipe.id() + " sem ingredientes");
                helper.assertTrue(recipe.category() == GuideCategory.ICEBOX || !recipe.outputs().isEmpty(), recipe.id() + " sem resultado");
                helper.assertTrue(recipe.width() == 0 || recipe.inputs().size() == recipe.width() * recipe.height(), recipe.id() + " com desenho incompleto");
            }
            for (GuideCategory category : GuideCategory.values()) {
                List<GuideRecipe> all = index.recipes().stream().filter(recipe -> recipe.category() == category).toList();
                category.stations().forEach(station -> helper.assertValueEqual(index.usesOf(station).get(category), all, category + " em " + station));
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "As receitas do jogo aparecem pelo resultado e pelos ingredientes, com as tags já trocadas pelos itens")
    static void vanillaRecipes(DynamicTest test) {
        test.onGameTest(helper -> {
            GuideIndex index = index(helper);
            GuideRecipe table = only(helper, index.recipesFor(Items.CRAFTING_TABLE), GuideCategory.CRAFTING);
            helper.assertTrue(table.transferable() && table.fits(2, 2), "a bancada cabe na grade do inventário");
            helper.assertTrue(items(table.inputs()).contains(Items.BIRCH_PLANKS), "a tag não virou a lista de tábuas");
            helper.assertTrue(index.usesOf(Items.BIRCH_PLANKS).get(GuideCategory.CRAFTING).contains(table), "a tábua não leva à bancada");
            GuideRecipe chest = only(helper, index.recipesFor(Items.CHEST), GuideCategory.CRAFTING);
            helper.assertValueEqual(chest.ingredients().size(), 8, "tábuas do baú");
            helper.assertTrue(chest.fits(3, 3) && !chest.fits(2, 2), "tamanho do baú");
            helper.assertTrue(index.recipesFor(Items.IRON_INGOT).keySet().containsAll(Set.of(GuideCategory.CRAFTING, GuideCategory.SMELTING, GuideCategory.BLASTING)), "ferro");
            helper.assertTrue(index.recipesFor(Items.COOKED_BEEF).keySet().containsAll(Set.of(GuideCategory.SMELTING, GuideCategory.SMOKING, GuideCategory.CAMPFIRE)), "bife");
            helper.assertTrue(index.usesOf(Items.STONE).containsKey(GuideCategory.STONECUTTING), "cortador de pedras");
            helper.assertTrue(index.recipesFor(Items.NETHERITE_SWORD).containsKey(GuideCategory.SMITHING), "bancada de ferraria");
            helper.assertTrue(index.recipesFor(Items.BEDROCK).isEmpty(), "rocha matriz não se fabrica");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "As mecânicas do mod viram páginas: salga, defumação, gelo, panela, fermentação, fio, têmpera e o calendário agrícola")
    static void modMechanics(DynamicTest test) {
        test.onGameTest(helper -> {
            GuideIndex index = index(helper);
            GuideRecipe salted = only(helper, index.usesOf(Items.BEEF), GuideCategory.SALTING);
            helper.assertTrue(items(salted.inputs()).contains(FoodContent.SALT.get()) && FoodStacks.preservation(result(salted)).salted(), "salga");
            ItemStack smoked = result(only(helper, index.usesOf(Items.PORKCHOP), GuideCategory.IMPROVED_SMOKER));
            helper.assertTrue(smoked.is(Items.COOKED_PORKCHOP) && FoodStacks.preservation(smoked).smoked(), "defumação: " + smoked);
            helper.assertTrue(index.usesOf(CryogenicCore.ITEM.get()).containsKey(GuideCategory.ICEBOX), "núcleo criogênico");
            helper.assertTrue(items(only(helper, index.usesOf(Items.BLUE_ICE), GuideCategory.ICEBOX).inputs()).contains(FoodContent.ICEBOX_ITEM.get()), "gelo");

            GuideRecipe stew = only(helper, index.recipesFor(KitchenContent.HEARTY_STEW.get()), GuideCategory.IRON_POT);
            helper.assertTrue(items(stew.inputs()).contains(Items.BOWL) && stew.ticks() > 0, "ensopado");
            helper.assertValueEqual(notes(stew), List.of("terracore.guide.note.needs_fire"), "aviso do ensopado");
            helper.assertValueEqual(notes(only(helper, index.recipesFor(KitchenContent.ICED_BERRY_JUICE.get()), GuideCategory.IRON_POT)),
                    List.of("terracore.guide.note.away_from_fire"), "aviso do suco");
            helper.assertTrue(index.recipesFor(KitchenContent.CIDER.get()).containsKey(GuideCategory.FERMENTATION), "sidra");

            ItemStack sharp = result(only(helper, index.usesOf(Items.IRON_SWORD), GuideCategory.SHARPENING));
            helper.assertTrue(Sharpness.remaining(sharp) == 1, "fio: " + Sharpness.remaining(sharp));
            helper.assertValueEqual(index.usesOf(Items.IRON_SWORD).get(GuideCategory.TEMPERING).stream().map(page -> result(page).get(ForgeContent.TEMPERING.get()))
                    .collect(Collectors.toSet()), Set.of(Tempering.values()), "têmperas");

            GuideRecipe wheat = only(helper, index.recipesFor(Items.WHEAT), GuideCategory.CALENDAR);
            helper.assertValueEqual(items(wheat.inputs()), Set.of(Items.WHEAT_SEEDS), "semente do trigo");
            helper.assertValueEqual(items(wheat.outputs()), Set.of(Items.WHEAT), "colheita do trigo");
            helper.assertTrue(notes(wheat).contains("terracore.tooltip.crop.seasons"), "época do trigo: " + notes(wheat));
            helper.assertValueEqual(items(only(helper, index.usesOf(Items.PUMPKIN_SEEDS), GuideCategory.CALENDAR).outputs()), Set.of(Items.PUMPKIN), "fruto do caule");
            helper.assertTrue(items(only(helper, index.usesOf(Items.POTATO), GuideCategory.CALENDAR).outputs()).contains(Items.POTATO), "batata");

            Set<Item> special = index.recipes().stream().filter(recipe -> recipe.category() == GuideCategory.CRAFTING && !recipe.transferable())
                    .flatMap(recipe -> items(recipe.outputs()).stream()).collect(Collectors.toSet());
            helper.assertTrue(special.containsAll(Set.of(Items.LEATHER_CHESTPLATE, HealthContent.LEATHER_CANTEEN.get())), "faltam o forro ou o filtro");
            helper.succeed();
        });
    }

    private static Optional<GuideIndex> received(ExtendedGameTestHelper helper, GameTestPlayer player) {
        GuideReceiver receiver = new GuideReceiver();
        return player.getOutboundPayloads(RecipeIndexPayload.class).toList().stream()
                .map(part -> receiver.accept(part, helper.getLevel().registryAccess())).flatMap(Optional::stream).reduce((first, last) -> last);
    }

    @GameTest(batch = "guide_sync")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Quem entra recebe o índice inteiro, e um /reload envia outro a todos, sem as páginas de um módulo desligado")
    static void indexReachesTheClient(DynamicTest test) {
        test.onGameTest(helper -> {
            var players = helper.getLevel().getServer().getPlayerList();
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        GuideIndex index = received(helper, player).orElse(GuideIndex.EMPTY);
                        helper.assertValueEqual(index.recipes().size(), index(helper).recipes().size(), "páginas recebidas ao entrar");
                        helper.assertTrue(only(helper, index.recipesFor(Items.CHEST), GuideCategory.CRAFTING).transferable(), "baú");
                        helper.assertTrue(index.usesOf(Items.BEEF).containsKey(GuideCategory.SALTING), "sem a salga");
                        long bytes = player.getOutboundPayloads(RecipeIndexPayload.class).mapToLong(part -> part.data().length).sum();
                        helper.assertTrue(bytes < 1024 * 1024, "índice grande demais: " + bytes);
                        player.clearOutboundPackets();
                        ServerConfig.INSTANCE.food.enabled.set(false);
                        try {
                            players.reloadResources();
                        } finally {
                            ServerConfig.INSTANCE.food.enabled.set(true);
                        }
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        GuideIndex index = received(helper, player).orElse(GuideIndex.EMPTY);
                        helper.assertTrue(index.recipesFor(Items.CHEST).containsKey(GuideCategory.CRAFTING), "nada chegou depois do reload");
                        helper.assertFalse(index.usesOf(Items.BEEF).containsKey(GuideCategory.SALTING), "a salga continuou com o módulo desligado");
                        player.clearOutboundPackets();
                        players.reloadResources();
                    })
                    .thenIdle(2)
                    .thenExecute(() -> helper.assertTrue(received(helper, player).orElse(GuideIndex.EMPTY).usesOf(Items.BEEF).containsKey(GuideCategory.SALTING),
                            "a salga não voltou"))
                    .thenSucceed();
        });
    }

    /** Entrega o pacote como se viesse da rede. */
    private static void send(GameTestPlayer player, CustomPacketPayload payload) {
        player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(payload));
    }

    private static AbstractCraftingMenu openTable(ExtendedGameTestHelper helper, GameTestPlayer player) {
        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        player.openMenu(helper.getBlockState(TABLE).getMenuProvider(helper.getLevel(), helper.absolutePos(TABLE)));
        helper.assertTrue(player.containerMenu instanceof AbstractCraftingMenu && player.containerMenu != player.inventoryMenu, "a bancada não abriu");
        return (AbstractCraftingMenu) player.containerMenu;
    }

    private static List<Integer> grid(AbstractCraftingMenu menu, Item... expected) {
        List<Slot> slots = menu.getInputGridSlots();
        return IntStream.range(0, slots.size()).map(slot -> {
            ItemStack stack = slots.get(slot).getItem();
            return stack.isEmpty() ? expected[slot] == Items.AIR ? 0 : -1 : stack.is(expected[slot]) ? stack.getCount() : -1;
        }).boxed().toList();
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O botão + põe na bancada um item por espaço, e com Shift divide as pilhas inteiras, sem criar nem perder itens")
    static void transferFillsTheTable(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            player.getInventory().setItem(0, new ItemStack(Items.OAK_PLANKS, 64));
            player.getInventory().setItem(20, new ItemStack(Items.STICK, 50));
            AbstractCraftingMenu menu = openTable(helper, player);
            Item[] shape = {Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.AIR, Items.STICK, Items.AIR, Items.AIR, Items.STICK, Items.AIR};

            send(player, new TransferRecipePayload(menu.containerId, PICKAXE, false));
            helper.assertValueEqual(grid(menu, shape), List.of(1, 1, 1, 0, 1, 0, 0, 1, 0), "um de cada");
            helper.assertTrue(menu.getResultSlot().getItem().is(Items.WOODEN_PICKAXE), "resultado: " + menu.getResultSlot().getItem());

            send(player, new TransferRecipePayload(menu.containerId, PICKAXE, true));
            helper.assertValueEqual(grid(menu, shape), List.of(21, 21, 21, 0, 21, 0, 0, 21, 0), "o máximo de cada");
            helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 1, "tábuas que sobraram");
            helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 8, "gravetos que sobraram");

            // Outra receita troca o que está na bancada, e o que estava nela volta ao inventário.
            send(player, new TransferRecipePayload(menu.containerId, Identifier.withDefaultNamespace("crafting_table"), false));
            helper.assertTrue(menu.getResultSlot().getItem().is(Items.CRAFTING_TABLE), "resultado: " + menu.getResultSlot().getItem());
            helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 60, "tábuas depois da troca");
            helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 50, "gravetos depois da troca");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Pedidos sem os ingredientes, para outra janela, grandes demais, inexistentes ou de longe não mexem em nada")
    static void invalidTransfersAreIgnored(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            player.getInventory().setItem(0, new ItemStack(Items.OAK_PLANKS, 12));
            int inventoryId = player.inventoryMenu.containerId;
            send(player, new TransferRecipePayload(inventoryId, Identifier.withDefaultNamespace("chest"), false));
            helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 12, "o baú não cabe na grade do inventário");
            send(player, new TransferRecipePayload(inventoryId, Identifier.withDefaultNamespace("crafting_table"), false));
            helper.assertTrue(player.inventoryMenu.getResultSlot().getItem().is(Items.CRAFTING_TABLE), "a grade do inventário não foi preenchida");

            AbstractCraftingMenu menu = openTable(helper, player);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.OAK_PLANKS, 12));
            menu.getInputGridSlots().getFirst().set(new ItemStack(Items.DIRT, 3));
            for (TransferRecipePayload request : List.of(
                    new TransferRecipePayload(menu.containerId, PICKAXE, true),
                    new TransferRecipePayload(menu.containerId + 1, Identifier.withDefaultNamespace("chest"), false),
                    new TransferRecipePayload(menu.containerId, Identifier.withDefaultNamespace("no_such_recipe"), false),
                    new TransferRecipePayload(menu.containerId, Identifier.withDefaultNamespace("iron_ingot_from_smelting_iron_ore"), false))) {
                send(player, request);
                helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 12, "tábuas depois de " + request);
                helper.assertValueEqual(menu.getInputGridSlots().getFirst().getItem().getCount(), 3, "a bancada mudou com " + request);
            }
            player.setPos(player.getX() + 40, player.getY(), player.getZ());
            send(player, new TransferRecipePayload(menu.containerId, Identifier.withDefaultNamespace("chest"), false));
            helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 12, "tábuas usadas de longe");
            helper.succeed();
        });
    }

    @GameTest(batch = "guide_cheat")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Pegar itens da lista vem desligado, e ligado só vale no criativo ou para operadores")
    static void cheatModeNeedsPermission(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer creative = helper.makeTickingMockServerPlayerInLevel(GameType.CREATIVE);
            GameTestPlayer survival = TestPlayers.survivalAt(helper, BESIDE);
            CheatItemPayload stack = new CheatItemPayload(new ItemStack(Items.DIAMOND).typeHolder(), true);
            CheatItemPayload single = new CheatItemPayload(new ItemStack(Items.DIAMOND).typeHolder(), false);
            helper.assertFalse(ServerConfig.INSTANCE.server.recipeGuideCheatMode.getDefault(), "deve vir desligado");
            send(creative, stack);
            helper.assertValueEqual(creative.getInventory().countItem(Items.DIAMOND), 0, "entregou com a opção desligada");
            DisasterGameTests.setUntilEnd(helper, ServerConfig.INSTANCE.server.recipeGuideCheatMode, true);
            send(survival, stack);
            helper.assertValueEqual(survival.getInventory().countItem(Items.DIAMOND), 0, "entregou a quem não pode");
            send(creative, stack);
            helper.assertValueEqual(creative.getInventory().countItem(Items.DIAMOND), 64, "pilha no criativo");
            send(creative, single);
            helper.assertValueEqual(creative.getInventory().countItem(Items.DIAMOND), 65, "unidade no criativo");
            helper.succeed();
        });
    }
}

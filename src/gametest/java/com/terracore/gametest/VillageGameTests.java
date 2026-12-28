package com.terracore.gametest;

import static com.terracore.gametest.DisasterGameTests.floor;
import static com.terracore.gametest.DisasterGameTests.restoreWorldAtEnd;
import static com.terracore.gametest.DisasterGameTests.server;
import static com.terracore.gametest.DisasterGameTests.setClock;
import static com.terracore.gametest.DisasterGameTests.setUntilEnd;
import static com.terracore.gametest.EcologyGameTests.spawn;

import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.disaster.DisasterType;
import com.terracore.disaster.Disasters;
import com.terracore.engineering.EngineeringContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.FoodTags;
import com.terracore.season.SeasonPhase;
import com.terracore.season.Seasons;
import com.terracore.village.SeasonalTrades;
import com.terracore.village.WeatherShelter;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Aldeões nos desastres, trocas da estação e desconto da praça aquecida. Todos mudam o mundo e rodam em lotes próprios. */
@ForEachTest(idPrefix = "village_", groups = "village")
public final class VillageGameTests {
    private static final String SIZE = "9x5x9";
    private static final long NOON = 6000;
    private static final long NIGHT = 18000;
    private static final int VANILLA_PRICE = 10;

    private VillageGameTests() {
    }

    private static Villager villager(ExtendedGameTestHelper helper, BlockPos pos, ResourceKey<VillagerProfession> profession) {
        Villager villager = spawn(helper, EntityTypes.VILLAGER, pos, EntitySpawnReason.MOB_SUMMONED);
        Holder<VillagerProfession> holder = helper.getLevel().registryAccess().getOrThrow(profession);
        villager.setVillagerData(villager.getVillagerData().withProfession(holder));
        // Sem experiência nem local de trabalho, o jogo tiraria a profissão.
        villager.setVillagerXp(1);
        return villager;
    }

    private static void assertSheltering(ExtendedGameTestHelper helper, Villager villager, boolean sheltering) {
        helper.assertValueEqual(villager.getBrain().isActive(WeatherShelter.TAKE_SHELTER.get()), sheltering, "aldeão na atividade de abrigo");
    }

    private static void assertCovered(ExtendedGameTestHelper helper, Villager villager) {
        assertSheltering(helper, villager, true);
        helper.assertFalse(Climate.isUnderOpenSky(helper.getLevel(), villager.blockPosition()), "o aldeão está ao relento");
    }

    private static void roof(ExtendedGameTestHelper helper) {
        BlockPos.betweenClosed(6, 4, 0, 8, 4, 8).forEach(pos -> helper.setBlock(pos, Blocks.OAK_PLANKS));
    }

    private static void trigger(ExtendedGameTestHelper helper, DisasterType type) {
        Disasters.trigger(server(helper), type);
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200, batch = "village_blizzard")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Na nevasca o aldeão vai para debaixo do telhado, fica lá e retoma a rotina quando ela passa")
    static void blizzardShelter(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            floor(helper, Blocks.STONE);
            roof(helper);
            setClock(server(helper), NOON);
            Villager villager = villager(helper, new BlockPos(1, 1, 4), VillagerProfession.NONE);
            var sequence = helper.startSequence()
                    .thenIdle(60)
                    .thenExecute(() -> {
                        assertSheltering(helper, villager, false);
                        trigger(helper, DisasterType.BLIZZARD);
                    })
                    .thenWaitUntil(() -> assertCovered(helper, villager));
            for (int check = 0; check < 40; check++) {
                sequence.thenIdle(10).thenExecute(() -> assertCovered(helper, villager));
            }
            sequence.thenExecute(() -> Disasters.stop(server(helper)))
                    .thenWaitUntil(() -> assertSheltering(helper, villager, false))
                    .thenIdle(60)
                    .thenExecute(() -> assertSheltering(helper, villager, false))
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200, batch = "village_dangers")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O vendaval e a onda de calor, só de dia, abrigam os aldeões; a monção e a config desligada, não")
    static void dangers(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            var enabled = ServerConfig.INSTANCE.village.disasterShelterEnabled;
            setUntilEnd(helper, enabled, true);
            floor(helper, Blocks.STONE);
            roof(helper);
            setClock(server(helper), NOON);
            Villager villager = villager(helper, new BlockPos(1, 1, 4), VillagerProfession.NONE);
            helper.startSequence()
                    .thenExecute(() -> trigger(helper, DisasterType.MONSOON))
                    .thenIdle(80)
                    .thenExecute(() -> {
                        assertSheltering(helper, villager, false);
                        trigger(helper, DisasterType.GALE);
                    })
                    .thenWaitUntil(() -> assertCovered(helper, villager))
                    .thenExecute(() -> enabled.set(false))
                    .thenWaitUntil(() -> assertSheltering(helper, villager, false))
                    .thenExecute(() -> {
                        enabled.set(true);
                        trigger(helper, DisasterType.HEAT_WAVE);
                    })
                    .thenWaitUntil(() -> assertCovered(helper, villager))
                    .thenExecute(() -> setClock(server(helper), NIGHT))
                    .thenWaitUntil(() -> assertSheltering(helper, villager, false))
                    .thenIdle(60)
                    .thenExecute(() -> assertSheltering(helper, villager, false))
                    .thenSucceed();
        });
    }

    private static List<MerchantOffer> seasonal(Villager villager, List<MerchantOffer> vanilla) {
        return villager.getOffers().stream().filter(offer -> !vanilla.contains(offer)).toList();
    }

    /** Abre e fecha a tela de trocas, como um jogador. */
    private static void visit(ExtendedGameTestHelper helper, GameTestPlayer player, Villager villager) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.interactOn(villager, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(villager.getTradingPlayer() == player, "a tela de trocas não abriu");
        player.closeContainer();
    }

    @GameTest(batch = "village_trades")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O fazendeiro compra conservas no inverno e vende plantas raras na primavera, sem perder nem repetir trocas; os demais não mudam")
    static void seasonalTrades(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            var enabled = ServerConfig.INSTANCE.village.seasonalTradesEnabled;
            setUntilEnd(helper, enabled, true);
            floor(helper, Blocks.STONE);
            ServerLevel level = helper.getLevel();
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            Seasons.setPhase(server(helper), SeasonPhase.MID_SUMMER);
            Villager farmer = villager(helper, new BlockPos(4, 1, 4), VillagerProfession.FARMER);
            Villager mason = villager(helper, new BlockPos(6, 1, 6), VillagerProfession.MASON);
            List<MerchantOffer> vanilla = List.copyOf(farmer.getOffers());
            int masonOffers = mason.getOffers().size();
            helper.assertFalse(vanilla.isEmpty(), "o fazendeiro não tem as trocas do jogo");
            visit(helper, player, farmer);
            helper.assertValueEqual(farmer.getOffers().size(), vanilla.size(), "trocas no verão");

            Seasons.setPhase(server(helper), SeasonPhase.MID_WINTER);
            visit(helper, player, farmer);
            visit(helper, player, farmer);
            visit(helper, player, mason);
            helper.assertValueEqual(mason.getOffers().size(), masonOffers, "trocas do pedreiro");
            helper.assertTrue(farmer.getOffers().containsAll(vanilla), "o inverno tirou trocas do jogo");
            List<MerchantOffer> winter = seasonal(farmer, vanilla);
            helper.assertValueEqual(winter.size(), 3, "trocas de inverno");
            for (MerchantOffer offer : winter) {
                helper.assertTrue(offer.getResult().is(Items.EMERALD), "o inverno não paga em esmeraldas: " + offer.getResult());
                ItemStack plain = new ItemStack(offer.getItemCostA().item(), 64);
                if (plain.is(FoodTags.PRESERVES)) {
                    helper.assertTrue(offer.satisfiedBy(plain, ItemStack.EMPTY), "recusou a conserva: " + plain);
                    continue;
                }
                helper.assertFalse(offer.satisfiedBy(plain, ItemStack.EMPTY), "aceitou comida comum: " + plain);
                ItemStack preserved = offer.getBaseCostA();
                helper.assertTrue(preserved.has(FoodStacks.PRESERVATION.get()), "a comida pedida não é conservada: " + preserved);
                helper.assertTrue(offer.satisfiedBy(preserved, ItemStack.EMPTY), "recusou a comida conservada: " + preserved);
            }

            // Salvo e carregado, ele ainda sabe quais trocas são da estação.
            TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            farmer.saveWithoutId(saved);
            Villager loaded = villager(helper, new BlockPos(2, 1, 6), VillagerProfession.FARMER);
            loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
            SeasonalTrades.refresh(level, loaded);
            helper.assertValueEqual(loaded.getOffers().size(), vanilla.size() + 3, "trocas depois de carregar");

            Seasons.setPhase(server(helper), SeasonPhase.MID_SPRING);
            SeasonalTrades.refresh(level, loaded);
            visit(helper, player, farmer);
            for (Villager villager : List.of(farmer, loaded)) {
                List<MerchantOffer> selling = villager.getOffers().stream().filter(offer -> offer.getCostA().is(Items.EMERALD)
                        && offer.getMaxUses() == 4 && offer.getXp() == 5).toList();
                helper.assertValueEqual(villager.getOffers().size(), vanilla.size() + 3, "trocas na primavera");
                helper.assertValueEqual(selling.size(), 3, "plantas à venda na primavera");
            }
            helper.assertTrue(farmer.getOffers().containsAll(vanilla), "a primavera tirou trocas do jogo");

            enabled.set(false);
            visit(helper, player, farmer);
            helper.assertTrue(farmer.getOffers().equals(vanilla), "as trocas do jogo não voltaram sozinhas com a opção desligada");
            helper.succeed();
        });
    }

    /** Preço que o jogador vê ao abrir a tela. */
    private static int price(ExtendedGameTestHelper helper, GameTestPlayer player, Villager villager) {
        visit(helper, player, villager);
        return villager.getOffers().getFirst().getCostA().getCount();
    }

    private static Villager merchant(ExtendedGameTestHelper helper, BlockPos pos) {
        Villager villager = villager(helper, pos, VillagerProfession.LIBRARIAN);
        villager.setNoAi(true);
        villager.getOffers().clear();
        villager.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, VANILLA_PRICE), new ItemStack(Items.BOOK), 12, 1, 0.05F));
        return villager;
    }

    @GameTest(skyAccess = true, timeoutTicks = 2400, batch = "village_guardian")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No inverno, o radiador que aquece o sino faz os aldeões da bolha darem desconto; fora dela, sem sino ou no verão, não")
    static void winterGuardian(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            EngineeringGameTests.clearAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            floor(helper, Blocks.STONE);
            Seasons.setPhase(server(helper), SeasonPhase.MID_WINTER);
            BlockPos radiator = new BlockPos(1, 1, 1);
            BlockPos bell = new BlockPos(3, 1, 1);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(2, 1, 3));
            Villager inside = merchant(helper, new BlockPos(1, 1, 3));
            Villager outside = merchant(helper, new BlockPos(7, 1, 7));
            helper.setBlock(bell, Blocks.BELL);
            helper.assertValueEqual(price(helper, player, inside), VANILLA_PRICE, "preço sem radiador");
            helper.setBlock(radiator, EngineeringContent.RADIATOR.get());
            EngineeringGameTests.placeFueledBoiler(helper, player, new BlockPos(0, 1, 1));
            for (int i = 0; i < 3; i++) {
                EngineeringGameTests.radiator(helper, radiator).cycleRadius();
            }
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        EngineeringGameTests.assertHeating(helper, radiator, true);
                        helper.assertTrue(player.hasEffect(ModEffects.WINTER_GUARDIAN), "jogador sem o efeito na praça aquecida");
                    })
                    .thenExecute(() -> {
                        helper.assertValueEqual(price(helper, player, inside), 8, "preço dentro da bolha");
                        helper.assertValueEqual(price(helper, player, inside), 8, "o desconto se acumulou entre visitas");
                        helper.assertValueEqual(price(helper, player, outside), VANILLA_PRICE, "preço fora da bolha");
                        helper.setBlock(bell, Blocks.AIR);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertValueEqual(price(helper, player, inside), VANILLA_PRICE, "preço sem o sino");
                        helper.setBlock(bell, Blocks.BELL);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertValueEqual(price(helper, player, inside), 8, "preço com o sino de volta");
                        Seasons.setPhase(server(helper), SeasonPhase.MID_SUMMER);
                        helper.assertValueEqual(price(helper, player, inside), VANILLA_PRICE, "preço no verão");
                    })
                    .thenWaitUntil(() -> helper.assertFalse(player.hasEffect(ModEffects.WINTER_GUARDIAN), "o efeito continua no verão"))
                    .thenSucceed();
        });
    }
}

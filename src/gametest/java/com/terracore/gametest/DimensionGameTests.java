package com.terracore.gametest;

import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.core.CryogenicCore;
import com.terracore.core.HeatZones;
import com.terracore.core.ModEffects;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.Freshness;
import com.terracore.food.IceboxBlock;
import com.terracore.food.KitchenContent;
import com.terracore.food.SpoilageClock;
import com.terracore.health.HealthContent;
import com.terracore.health.WaterContent;
import com.terracore.shelter.ShelterState;
import com.terracore.thermal.BodyState;
import com.terracore.thermal.BodyTemperature;
import com.terracore.thermal.ClimateSuit;
import com.terracore.thermal.ClothingContent;
import com.terracore.thermal.ThermalStage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** O clima do Nether e do End, o que protege deles e o núcleo criogênico. */
@ForEachTest(idPrefix = "dimension_", groups = "dimension")
public final class DimensionGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    /** Um ponto qualquer, em chunk que o teste não carrega. */
    private static final BlockPos FAR = new BlockPos(1000, 70, 1000);

    private DimensionGameTests() {
    }

    private static ServerLevel dimension(ExtendedGameTestHelper helper, ResourceKey<Level> key) {
        ServerLevel level = helper.getLevel().getServer().getLevel(key);
        helper.assertTrue(level != null, "sem a dimensão " + key.identifier());
        return level;
    }

    private static double air(ExtendedGameTestHelper helper, ResourceKey<Level> key) {
        return Climate.airTemperature(dimension(helper, key), FAR);
    }

    private static ThermalStage stageAfterAnHour(GameTestPlayer player, double celsius) {
        ThermalGameTests.bodyAfterAnHour(player, celsius);
        return BodyTemperature.of(player).stage();
    }

    /** Passa os segundos um a um, como no jogo, e devolve a carga gasta. */
    private static int spend(GameTestPlayer player, double celsius, int seconds) {
        ItemStack suit = player.getItemBySlot(EquipmentSlot.CHEST);
        ClimateSuit.setCharge(suit, ClimateSuit.CAPACITY);
        BodyTemperature.set(player, BodyState.NORMAL);
        for (int second = 0; second < seconds; second++) {
            BodyTemperature.update(player, celsius, ShelterState.NONE, 0, 1);
        }
        return ClimateSuit.CAPACITY - ClimateSuit.charge(suit);
    }

    @GameTest(batch = "dimension_config")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O Nether é quente e o End é frio em qualquer lugar; a config muda, desloca e desliga cada um, sem afetar o outro")
    static void baseTemperatures(DynamicTest test) {
        test.onGameTest(helper -> {
            var climate = ServerConfig.INSTANCE.climate;
            ServerLevel nether = dimension(helper, Level.NETHER);
            ServerLevel end = dimension(helper, Level.END);
            double overworld = Climate.typicalTemperature(helper.getLevel(), helper.absolutePos(CENTER));
            try {
                for (BlockPos pos : List.of(FAR, FAR.atY(5), FAR.atY(200))) {
                    helper.assertValueEqual(Climate.airTemperature(nether, pos), climate.netherTemperature.getDefault(), "Nether em " + pos);
                    helper.assertValueEqual(Climate.airTemperature(end, pos), climate.endTemperature.getDefault(), "End em " + pos);
                }
                helper.assertValueEqual(Climate.typicalTemperature(end, FAR), climate.endTemperature.getDefault(), "End para os alimentos");
                helper.assertValueEqual(Climate.waterTemperature(end, FAR), climate.endTemperature.getDefault(), "água do End");
                helper.assertFalse(nether.hasChunk(FAR.getX() >> 4, FAR.getZ() >> 4), "a consulta carregou um chunk");

                climate.netherTemperature.set(42.0);
                climate.ambientTemperatureOffset.set(3.0);
                helper.assertValueEqual(air(helper, Level.NETHER), 45.0, "Nether com a config");
                climate.ambientTemperatureOffset.set(0.0);
                climate.netherClimateEnabled.set(false);
                // A temperatura dos biomas de lá, 36 °C, menos o que a altitude esfria.
                double biomeHeat = Climate.airTemperature(nether, FAR.atY(5));
                helper.assertTrue(biomeHeat > 30 && biomeHeat <= 36, "Nether sem o clima extremo: " + biomeHeat);
                helper.assertValueEqual(air(helper, Level.END), climate.endTemperature.getDefault(), "o End mudou com o Nether");
                climate.endClimateEnabled.set(false);
                helper.assertTrue(air(helper, Level.END) > 0, "End sem o clima extremo: " + air(helper, Level.END));
                helper.assertValueEqual(Climate.typicalTemperature(helper.getLevel(), helper.absolutePos(CENTER)), overworld, "Overworld");
            } finally {
                climate.netherTemperature.set(climate.netherTemperature.getDefault());
                climate.netherClimateEnabled.set(true);
                climate.endClimateEnabled.set(true);
                climate.ambientTemperatureOffset.set(0.0);
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No Nether, linho, suco gelado, cantil gelado ou o traje evitam a hipertermia; linho com suco e o traje dão conforto")
    static void netherProtection(DynamicTest test) {
        test.onGameTest(helper -> {
            double heat = air(helper, Level.NETHER);
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            helper.assertValueEqual(stageAfterAnHour(player, heat), ThermalStage.HYPERTHERMIA, "sem proteção");
            ThermalGameTests.dress(player, ClothingContent.FUR_SET);
            helper.assertValueEqual(stageAfterAnHour(player, heat), ThermalStage.HYPERTHERMIA, "com peles");
            ThermalGameTests.dress(player, ClothingContent.LINEN_SET);
            helper.assertValueEqual(stageAfterAnHour(player, heat), ThermalStage.FATIGUED, "com linho");
            EventHooks.onItemUseFinish(player, new ItemStack(KitchenContent.ICED_BERRY_JUICE.get()), 0, ItemStack.EMPTY);
            helper.assertValueEqual(stageAfterAnHour(player, heat), ThermalStage.COMFORTABLE, "com linho e suco gelado");
            ThermalGameTests.dress(player, List.of());
            helper.assertTrue(stageAfterAnHour(player, heat) != ThermalStage.HYPERTHERMIA, "o suco gelado não evitou a hipertermia");
            player.removeEffect(ModEffects.INTERNAL_COOLING);

            ItemStack canteen = new ItemStack(HealthContent.LEATHER_CANTEEN.get());
            canteen.set(HealthContent.WATER_CONTENT.get(), new WaterContent(2, true, true));
            canteen = canteen.finishUsingItem(helper.getLevel(), player);
            helper.assertValueEqual(WaterContent.of(canteen), new WaterContent(1, true, true), "água que sobrou");
            helper.assertTrue(stageAfterAnHour(player, heat) != ThermalStage.HYPERTHERMIA, "o cantil gelado não evitou a hipertermia");
            player.removeEffect(ModEffects.INTERNAL_COOLING);

            ThermalGameTests.dress(player, ClothingContent.CLIMATE_SET);
            spend(player, heat, 1200);
            helper.assertValueEqual(BodyTemperature.of(player).stage(), ThermalStage.COMFORTABLE, "com o traje");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No End, couro não basta, peles evitam a hipotermia, e peles com forro, o traje ou uma casa com fogo dão conforto")
    static void endProtection(DynamicTest test) {
        test.onGameTest(helper -> {
            double cold = air(helper, Level.END);
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            helper.assertValueEqual(stageAfterAnHour(player, cold), ThermalStage.HYPOTHERMIA, "sem proteção");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
            helper.assertValueEqual(stageAfterAnHour(player, cold), ThermalStage.HYPOTHERMIA, "com couro");
            ThermalGameTests.dress(player, ClothingContent.FUR_SET);
            helper.assertValueEqual(stageAfterAnHour(player, cold), ThermalStage.NUMB, "com peles");
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                player.setItemSlot(slot, ThermalGameTests.craft(helper, player.getItemBySlot(slot), Items.WOOL.white()));
            }
            helper.assertValueEqual(stageAfterAnHour(player, cold), ThermalStage.COMFORTABLE, "com peles forradas de lã");
            ThermalGameTests.dress(player, ClothingContent.CLIMATE_SET);
            spend(player, cold, 1200);
            helper.assertValueEqual(BodyTemperature.of(player).stage(), ThermalStage.COMFORTABLE, "com o traje");

            ThermalGameTests.dress(player, List.of());
            BodyTemperature.set(player, BodyState.NORMAL);
            var heatedRoom = new ShelterState(true, true, 0.55, 14, 0, 40);
            helper.assertValueEqual(BodyTemperature.update(player, cold, heatedRoom, 0, 3600).stage(), ThermalStage.COMFORTABLE, "em uma casa com fogo");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O calor de um radiador vale no End e só ali, dentro do raio dele")
    static void heatZonesWorkInTheEnd(DynamicTest test) {
        test.onGameTest(helper -> {
            ServerLevel end = dimension(helper, Level.END);
            double cold = air(helper, Level.END);
            HeatZones.publish(end, FAR, 8, 1, 18);
            try {
                helper.assertValueEqual(Climate.localTemperature(end, FAR.above(2)), 18.0, "perto do radiador");
                helper.assertValueEqual(Climate.waterTemperature(end, FAR.above(2)), 18.0, "água perto do radiador");
                helper.assertValueEqual(Climate.localTemperature(end, FAR.above(20)), cold, "longe do radiador");
                helper.assertValueEqual(Climate.airTemperature(end, FAR), cold, "ar de fora");
            } finally {
                HeatZones.remove(end, FAR);
            }
            helper.assertValueEqual(Climate.localTemperature(end, FAR), cold, "sem o radiador");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O núcleo se fabrica com o gelo do Frostbite e das cavernas, entra uma vez no peitoral e preserva carga e dano")
    static void coreRecipes(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            ItemStack ball = new ItemStack(Items.ICE_BALL);
            ItemStack icicle = new ItemStack(Items.ICICLE);
            ItemStack ice = new ItemStack(Items.BLUE_ICE);
            CraftingInput input = CraftingInput.of(3, 3, List.of(ball, icicle, ball, ice, new ItemStack(Items.DIAMOND), ice, ball, icicle, ball));
            ItemStack core = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input);
            helper.assertTrue(core.is(CryogenicCore.ITEM), "resultado: " + core);

            ItemStack chestplate = new ItemStack(ClothingContent.CLIMATE_CHESTPLATE.get());
            chestplate.setDamageValue(9);
            ClimateSuit.setCharge(chestplate, 1234);
            ItemStack upgraded = ThermalGameTests.craft(helper, chestplate, CryogenicCore.ITEM.get());
            helper.assertTrue(ClimateSuit.isCryogenic(upgraded) && !ClimateSuit.isCryogenic(chestplate), "o núcleo não entrou: " + upgraded);
            helper.assertTrue(upgraded.getDamageValue() == 9 && ClimateSuit.charge(upgraded) == 1234, "perdeu carga ou dano: " + upgraded);
            helper.assertTrue(ThermalGameTests.craft(helper, upgraded, CryogenicCore.ITEM.get()).isEmpty(), "aceitou um segundo núcleo");
            helper.assertTrue(ThermalGameTests.craft(helper, new ItemStack(ClothingContent.CLIMATE_HELMET.get()), CryogenicCore.ITEM.get()).isEmpty(),
                    "o capacete aceitou o núcleo");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o núcleo, o traje gasta a metade no Nether e só o peitoral já basta; no frio nada muda")
    static void cryogenicSuit(DynamicTest test) {
        test.onGameTest(helper -> {
            double heat = air(helper, Level.NETHER);
            double cold = air(helper, Level.END);
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            ThermalGameTests.dress(player, ClothingContent.CLIMATE_SET);
            ItemStack plain = player.getItemBySlot(EquipmentSlot.CHEST);
            ItemStack cryogenic = ThermalGameTests.craft(helper, plain, CryogenicCore.ITEM.get());
            int hotPlain = spend(player, heat, 60);
            int coldPlain = spend(player, cold, 60);
            player.setItemSlot(EquipmentSlot.CHEST, cryogenic);
            int hotCryogenic = spend(player, heat, 60);
            helper.assertTrue(hotCryogenic > 0 && Math.abs(hotCryogenic * 2 - hotPlain) <= 120, "gastou " + hotCryogenic + " com o núcleo e " + hotPlain + " sem");
            helper.assertValueEqual(spend(player, cold, 60), coldPlain, "carga gasta no frio");

            ThermalGameTests.dress(player, List.of());
            player.setItemSlot(EquipmentSlot.CHEST, plain);
            spend(player, heat, 1200);
            helper.assertTrue(BodyTemperature.of(player).stage().isHot(), "só o peitoral comum bastou");
            player.setItemSlot(EquipmentSlot.CHEST, cryogenic);
            spend(player, heat, 1200);
            helper.assertValueEqual(BodyTemperature.of(player).stage(), ThermalStage.COMFORTABLE, "só o peitoral com o núcleo");
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 1000, batch = "dimension_icebox")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o núcleo, a caixa conserva por dias sem gelo e não gasta o que há; o núcleo sai com a mão vazia e cai com a caixa")
    static void cryogenicIcebox(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            var clocks = level.getServer().clockManager();
            var clock = level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
            long originalTime = level.getOverworldClockTime();
            helper.addEndListener(success -> clocks.setTotalTicks(clock, originalTime));

            helper.setBlock(CENTER, FoodContent.ICEBOX.get());
            var icebox = helper.getBlockEntity(CENTER, BaseContainerBlockEntity.class);
            icebox.setItem(0, new ItemStack(Items.BEEF, 4));
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER.south(2));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CryogenicCore.ITEM.get(), 2));
            helper.useBlock(CENTER, player);
            helper.assertTrue(helper.getBlockState(CENTER).getValue(IceboxBlock.CRYOGENIC), "o núcleo não entrou");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "núcleos na mão");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(CENTER).getValue(IceboxBlock.COLD), "não ficou fria sem gelo"))
                    .thenExecute(() -> {
                        icebox.setItem(1, new ItemStack(Items.ICICLE, 3));
                        clocks.addTicks(clock, 10 * 24000);
                    })
                    .thenIdle(45)
                    .thenExecute(() -> {
                        ItemStack beef = icebox.getItem(0);
                        helper.assertTrue(beef.is(Items.BEEF) && FoodStacks.remaining(beef, SpoilageClock.now(level)) > 0.95, "envelheceu: " + beef);
                        helper.assertValueEqual(icebox.getItem(1).getCount(), 3, "pingentes de gelo");

                        icebox.setItem(1, ItemStack.EMPTY);
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        player.setShiftKeyDown(true);
                        helper.useBlock(CENTER, player);
                        helper.assertFalse(helper.getBlockState(CENTER).getValue(IceboxBlock.CRYOGENIC), "o núcleo não saiu");
                        helper.assertTrue(player.getInventory().contains(new ItemStack(CryogenicCore.ITEM.get())), "o núcleo não voltou ao jogador");
                    })
                    .thenWaitUntil(() -> helper.assertFalse(helper.getBlockState(CENTER).getValue(IceboxBlock.COLD), "continuou fria sem núcleo nem gelo"))
                    .thenWaitUntil(() -> {
                        Freshness freshness = icebox.getItem(0).get(FoodStacks.FRESHNESS.get());
                        helper.assertTrue(freshness != null && freshness.rate() > 0, "a comida não voltou a envelhecer");
                    })
                    .thenExecute(() -> {
                        helper.setBlock(CENTER, helper.getBlockState(CENTER).setValue(IceboxBlock.CRYOGENIC, true));
                        level.destroyBlock(helper.absolutePos(CENTER), true);
                        helper.assertItemEntityPresent(CryogenicCore.ITEM.get(), CENTER, 2);
                        helper.assertItemEntityPresent(FoodContent.ICEBOX_ITEM.get(), CENTER, 2);
                    })
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Qualquer gelo ou neve gela o cantil de água tratada, em qualquer nível; água crua e já gelada não")
    static void chilledCanteen(DynamicTest test) {
        test.onGameTest(helper -> {
            for (var ice : List.of(Items.ICE, Items.SNOWBALL, Items.BRITTLE_ICE, Items.ICICLE, Items.ICE_BALL)) {
                for (int sips = 1; sips <= 4; sips++) {
                    ItemStack canteen = new ItemStack(HealthContent.LEATHER_CANTEEN.get());
                    canteen.set(HealthContent.WATER_CONTENT.get(), new WaterContent(sips, true));
                    ItemStack chilled = ThermalGameTests.craft(helper, canteen, ice);
                    helper.assertValueEqual(WaterContent.of(chilled), new WaterContent(sips, true, true), sips + " goles com " + ice);
                    helper.assertTrue(ThermalGameTests.craft(helper, chilled, ice).isEmpty(), "gelou de novo");
                    canteen.set(HealthContent.WATER_CONTENT.get(), new WaterContent(sips, false));
                    helper.assertTrue(ThermalGameTests.craft(helper, canteen, ice).isEmpty(), "gelou água crua");
                }
            }
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            ItemStack warm = new ItemStack(HealthContent.LEATHER_CANTEEN.get());
            warm.set(HealthContent.WATER_CONTENT.get(), new WaterContent(1, true));
            warm.finishUsingItem(helper.getLevel(), player);
            helper.assertFalse(player.hasEffect(ModEffects.INTERNAL_COOLING), "água comum refrescou");
            helper.succeed();
        });
    }
}

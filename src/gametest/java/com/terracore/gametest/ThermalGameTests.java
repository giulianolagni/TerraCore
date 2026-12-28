package com.terracore.gametest;

import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.health.VitalsPayload;
import com.terracore.season.SeasonDate;
import com.terracore.season.SeasonPhase;
import com.terracore.season.Seasons;
import com.terracore.shelter.ShelterState;
import com.terracore.thermal.BodyState;
import com.terracore.thermal.BodyTemperature;
import com.terracore.thermal.ClimateSuit;
import com.terracore.thermal.Clothing;
import com.terracore.thermal.ClothingContent;
import com.terracore.thermal.Insulation;
import com.terracore.thermal.ThermalStage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Temperatura do ar e do corpo no mundo. */
@ForEachTest(idPrefix = "thermal_", groups = "thermal")
public final class ThermalGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    private static final double FREEZING_WIND = -15;

    private ThermalGameTests() {
    }

    private static double air(ExtendedGameTestHelper helper, ResourceKey<Biome> biome) {
        TestBiomes.set(helper, biome);
        return Climate.airTemperature(helper.getLevel(), helper.absolutePos(CENTER));
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Deserto, planície, taiga nevada e caverna de gelo ficam em ordem de temperatura")
    static void biomesDiffer(DynamicTest test) {
        test.onGameTest(helper -> {
            double desert = air(helper, Biomes.DESERT);
            double plains = air(helper, Biomes.PLAINS);
            double taiga = air(helper, Biomes.SNOWY_TAIGA);
            double iceCave = air(helper, Biomes.ICE_CAVES);
            helper.assertTrue(desert > plains && plains > taiga, desert + " > " + plains + " > " + taiga);
            helper.assertTrue(iceCave < 0, "caverna de gelo: " + iceCave);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, batch = "thermal_season")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O inverno esfria a planície, mas a caverna de gelo é constante; a config desloca e desliga o clima")
    static void seasonsAndConfig(DynamicTest test) {
        test.onGameTest(helper -> {
            var server = helper.getLevel().getServer();
            SeasonDate original = Seasons.date(server);
            var climate = ServerConfig.INSTANCE.climate;
            try {
                Seasons.setPhase(server, SeasonPhase.MID_SUMMER);
                double summer = air(helper, Biomes.PLAINS);
                double summerCave = air(helper, Biomes.ICE_CAVES);
                Seasons.setPhase(server, SeasonPhase.MID_WINTER);
                double winterCave = air(helper, Biomes.ICE_CAVES);
                double winter = air(helper, Biomes.PLAINS);
                helper.assertTrue(summer - winter > 15, "verão " + summer + ", inverno " + winter);
                helper.assertValueEqual(summerCave, winterCave, "caverna de gelo");

                climate.ambientTemperatureOffset.set(5.0);
                helper.assertTrue(Math.abs(air(helper, Biomes.PLAINS) - winter - 5) < 0.01, "o deslocamento da config não valeu");
                climate.enabled.set(false);
                helper.assertTrue(Math.abs(air(helper, Biomes.PLAINS) - 20) < 0.01, "sem o clima, vale a temperatura base do bioma");
            } finally {
                climate.enabled.set(true);
                climate.ambientTemperatureOffset.set(0.0);
                Seasons.setDayOfYear(server, original.dayOfYear());
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O frio passa por tremor, dormência e hipotermia, um efeito por vez, e o calor recupera")
    static void coldIsProgressive(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            BodyTemperature.set(player, BodyState.NORMAL);
            ThermalStage last = ThermalStage.COMFORTABLE;
            for (int second = 0; second < 1800 && last != ThermalStage.HYPOTHERMIA; second++) {
                ThermalStage stage = BodyTemperature.update(player, FREEZING_WIND, ShelterState.NONE, 0, 1).stage();
                helper.assertTrue(stage.severity() - last.severity() <= 1, "pulou de " + last + " para " + stage);
                last = stage;
            }
            helper.assertValueEqual(last, ThermalStage.HYPOTHERMIA, "estágio final");
            helper.assertTrue(player.hasEffect(ModEffects.HYPOTHERMIA), "sem o efeito de hipotermia");
            helper.assertFalse(player.hasEffect(ModEffects.SHIVERING) || player.hasEffect(ModEffects.NUMBNESS), "efeitos acumulados");
            for (int second = 0; second < 600; second++) {
                BodyTemperature.update(player, 20, ShelterState.NONE, 0, 1);
            }
            helper.assertFalse(player.hasEffect(ModEffects.HYPOTHERMIA) || player.hasEffect(ModEffects.SHIVERING), "não se recuperou");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O calor extremo leva à hipertermia; roupa de couro protege do frio; o criativo é imune")
    static void heatClothingAndCreative(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            BodyTemperature.set(player, BodyState.NORMAL);
            BodyTemperature.update(player, 60, ShelterState.NONE, 0, 3600);
            helper.assertTrue(player.hasEffect(ModEffects.HYPERTHERMIA), "sem hipertermia: " + BodyTemperature.of(player));

            BodyTemperature.set(player, BodyState.NORMAL);
            double bare = BodyTemperature.update(player, FREEZING_WIND, ShelterState.NONE, 0, 3600).temperature();
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
            BodyTemperature.set(player, BodyState.NORMAL);
            double dressed = BodyTemperature.update(player, FREEZING_WIND, ShelterState.NONE, 0, 3600).temperature();
            helper.assertTrue(dressed > bare + 1, "sem roupa " + bare + ", com couro " + dressed);

            player.setGameMode(GameType.CREATIVE);
            BodyTemperature.set(player, BodyState.NORMAL);
            BodyTemperature.update(player, FREEZING_WIND, ShelterState.NONE, 0, 3600);
            helper.assertValueEqual(BodyTemperature.of(player), BodyState.NORMAL, "temperatura no criativo");
            helper.assertFalse(player.hasEffect(ModEffects.HYPOTHERMIA) || player.hasEffect(ModEffects.NUMBNESS), "efeito no criativo");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O forro de lã entra na peça uma única vez e preserva o dano dela")
    static void woolLining(DynamicTest test) {
        test.onGameTest(helper -> {
            ItemStack boots = new ItemStack(Items.IRON_BOOTS);
            boots.setDamageValue(7);
            Insulation before = Clothing.of(boots);
            ItemStack lined = craft(helper, boots, Items.WOOL.white());
            helper.assertTrue(lined.is(Items.IRON_BOOTS) && lined.getDamageValue() == 7, "resultado: " + lined);
            helper.assertTrue(Clothing.of(lined).cold() > before.cold(), "o forro não isolou");
            helper.assertTrue(craft(helper, lined, Items.WOOL.white()).isEmpty(), "aceitou um segundo forro");
            helper.succeed();
        });
    }

    private static ItemStack craft(ExtendedGameTestHelper helper, ItemStack stack, Item extra) {
        CraftingInput input = CraftingInput.of(2, 1, List.of(stack.copy(), new ItemStack(extra)));
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    @GameTest(skyAccess = true, timeoutTicks = 400)
    @EmptyTemplate("9x6x9")
    @TestHolder(description = "Com o servidor rodando, o jogador na cabana recebe pelo pacote o abrigo, a temperatura e a hidratação")
    static void vitalsReachTheClient(DynamicTest test) {
        test.onGameTest(helper -> {
            ShelterGameTests.buildCabin(helper, Blocks.OAK_PLANKS);
            GameTestPlayer player = TestPlayers.survivalAt(helper, ShelterGameTests.INSIDE);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(player.getOutboundPayloads(VitalsPayload.class).anyMatch(VitalsPayload::enclosed),
                            "nenhum pacote com o abrigo"))
                    .thenExecute(() -> {
                        VitalsPayload payload = player.getOutboundPayloads(VitalsPayload.class).filter(VitalsPayload::enclosed).findFirst().orElseThrow();
                        helper.assertTrue(payload.hydration() > 0 && payload.body() > 300, "pacote: " + payload);
                    })
                    .thenExecute(player::clearOutboundPackets)
                    .thenIdle(60)
                    .thenExecute(() -> helper.assertTrue(player.getOutboundPayloads(VitalsPayload.class).count() < 10, "pacotes demais"))
                    .thenSucceed();
        });
    }

    private static void dress(GameTestPlayer player, List<? extends DeferredItem<? extends Item>> set) {
        var slots = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
        for (int i = 0; i < slots.size(); i++) {
            player.setItemSlot(slots.get(i), set.isEmpty() ? ItemStack.EMPTY : new ItemStack(set.get(i).get()));
        }
    }

    /** Temperatura do corpo depois de uma hora no ambiente. */
    private static double bodyAfterAnHour(GameTestPlayer player, double celsius) {
        BodyTemperature.set(player, BodyState.NORMAL);
        return BodyTemperature.update(player, celsius, ShelterState.NONE, 0, 3600).temperature();
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Peles aquecem mais que couro no frio e atrapalham no calor; linho refresca")
    static void furAndLinen(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            double leather = 4 * Clothing.of(new ItemStack(Items.LEATHER_CHESTPLATE)).cold();
            double bareCold = bodyAfterAnHour(player, FREEZING_WIND);
            double bareHeat = bodyAfterAnHour(player, 45);
            dress(player, ClothingContent.FUR_SET);
            double furCold = bodyAfterAnHour(player, FREEZING_WIND);
            double furHeat = bodyAfterAnHour(player, 45);
            double fur = ClothingContent.FUR_SET.stream().mapToDouble(piece -> Clothing.of(new ItemStack(piece.get())).cold()).sum();
            dress(player, ClothingContent.LINEN_SET);
            double linenCold = bodyAfterAnHour(player, FREEZING_WIND);
            double linenHeat = bodyAfterAnHour(player, 45);
            helper.assertTrue(fur > leather * 1.5, "peles " + fur + " °C, couro " + leather + " °C");
            helper.assertTrue(furCold > bareCold + 2, "no frio: peles " + furCold + ", sem roupa " + bareCold);
            helper.assertTrue(furHeat >= bareHeat, "no calor: peles " + furHeat + ", sem roupa " + bareHeat);
            helper.assertTrue(linenHeat < bareHeat - 1, "no calor: linho " + linenHeat + ", sem roupa " + bareHeat);
            helper.assertTrue(Math.abs(linenCold - bareCold) < 0.01, "o linho mudou o frio: " + linenCold + " e " + bareCold);
            helper.succeed();
        });
    }

    @GameTest(batch = "thermal_suit")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O traje climatizado mantém o corpo confortável a -40 °C e a 55 °C gastando carga, para quando ela acaba e aceita combustível no inventário")
    static void climateSuit(DynamicTest test) {
        test.onGameTest(helper -> {
            var consumption = ServerConfig.INSTANCE.thermal.climateSuitConsumptionMultiplier;
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            dress(player, ClothingContent.CLIMATE_SET);
            ItemStack suit = player.getItemBySlot(EquipmentSlot.CHEST);
            double empty = bodyAfterAnHour(player, -40);
            helper.assertTrue(empty < 33, "o traje sem carga aqueceu: " + empty);

            ItemStack coal = new ItemStack(Items.COAL, 10);
            Container slots = new SimpleContainer(suit);
            helper.assertTrue(suit.overrideOtherStackedOnMe(coal, new Slot(slots, 0, 0, 0, Slot.Section.CONTAINER), ClickAction.SECONDARY, player, SlotAccess.of(() -> coal, stack -> {
            })), "o clique com carvão não abasteceu");
            helper.assertValueEqual(ClimateSuit.charge(suit), ClimateSuit.CAPACITY, "carga cheia");
            helper.assertValueEqual(coal.getCount(), 2, "carvões que sobraram");

            for (double celsius : new double[] {-40, 55}) {
                ClimateSuit.setCharge(suit, ClimateSuit.CAPACITY);
                BodyTemperature.set(player, BodyState.NORMAL);
                for (int second = 0; second < 600; second++) {
                    BodyTemperature.update(player, celsius, ShelterState.NONE, 0, 1);
                }
                helper.assertValueEqual(BodyTemperature.of(player).stage(), ThermalStage.COMFORTABLE, "estágio a " + celsius + " °C");
                int spent = ClimateSuit.CAPACITY - ClimateSuit.charge(suit);
                helper.assertTrue(spent > 1000 && spent < ClimateSuit.CAPACITY / 2, "dez minutos a " + celsius + " °C gastaram " + spent);
            }
            ClimateSuit.setCharge(suit, 100);
            BodyTemperature.set(player, BodyState.NORMAL);
            for (int second = 0; second < 900; second++) {
                BodyTemperature.update(player, -40, ShelterState.NONE, 0, 1);
            }
            helper.assertValueEqual(ClimateSuit.charge(suit), 0, "carga no fim");
            helper.assertTrue(BodyTemperature.of(player).temperature() < 35, "aqueceu sem carga: " + BodyTemperature.of(player));

            ClimateSuit.setCharge(suit, 5000);
            consumption.set(0.0);
            try {
                bodyAfterAnHour(player, -40);
                helper.assertValueEqual(ClimateSuit.charge(suit), 5000, "carga com o consumo em zero");
            } finally {
                consumption.set(1.0);
            }
            bodyAfterAnHour(player, 20);
            helper.assertValueEqual(ClimateSuit.charge(suit), 5000, "carga gasta no conforto");
            helper.succeed();
        });
    }
}

package com.terracore.gametest;

import com.terracore.agriculture.CropCalendar;
import com.terracore.food.Diet;
import com.terracore.food.FoodStacks;
import com.terracore.food.Nutrition;
import com.terracore.food.NutritionGroup;
import com.terracore.season.Season;
import com.terracore.shelter.Shelters;
import com.terracore.shelter.ShelterState;
import com.terracore.thermal.Clothing;
import com.terracore.thermal.ClothingContent;
import com.terracore.thermal.Insulation;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Itens e blocos de outro mod entram nas regras do TerraCore só com tags e data maps. */
@ForEachTest(idPrefix = "datapack_", groups = "datapack")
public final class DatapackGameTests {
    private static final String SIZE = "9x6x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    private DatapackGameTests() {
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A comida de outro mod estraga no prazo do data map e alimenta o grupo da tag, mesmo com uma entrada opcional que não existe")
    static void foodSpoilsAndNourishes(DynamicTest test) {
        test.onGameTest(helper -> {
            ItemStack ration = new ItemStack(OtherModContent.RATION.get());
            helper.assertValueEqual(FoodStacks.shelfLife(ration), 7 * 24000L, "validade");
            helper.assertValueEqual(Diet.groupsOf(ration), List.of(NutritionGroup.GRAIN), "grupos");
            helper.assertTrue(Diet.groupsOf(new ItemStack(Items.BREAD)).contains(NutritionGroup.GRAIN), "a tag perdeu o que já tinha");
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            Diet.set(player, Nutrition.EMPTY);
            EventHooks.onItemUseFinish(player, ration, 0, ItemStack.EMPTY);
            helper.assertTrue(Diet.of(player).get(NutritionGroup.GRAIN) > 0, "a refeição não contou para a dieta");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Uma planta de outro mod entra no calendário só com a tag de uma estação")
    static void cropFollowsItsSeason(DynamicTest test) {
        test.onGameTest(helper -> {
            var cabbage = OtherModContent.CABBAGE.get().defaultBlockState();
            helper.assertTrue(CropCalendar.isCrop(cabbage), "não é tratada como planta");
            helper.assertValueEqual(CropCalendar.seasonsOf(cabbage), Set.of(Season.WINTER), "estações");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A roupa de outro mod isola pela categoria da tag, ou pelo valor exato do data map, que substitui a tag e aceita forro")
    static void clothesInsulate(DynamicTest test) {
        test.onGameTest(helper -> {
            Insulation leather = Clothing.of(new ItemStack(Items.LEATHER_HELMET));
            helper.assertValueEqual(Clothing.of(new ItemStack(OtherModContent.SCARF.get())), leather, "isolamento pela tag");
            // A parca também está na tag das roupas quentes: o valor exato não se soma ao dela.
            ItemStack parka = new ItemStack(OtherModContent.PARKA.get());
            helper.assertValueEqual(Clothing.of(parka), new Insulation(7.5F, -1.5F), "isolamento exato");
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            double bare = ThermalGameTests.bodyAfterAnHour(player, 0);
            player.setItemSlot(EquipmentSlot.CHEST, parka.copy());
            helper.assertTrue(ThermalGameTests.bodyAfterAnHour(player, 0) > bare + 0.5, "a parca não aqueceu o corpo");
            parka.set(Clothing.LINING.get(), new Insulation(3, -1));
            helper.assertValueEqual(Clothing.of(parka), new Insulation(10.5F, -2.5F), "isolamento com forro");
            helper.assertValueEqual(Clothing.of(new ItemStack(ClothingContent.FUR_SET.get(0).get())), new Insulation(6, -2), "isolamento das peles");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, batch = "datapack_heat")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Blocos de outro mod aquecem, resfriam e isolam com os valores dos data maps")
    static void blocksHeatCoolAndInsulate(DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos beside = CENTER.east();
            var level = helper.getLevel();
            double before = Shelters.radiantHeat(level, helper.absolutePos(CENTER));
            helper.setBlock(beside, OtherModContent.HEATER.get());
            helper.assertTrue(Math.abs(Shelters.radiantHeat(level, helper.absolutePos(CENTER)) - before - 14) < 0.01, "o aquecedor não aqueceu 14 °C");
            helper.setBlock(beside, OtherModContent.COOLER.get());
            helper.assertTrue(Math.abs(Shelters.radiantHeat(level, helper.absolutePos(CENTER)) - before + 4) < 0.01, "o resfriador não resfriou 4 °C");
            ShelterGameTests.buildCabin(helper, Blocks.STONE);
            ShelterState stone = Shelters.scan(level, helper.absolutePos(ShelterGameTests.INSIDE));
            ShelterGameTests.buildCabin(helper, OtherModContent.FOAM.get());
            ShelterState foam = Shelters.scan(level, helper.absolutePos(ShelterGameTests.INSIDE));
            helper.assertTrue(foam.enclosed() && foam.insulation() > stone.insulation(), "a espuma não isolou mais que a pedra: " + foam + " e " + stone);
            helper.succeed();
        });
    }
}

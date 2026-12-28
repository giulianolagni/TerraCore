package com.terracore.gametest;

import static com.terracore.gametest.DisasterGameTests.setUntilEnd;

import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.ecology.FloraContent;
import com.terracore.health.HealthContent;
import com.terracore.health.Injuries;
import com.terracore.health.WaterContent;
import com.terracore.thermal.BodyState;
import com.terracore.thermal.BodyTemperature;
import com.terracore.thermal.ClothingContent;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Fratura, sangramento, resfriado e seus remédios. */
@ForEachTest(idPrefix = "injury_", groups = "health")
public final class InjuryGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    /** Com a chance no teto de 60%, errar todas estas vezes é impossível na prática. */
    private static final int TRIES = 60;
    private static final double MAX_SEVERITY = 5.0;

    private InjuryGameTests() {
    }

    /** Aplica o golpe várias vezes, curando entre eles, até a condição valer. Devolve se ela chegou a valer. */
    private static boolean hurtUntil(ExtendedGameTestHelper helper, GameTestPlayer player, DamageSource source, float damage, BooleanSupplier condition) {
        // Até o cliente avisar que carregou o mundo, o jogador é invulnerável e nenhum golpe conta.
        player.connection.markClientLoaded();
        for (int i = 0; i < TRIES && !condition.getAsBoolean(); i++) {
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            player.hurtServer(player.level(), source, damage);
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "o golpe não feriu");
        }
        player.setHealth(player.getMaxHealth());
        return condition.getAsBoolean();
    }

    /** Usa o item até o fim e devolve o que sobrou na mão. */
    private static ItemStack apply(ExtendedGameTestHelper helper, GameTestPlayer player, Item remedy, int count) {
        ItemStack stack = new ItemStack(remedy, count);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        InteractionResult result = stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction(), "não dá para usar " + remedy);
        player.stopUsingItem();
        return stack.finishUsingItem(helper.getLevel(), player);
    }

    private static void assertNotNeeded(ExtendedGameTestHelper helper, GameTestPlayer player, Item remedy) {
        ItemStack stack = new ItemStack(remedy);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.assertFalse(stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), remedy + " foi gasto em quem está bem");
        helper.assertValueEqual(stack.getCount(), 1, "quantidade de " + remedy);
    }

    /** Altura do pulo com a força atual, na física do jogo: sobe, perde 0,08 e é freado em 2% a cada tick. */
    private static double jumpHeight(GameTestPlayer player) {
        double height = 0;
        for (double speed = player.getAttributeValue(Attributes.JUMP_STRENGTH); speed > 0; speed = (speed - 0.08) * 0.98) {
            height += speed;
        }
        return height;
    }

    @GameTest(batch = "injury_fracture")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Só quedas severas fraturam; a perna quebrada atrasa, mas ainda sobe um bloco, e a tala cura")
    static void fracture(DynamicTest test) {
        test.onGameTest(helper -> {
            var severity = ServerConfig.INSTANCE.health.injurySeverityMultiplier;
            setUntilEnd(helper, severity, MAX_SEVERITY);
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            var sources = helper.getLevel().damageSources();
            BooleanSupplier broken = () -> player.hasEffect(ModEffects.FRACTURE);
            helper.assertFalse(hurtUntil(helper, player, sources.fall(), 5, broken), "fratura em uma queda leve");
            helper.assertFalse(hurtUntil(helper, player, sources.enderPearl(), 10, broken), "fratura com uma pérola do Ender");
            helper.assertFalse(hurtUntil(helper, player, sources.generic(), 10, broken), "fratura sem queda");
            severity.set(0.0);
            helper.assertFalse(hurtUntil(helper, player, sources.fall(), 15, broken), "fratura com a gravidade em zero");
            severity.set(MAX_SEVERITY);
            assertNotNeeded(helper, player, HealthContent.SPLINT.get());

            double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double jump = jumpHeight(player);
            helper.assertTrue(hurtUntil(helper, player, sources.fall(), 15, broken), "a queda severa nunca fraturou");
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed, "a fratura não atrasou");
            helper.assertTrue(jumpHeight(player) < jump && jumpHeight(player) > 1.01, "altura do pulo: " + jumpHeight(player));

            ItemStack left = apply(helper, player, HealthContent.SPLINT.get(), 2);
            helper.assertFalse(broken.getAsBoolean(), "a tala não curou");
            helper.assertValueEqual(left.getCount(), 1, "talas restantes");
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 500, batch = "injury_bleeding")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Lâminas em golpes pesados causam sangramento, que fere sem nunca matar, e a bandagem estanca")
    static void bleeding(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.requireDifficulty(Difficulty.HARD);
            setUntilEnd(helper, ServerConfig.INSTANCE.health.injurySeverityMultiplier, MAX_SEVERITY);
            ServerLevel level = helper.getLevel();
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
            BooleanSupplier bleeding = () -> player.hasEffect(ModEffects.BLEEDING);
            DamageSource blow = level.damageSources().mobAttack(zombie);
            helper.assertFalse(hurtUntil(helper, player, blow, 8, bleeding), "sangrou com um soco");
            zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            helper.assertFalse(hurtUntil(helper, player, blow, 2, bleeding), "sangrou com um corte leve");
            assertNotNeeded(helper, player, HealthContent.BANDAGE.get());
            helper.assertTrue(hurtUntil(helper, player, blow, 10, bleeding), "a lâmina nunca fez sangrar");
            zombie.discard();

            player.getFoodData().setFoodLevel(10);
            player.setHealth(4);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(player.getHealth() <= 3, "não perdeu vida"))
                    .thenExecute(() -> {
                        player.removeEffect(ModEffects.BLEEDING);
                        player.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 6000));
                    })
                    .thenIdle(320)
                    .thenExecute(() -> {
                        helper.assertTrue(player.isAlive(), "o sangramento matou");
                        helper.assertValueEqual(player.getHealth(), 2F, "vida mínima sangrando");
                        apply(helper, player, HealthContent.BANDAGE.get(), 1);
                        helper.assertFalse(bleeding.getAsBoolean(), "a bandagem não estancou");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 400, batch = "injury_cold")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Molhado e com frio por tempo demais, o jogador se resfria; o chá quente cura, aquece e devolve a garrafa")
    static void commonCold(DynamicTest test) {
        test.onGameTest(helper -> {
            setUntilEnd(helper, ServerConfig.INSTANCE.health.diseaseChanceMultiplier, 10.0);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            BodyTemperature.set(player, new BodyState(36, 1));
            Injuries.setColdExposure(player, 0.5F);
            helper.startSequence()
                    .thenIdle(60)
                    .thenExecute(() -> {
                        helper.assertTrue(Injuries.coldExposure(player) > 0.5F, "a exposição não cresceu");
                        helper.assertFalse(player.hasEffect(ModEffects.COMMON_COLD), "resfriou cedo demais");
                        Injuries.setColdExposure(player, 0.99F);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(player.hasEffect(ModEffects.COMMON_COLD), "não resfriou"))
                    .thenExecute(() -> {
                        player.addEffect(new MobEffectInstance(ModEffects.UPSET_STOMACH, 600));
                        double before = BodyTemperature.of(player).temperature();
                        ItemStack left = apply(helper, player, HealthContent.HERBAL_TEA.get(), 1);
                        helper.assertTrue(left.is(Items.GLASS_BOTTLE), "a garrafa sumiu: " + left);
                        helper.assertFalse(player.hasEffect(ModEffects.COMMON_COLD) || player.hasEffect(ModEffects.UPSET_STOMACH), "o chá não curou");
                        helper.assertTrue(BodyTemperature.of(player).temperature() > before, "o chá não aqueceu");
                        helper.assertValueEqual(Injuries.coldExposure(player), 0F, "exposição depois do chá");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 200, batch = "injury_toggles")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Desligar cada opção, ou o módulo inteiro, encerra os males em andamento")
    static void toggles(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.health;
            List.of(config.fracturesEnabled, config.bleedingEnabled, config.coldsEnabled, config.enabled)
                    .forEach(option -> setUntilEnd(helper, option, true));
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            List<Holder<MobEffect>> effects = List.of(ModEffects.FRACTURE, ModEffects.BLEEDING, ModEffects.COMMON_COLD);
            Runnable afflict = () -> effects.forEach(effect -> player.addEffect(new MobEffectInstance(effect, 6000)));
            afflict.run();
            config.fracturesEnabled.set(false);
            helper.startSequence()
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertFalse(player.hasEffect(ModEffects.FRACTURE), "fratura com a opção desligada");
                        helper.assertTrue(player.hasEffect(ModEffects.BLEEDING) && player.hasEffect(ModEffects.COMMON_COLD), "as outras deviam continuar");
                        config.bleedingEnabled.set(false);
                        config.coldsEnabled.set(false);
                    })
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertTrue(effects.stream().noneMatch(player::hasEffect), "males com as opções desligadas");
                        List.of(config.fracturesEnabled, config.bleedingEnabled, config.coldsEnabled).forEach(option -> option.set(true));
                        afflict.run();
                        config.enabled.set(false);
                    })
                    .thenIdle(25)
                    .thenExecute(() -> helper.assertTrue(effects.stream().noneMatch(player::hasEffect), "males com o módulo desligado"))
                    .thenSucceed();
        });
    }

    private static ItemStack craft(ServerLevel level, ItemStack... ingredients) {
        CraftingInput input = CraftingInput.of(ingredients.length, 1, List.of(ingredients));
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O chá pede água fervida e aceita ervas frescas ou secas, e a bandagem com ervas rende o dobro")
    static void remedyRecipes(DynamicTest test) {
        test.onGameTest(helper -> {
            ServerLevel level = helper.getLevel();
            ItemStack raw = PotionContents.createItemStack(Items.POTION, Potions.WATER);
            ItemStack boiled = raw.copy();
            boiled.set(HealthContent.WATER_CONTENT.get(), new WaterContent(1, true));
            for (var herbs : List.of(FloraContent.MEDICINAL_HERB_ITEM, FloraContent.DRIED_HERBS)) {
                helper.assertTrue(craft(level, boiled, new ItemStack(herbs.get())).is(HealthContent.HERBAL_TEA), "chá com " + herbs.getId());
                helper.assertTrue(craft(level, raw, new ItemStack(herbs.get())).isEmpty(), "chá com água crua");
                ItemStack bandages = craft(level, new ItemStack(ClothingContent.LINEN_CLOTH.get()), new ItemStack(herbs.get()));
                helper.assertTrue(bandages.is(HealthContent.BANDAGE) && bandages.getCount() == 2, "bandagens com ervas: " + bandages);
            }
            ItemStack berries = new ItemStack(FloraContent.WILD_RASPBERRY_ITEM.get());
            helper.assertTrue(craft(level, boiled, berries, new ItemStack(Items.SWEET_BERRIES)).is(HealthContent.BERRY_TEA), "chá de frutas");
            helper.succeed();
        });
    }
}

package com.terracore.guide;

import com.terracore.core.CryogenicCore;
import com.terracore.core.Durations;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.FoodTags;
import com.terracore.food.IceboxBlockEntity;
import com.terracore.food.ImprovedSmokerBlockEntity;
import com.terracore.food.SaltingBarrelBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Páginas da conservação: salga, defumação e caixa de gelo. */
final class FoodGuide {
    private FoodGuide() {
    }

    static void add(GuideBuilder guide, ServerLevel level) {
        addSalting(guide);
        addSmoking(guide, level);
        addIcebox(guide);
    }

    private static void addSalting(GuideBuilder guide) {
        GuideBuilder.tagged(FoodTags.SALTABLE).filter(FoodStacks::isPerishable).forEach(food -> {
            ItemStack cured = food.copy();
            cured.set(FoodStacks.PRESERVATION.get(), FoodStacks.preservation(food).withSalt());
            guide.add(GuideRecipe.of(GuideBuilder.pageId("salting", food), GuideCategory.SALTING).input(food)
                    .input(GuideBuilder.tagged(FoodTags.SALT)).output(cured).ticks(SaltingBarrelBlockEntity.INTERVAL_TICKS)
                    .note(Component.translatable("terracore.guide.note.salting", SaltingBarrelBlockEntity.PORTION)));
        });
    }

    private static void addSmoking(GuideBuilder guide, ServerLevel level) {
        GuideBuilder.tagged(FoodTags.SMOKABLE).filter(FoodStacks::isPerishable).forEach(food -> {
            ItemStack smoked = ImprovedSmokerBlockEntity.cook(level, food).copyWithCount(1);
            smoked.set(FoodStacks.PRESERVATION.get(), FoodStacks.preservation(food).withSmoke());
            guide.add(GuideRecipe.of(GuideBuilder.pageId("smoking", food), GuideCategory.IMPROVED_SMOKER).input(food)
                    .input(GuideBuilder.tagged(FoodTags.SMOKING_FUEL)).output(smoked).ticks(ImprovedSmokerBlockEntity.INTERVAL_TICKS)
                    .note(Component.translatable("terracore.guide.note.smoking", ImprovedSmokerBlockEntity.PORTION)));
        });
    }

    private static void addIcebox(GuideBuilder guide) {
        ItemStack icebox = new ItemStack(FoodContent.ICEBOX_ITEM.get());
        guide.addUse(GuideRecipe.of(GuideBuilder.pageId("icebox", new ItemStack(CryogenicCore.ITEM.get())), GuideCategory.ICEBOX)
                .input(icebox).input(new ItemStack(CryogenicCore.ITEM.get())).note(Component.translatable("terracore.guide.note.cryogenic_core")));
        BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> IceboxBlockEntity.coolingTicks(stack) > 0).forEach(ice ->
                guide.addUse(GuideRecipe.of(GuideBuilder.pageId("icebox", ice), GuideCategory.ICEBOX).input(icebox).input(ice)
                        .note(Component.translatable("terracore.guide.note.icebox", Durations.describe(IceboxBlockEntity.coolingTicks(ice))))));
    }
}

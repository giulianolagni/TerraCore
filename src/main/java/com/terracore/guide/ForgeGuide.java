package com.terracore.guide;

import com.terracore.forge.ForgeContent;
import com.terracore.forge.ForgeMath;
import com.terracore.forge.Sharpness;
import com.terracore.forge.Tempering;
import com.terracore.forge.ToolCare;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Páginas da forja: o fio no rebolo e a têmpera em água ou óleo. */
final class ForgeGuide {
    private ForgeGuide() {
    }

    static void add(GuideBuilder guide) {
        List<ItemStack> sharpenable = GuideBuilder.tagged(ForgeContent.SHARPENABLE).filter(ItemStack::isDamageableItem).toList();
        for (ItemStack tool : sharpenable) {
            ItemStack sharp = tool.copy();
            sharp.set(ForgeContent.SHARPNESS.get(), Sharpness.full(sharp));
            guide.add(GuideRecipe.of(GuideBuilder.pageId("sharpening", tool), GuideCategory.SHARPENING).input(tool).output(sharp)
                    .note(Component.translatable("terracore.guide.note.sharpening", ForgeMath.STROKES_TO_FULL))
                    .note(Component.translatable("terracore.tooltip.damage_bonus", percent(ToolCare.damageBonus(sharp)))));
        }
        for (ItemStack piece : GuideBuilder.tagged(ForgeContent.TEMPERABLE).toList()) {
            for (Tempering tempering : Tempering.values()) {
                ItemStack tempered = piece.copy();
                tempered.set(ForgeContent.TEMPERING.get(), tempering);
                guide.add(GuideRecipe.of(GuideBuilder.pageId("tempering/" + tempering.getSerializedName(), piece), GuideCategory.TEMPERING)
                        .input(piece).input(GuideBuilder.tagged(ForgeContent.FORGE_FUEL))
                        .input(tempering == Tempering.WATER ? new ItemStack(Items.WATER_BUCKET) : new ItemStack(ForgeContent.QUENCHING_OIL.get()))
                        .output(tempered)
                        .note(Component.translatable("terracore.guide.note.tempering", Math.round(ForgeMath.QUENCH_CELSIUS)))
                        .note(Component.translatable("terracore.tooltip.tempering", tempering.getTranslatedName(),
                                percent(ToolCare.durabilityBonus(tempered)))));
            }
        }
    }

    private static long percent(double fraction) {
        return Math.round(fraction * 100);
    }
}

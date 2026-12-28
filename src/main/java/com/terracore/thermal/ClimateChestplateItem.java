package com.terracore.thermal;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Peitoral climatizado. No inventário, um clique com combustível na mão do cursor o recarrega. */
public final class ClimateChestplateItem extends Item {
    private static final int BAR_COLOR = 0xFF8C2E;
    private static final int CRYOGENIC_BAR_COLOR = 0x6FD8FF;
    private static final int BAR_WIDTH = 13;

    ClimateChestplateItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player) || ClimateSuit.refuel(self, other) == 0) {
            return false;
        }
        player.playSound(SoundEvents.FIRECHARGE_USE, 0.4F, 1.2F);
        return true;
    }

    /** A barra mostra a carga enquanto o peitoral está inteiro; com dano, mostra o dano, como em qualquer armadura. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return super.isBarVisible(stack) || ClimateSuit.charge(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return stack.isDamaged() ? super.getBarWidth(stack) : Math.ceilDiv(BAR_WIDTH * ClimateSuit.charge(stack), ClimateSuit.CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return stack.isDamaged() ? super.getBarColor(stack) : ClimateSuit.isCryogenic(stack) ? CRYOGENIC_BAR_COLOR : BAR_COLOR;
    }
}

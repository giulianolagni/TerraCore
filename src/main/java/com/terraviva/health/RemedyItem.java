package com.terraviva.health;

import com.terraviva.thermal.BodyTemperature;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Item que cura males ao ser usado: curativos, que só são gastos em quem precisa, e chás, que também aquecem. */
public final class RemedyItem extends Item {
    private final List<Holder<MobEffect>> cures;
    private final double warmth;

    private RemedyItem(Properties properties, List<Holder<MobEffect>> cures, double warmth) {
        super(properties);
        this.cures = cures;
        this.warmth = warmth;
    }

    static RemedyItem dressing(Properties properties, Holder<MobEffect> cure) {
        return new RemedyItem(properties, List.of(cure), 0);
    }

    /** @param warmth graus que a bebida devolve a um corpo frio */
    static RemedyItem hotDrink(Properties properties, double warmth, List<Holder<MobEffect>> cures) {
        return new RemedyItem(properties, cures, warmth);
    }

    public List<Holder<MobEffect>> cures() {
        return this.cures;
    }

    private boolean isDressing() {
        return this.warmth == 0;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (this.isDressing() && this.cures.stream().noneMatch(player::hasEffect)) {
            if (player instanceof ServerPlayer patient) {
                patient.sendOverlayMessage(Component.translatable("terraviva.remedy.not_needed").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            this.cures.forEach(entity::removeEffect);
            if (this.warmth > 0 && entity instanceof ServerPlayer player) {
                BodyTemperature.warm(player, this.warmth);
                Injuries.resetExposure(player);
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }
}

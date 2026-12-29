package com.terracore.atlas;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Abre o mapa de quem a usa. No modo imersivo, é preciso carregá-la para ver e desenhar o mapa. */
public final class CartographerCompassItem extends Item {
    /** Abre a tela. O ponto de entrada do cliente a define; no servidor dedicado nunca é chamada. */
    private static Runnable screenOpener = () -> {
    };

    CartographerCompassItem(Properties properties) {
        super(properties);
    }

    public static void setScreenOpener(Runnable opener) {
        screenOpener = opener;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            player.playSound(SoundEvents.BOOK_PAGE_TURN, 1, 1);
            screenOpener.run();
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.SUCCESS;
    }
}

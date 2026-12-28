package com.terracore.village;

import com.terracore.config.ServerConfig;
import com.terracore.core.HeatZones;
import com.terracore.core.Hardship;
import com.terracore.core.ModEffects;
import com.terracore.season.Season;
import com.terracore.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypeIds;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Guardião do Inverno: os aldeões aquecidos pelo radiador que também aquece o sino da vila dão desconto. */
public final class WinterGuardian {
    private static final int INTERVAL_TICKS = 100;

    private WinterGuardian() {
    }

    /** Se um mesmo radiador aquece a posição e um sino, no inverno. */
    public static boolean protects(ServerLevel level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.village;
        return config.isEnabled() && config.winterGuardianDiscount.getAsDouble() > 0 && Seasons.get(level).is(Season.WINTER)
                && HeatZones.warmingAreas(level, pos).stream().anyMatch(area -> level.getPoiManager()
                        .getInRange(type -> type.is(PoiTypeIds.MEETING), area.center(), area.radius(), PoiManager.Occupancy.ANY).findAny().isPresent());
    }

    /** Soma o desconto aos que o jogo já aplicou. */
    public static void applyDiscount(Villager villager) {
        if (villager.level() instanceof ServerLevel level && protects(level, villager.blockPosition())) {
            double discount = ServerConfig.INSTANCE.village.winterGuardianDiscount.getAsDouble();
            for (MerchantOffer offer : villager.getOffers()) {
                offer.addToSpecialPriceDiff(-priceReduction(offer.getBaseCostA().getCount(), discount));
            }
        }
    }

    /** Ao menos um item, como o desconto do Herói da Vila. O jogo nunca deixa o preço chegar a zero. */
    static int priceReduction(int baseCount, double discount) {
        return Math.max(1, (int) Math.floor(baseCount * discount));
    }

    /** O efeito só avisa o jogador; quem decide o desconto é o lugar do aldeão. */
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && (player.level().getGameTime() + player.getId()) % INTERVAL_TICKS == 0) {
            if (protects(player.level(), player.blockPosition())) {
                Hardship.hold(player, ModEffects.WINTER_GUARDIAN, 0);
            } else {
                Hardship.release(player, ModEffects.WINTER_GUARDIAN);
            }
        }
    }
}

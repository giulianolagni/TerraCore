package com.terracore.village;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.mixin.AbstractVillagerInvoker;
import com.terracore.season.Season;
import com.terracore.season.Seasons;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/** Trocas que os fazendeiros só oferecem em uma estação, acrescentadas às do jogo quando um jogador vai negociar. */
public final class SeasonalTrades {
    /** No inverno o fazendeiro paga bem por carne e peixe salgados ou defumados. */
    public static final ResourceKey<TradeSet> WINTER = tradeSet("farmer/winter");
    /** Na primavera ele vende sementes, mudas e ervas raras. */
    public static final ResourceKey<TradeSet> SPRING = tradeSet("farmer/spring");

    static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraCore.MOD_ID);

    /** Acompanha o aldeão que vira zumbi e é curado, porque as trocas dele também acompanham. */
    private static final Supplier<AttachmentType<SeasonalOffers>> OFFERS = ATTACHMENT_TYPES.register("seasonal_offers",
            () -> AttachmentType.builder(() -> new SeasonalOffers(Season.SUMMER, new MerchantOffers()))
                    .serialize(SeasonalOffers.CODEC).copyOnDeath().build());

    private SeasonalTrades() {
    }

    private static ResourceKey<TradeSet> tradeSet(String path) {
        return ResourceKey.create(Registries.TRADE_SET, TerraCore.id(path));
    }

    /** Roda antes de a tela de trocas abrir. */
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel() instanceof ServerLevel level && event.getTarget() instanceof Villager villager
                && villager.isAlive() && !villager.isBaby() && !villager.isTrading()) {
            refresh(level, villager);
        }
    }

    /** Deixa o aldeão só com as trocas da estação atual, além das do jogo. */
    public static void refresh(ServerLevel level, Villager villager) {
        @Nullable SeasonalOffers current = villager.getExistingData(OFFERS).orElse(null);
        @Nullable Season season = currentSeason(level, villager);
        if (current != null && current.season() == season) {
            current.restoreTo(villager.getOffers());
            return;
        }
        if (current != null) {
            current.removeFrom(villager.getOffers());
            villager.removeData(OFFERS);
        }
        if (season != null) {
            MerchantOffers added = new MerchantOffers();
            ((AbstractVillagerInvoker) villager).terracore$addOffersFromTradeSet(level, added, season == Season.WINTER ? WINTER : SPRING);
            villager.getOffers().addAll(added);
            villager.setData(OFFERS, new SeasonalOffers(season, added.copy()));
        }
    }

    /** A estação cujas trocas o aldeão deve ter, ou nulo. Sem o módulo de alimentos ninguém consegue salgar nem defumar. */
    private static @Nullable Season currentSeason(ServerLevel level, Villager villager) {
        var config = ServerConfig.INSTANCE.village;
        if (!config.isEnabled() || !config.seasonalTradesEnabled.getAsBoolean()
                || !villager.getVillagerData().profession().is(VillagerProfession.FARMER)) {
            return null;
        }
        if (Seasons.get(level).is(Season.WINTER) && ServerConfig.INSTANCE.food.isEnabled()) {
            return Season.WINTER;
        }
        return Seasons.get(level).is(Season.SPRING) ? Season.SPRING : null;
    }
}

package com.terraviva.almanac;

import com.mojang.serialization.Codec;
import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Registra o almanaque e entrega um exemplar a cada jogador na primeira vez em que ele entra no mundo. */
public final class AlmanacModule {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraViva.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraViva.MOD_ID);

    public static final DeferredItem<AlmanacItem> ALMANAC = ITEMS.registerItem("almanac", AlmanacItem::new, properties -> properties.stacksTo(1));

    /** Se o jogador já recebeu o exemplar dele. Continua valendo depois da morte. */
    private static final Supplier<AttachmentType<Boolean>> RECEIVED = ATTACHMENT_TYPES.register("almanac_received",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("received")).copyOnDeath().build());

    private AlmanacModule() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(AlmanacModule::fillCreativeTabs);
        NeoForge.EVENT_BUS.addListener(AlmanacModule::onLogin);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ALMANAC);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            giveOnce(player);
        }
    }

    /** Entrega o almanaque se a config permitir e o jogador nunca o tiver recebido. Devolve se entregou. */
    public static boolean giveOnce(ServerPlayer player) {
        var season = ServerConfig.INSTANCE.season;
        if (!season.isEnabled() || !season.giveAlmanacOnFirstJoin.getAsBoolean() || player.isSpectator() || player.getData(RECEIVED)) {
            return false;
        }
        player.setData(RECEIVED, true);
        // Com o inventário cheio, cai aos pés do jogador.
        player.getInventory().placeItemBackInInventory(new ItemStack(ALMANAC.get()), Prediction.SERVER_ONLY);
        return true;
    }
}

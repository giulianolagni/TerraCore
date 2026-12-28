package com.terracore.agriculture;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Liga o módulo de agricultura ao jogo: registros e eventos das plantações. */
public final class AgricultureModule {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);

    public static final DeferredItem<CompostItem> COMPOST = ITEMS.registerItem("compost", CompostItem::new);

    private AgricultureModule() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ChunkSoil.ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(AgricultureModule::registerDataMaps);
        modBus.addListener(AgricultureModule::fillCreativeTabs);
        NeoForge.EVENT_BUS.addListener(CropGrowth::onGrow);
        NeoForge.EVENT_BUS.addListener(Harvest::onGrown);
        NeoForge.EVENT_BUS.addListener(Harvest::onDrops);
        NeoForge.EVENT_BUS.addListener(SoilReport::onUseHoe);
        NeoForge.EVENT_BUS.addListener(AgricultureModule::onPlanted);
        NeoForge.EVENT_BUS.addListener(AgricultureModule::onBonemeal);
        NeoForge.EVENT_BUS.addListener(AgricultureModule::onServerStopped);
    }

    private static void registerDataMaps(RegisterDataMapTypesEvent event) {
        event.register(Soils.DEMAND);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(COMPOST);
        }
    }

    private static void onPlanted(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && ServerConfig.INSTANCE.agriculture.isEnabled()
                && CropCalendar.isCrop(event.getPlacedBlock()) && Soils.isFarmland(level.getBlockState(event.getPos().below()))) {
            Soils.onPlanted(level, event.getPos().below());
        }
    }

    /** Fora de época a farinha de osso não faz efeito nem é gasta; senão, ela anularia o calendário. */
    private static void onBonemeal(BonemealEvent event) {
        var config = ServerConfig.INSTANCE.agriculture;
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        if (!(event.getLevel() instanceof ServerLevel level) || !config.isEnabled() || !event.isValidBonemealTarget()
                || !CropCalendar.isCrop(state) || config.outOfSeasonGrowthMultiplier.getAsDouble() >= 1 || CropGrowth.thrives(level, pos, state)) {
            return;
        }
        event.setCanceled(true);
        if (event.getPlayer() != null) {
            event.getPlayer().sendOverlayMessage(Component.translatable("terracore.crop.bonemeal_out_of_season", state.getBlock().getName())
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        Greenhouses.clear();
    }
}

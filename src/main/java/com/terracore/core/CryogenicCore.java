package com.terracore.core;

import com.terracore.TerraCore;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Núcleo criogênico, feito com o que se acha nas cavernas de gelo. Fica em {@code core} porque melhora a caixa de gelo, de
 * {@code food}, e o traje climatizado, de {@code thermal}, que não dependem um do outro.
 */
public final class CryogenicCore {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);

    public static final DeferredItem<Item> ITEM = ITEMS.registerSimpleItem("cryogenic_core",
            properties -> properties.stacksTo(16).rarity(Rarity.UNCOMMON));

    private CryogenicCore() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(CryogenicCore::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(ITEM);
        }
    }
}

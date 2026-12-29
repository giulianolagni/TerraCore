package com.terracore.client;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** O que os outros mods instalados mudam na interface do TerraCore. */
final class OtherMods {
    /** Mods que já mostram o que está na mira. */
    static final List<String> INSPECTORS = List.of("jade", "wthit", "theoneprobe");
    /** Mods que já têm uma lista de itens e receitas. */
    static final List<String> RECIPE_VIEWERS = List.of("jei", "emi", "roughlyenoughitems");

    private OtherMods() {
    }

    /** Se um destes mods está instalado e o jogador quer que ele tome o lugar do nosso. */
    static boolean replaces(List<String> mods, boolean yieldToThem) {
        return replaces(mods, yieldToThem, ModList.get()::isLoaded);
    }

    static boolean replaces(List<String> mods, boolean yieldToThem, Predicate<String> isLoaded) {
        return yieldToThem && mods.stream().anyMatch(isLoaded);
    }

    /** Nome do mod para o jogador, ou o próprio id se ele não estiver na lista. */
    static String nameOf(String modId) {
        return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getDisplayName()).orElse(modId);
    }

    static String modOf(ItemStack stack) {
        return stack.typeHolder().unwrapKey().map(key -> key.identifier().getNamespace()).orElse("minecraft");
    }
}

package com.terracore.client;

import com.terracore.guide.Bookmarks;
import com.terracore.guide.GuideIndex;
import com.terracore.guide.GuideReceiver;
import com.terracore.guide.GuideSearch;
import com.terracore.guide.RecipeIndexPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.jspecify.annotations.Nullable;

/** Dados do guia no cliente: o índice recebido, a lista de todos os itens, a busca e os favoritos. */
final class ClientGuide {
    private static final String BOOKMARKS_FILE = "terracore-bookmarks.json";

    private static final GuideReceiver RECEIVER = new GuideReceiver();
    private static GuideIndex index = GuideIndex.EMPTY;
    private static @Nullable Bookmarks bookmarks;

    /** Os itens com os textos no idioma atual, montados no primeiro uso. */
    private static @Nullable List<Listed> items;
    private static String itemsLanguage = "";
    private static String query = "";
    private static @Nullable List<ItemStack> found;

    private record Listed(ItemStack stack, GuideSearch.Entry entry) {
    }

    private ClientGuide() {
    }

    static void receive(RecipeIndexPayload payload) {
        if (Minecraft.getInstance().level != null) {
            RECEIVER.accept(payload, Minecraft.getInstance().level.registryAccess()).ifPresent(received -> index = received);
        }
    }

    static void clear() {
        RECEIVER.clear();
        index = GuideIndex.EMPTY;
        items = null;
        found = null;
    }

    /** A busca por tag depende delas, que chegam depois de entrar no mundo e a cada {@code /reload}. */
    static void onTagsUpdated(TagsUpdatedEvent.ClientPacketReceived event) {
        items = null;
        found = null;
    }

    static GuideIndex index() {
        return index;
    }

    static Bookmarks bookmarks() {
        if (bookmarks == null) {
            bookmarks = Bookmarks.load(FMLPaths.CONFIGDIR.get().resolve(BOOKMARKS_FILE));
        }
        return bookmarks;
    }

    /** Os favoritos que existem nesta instalação. */
    static List<ItemStack> pinned() {
        return bookmarks().items().stream().map(BuiltInRegistries.ITEM::getOptional).flatMap(item -> item.stream()).map(ItemStack::new).toList();
    }

    static boolean togglePin(ItemStack stack) {
        return bookmarks().toggle(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    static String query() {
        return query;
    }

    static void search(String text) {
        if (!text.equals(query)) {
            query = text;
            found = null;
        }
    }

    /** Os itens que atendem à busca atual. */
    static List<ItemStack> found() {
        List<Listed> all = items();
        if (found == null) {
            GuideSearch search = new GuideSearch(query);
            found = all.stream().filter(listed -> search.matches(listed.entry)).map(Listed::stack).toList();
        }
        return found;
    }

    private static List<Listed> items() {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (items == null || !Objects.equals(language, itemsLanguage)) {
            itemsLanguage = language;
            found = null;
            items = list();
        }
        return items;
    }

    private static List<Listed> list() {
        List<Listed> listed = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR || Minecraft.getInstance().level == null || !item.isEnabled(Minecraft.getInstance().level.enabledFeatures())) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            String mod = OtherMods.modOf(stack);
            listed.add(new Listed(stack, GuideSearch.Entry.of(stack.getHoverName().getString(), mod, OtherMods.nameOf(mod),
                    stack.typeHolder().tags().map(tag -> tag.location().toString()).toList())));
        }
        return listed;
    }

    /** A dica normal do item e, no fim, de que mod ele é. */
    static List<Component> tooltip(ItemStack stack) {
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
        lines.add(Component.translatable("terracore.guide.mod", OtherMods.nameOf(OtherMods.modOf(stack))).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        return lines;
    }

    static Identifier idOf(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }
}

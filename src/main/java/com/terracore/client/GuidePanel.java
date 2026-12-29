package com.terracore.client;

import com.terracore.config.ClientConfig;
import com.terracore.config.section.RecipeGuideConfig;
import com.terracore.guide.CheatItemPayload;
import com.terracore.guide.CheatMode;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * TerraRecipes ao lado dos inventários: a lista de itens com a busca à direita e os favoritos à esquerda.
 *
 * <p>Tudo passa pelos eventos de tela do NeoForge. Os cliques no painel são cancelados ao apertar e ao soltar: para o
 * inventário, um clique fora dele larga no chão o item que o jogador segura.
 */
final class GuidePanel {
    private static final int BUTTON_WIDTH = 16;
    private static final int MAX_QUERY = 64;

    /** O painel da tela aberta. Só existe um inventário por vez. */
    private static @Nullable GuidePanel current;
    /** As páginas e o modo de pegar itens valem para a próxima tela aberta. */
    private static int page;
    private static int pinnedPage;
    private static boolean cheating;

    private final AbstractContainerScreen<?> screen;
    private final EditBox search;
    private final Button previous;
    private final Button next;
    private final Button cheat;
    private final List<AbstractWidget> widgets;
    private @Nullable GuideLayout list;
    private @Nullable GuideLayout pins;
    private boolean pressed;

    private GuidePanel(AbstractContainerScreen<?> screen) {
        this.screen = screen;
        Component searchLabel = Component.translatable("terracore.guide.search");
        this.search = new EditBox(screen.getFont(), 0, 0, 0, GuideLayout.BAR_HEIGHT - 2, searchLabel);
        this.search.setMaxLength(MAX_QUERY);
        this.search.setHint(searchLabel.copy().withStyle(EditBox.SEARCH_HINT_STYLE));
        this.search.setTooltip(Tooltip.create(Component.translatable("terracore.guide.search.tooltip")));
        this.search.setValue(ClientGuide.query());
        this.search.setResponder(text -> {
            if (!text.equals(ClientGuide.query())) {
                page = 0;
                ClientGuide.search(text);
            }
        });
        this.previous = button(Component.literal("<"), Component.translatable("terracore.guide.previous_page"), button -> turn(-1));
        this.next = button(Component.literal(">"), Component.translatable("terracore.guide.next_page"), button -> turn(1));
        this.cheat = button(Component.literal("★"), Component.translatable("terracore.guide.cheat"), button -> cheating = !cheating);
        this.widgets = List.of(this.search, this.previous, this.next, this.cheat);
    }

    private static Button button(Component label, Component description, Button.OnPress action) {
        return Button.builder(label, action).size(BUTTON_WIDTH, GuideLayout.BAR_HEIGHT - 2).tooltip(Tooltip.create(description))
                .createNarration(narration -> description.copy()).build();
    }

    static void register(IEventBus bus) {
        bus.addListener(GuidePanel::onInit);
        bus.addListener(GuidePanel::onClosing);
        bus.addListener(GuidePanel::onForeground);
        bus.addListener(GuidePanel::onEffects);
        // Antes dos outros mods, porque o painel fica por cima do que estiver ali.
        bus.addListener(EventPriority.HIGH, GuidePanel::onMousePressed);
        bus.addListener(EventPriority.HIGH, GuidePanel::onMouseReleased);
        bus.addListener(EventPriority.HIGH, GuidePanel::onMouseDragged);
        bus.addListener(EventPriority.HIGH, GuidePanel::onScroll);
        bus.addListener(EventPriority.HIGH, GuidePanel::onKeyPressed);
        bus.addListener(EventPriority.HIGH, GuidePanel::onCharTyped);
        bus.addListener(EventPriority.HIGH, GuidePanel::onPreedit);
    }

    private static boolean isReplaced() {
        return OtherMods.replaces(OtherMods.RECIPE_VIEWERS, ClientConfig.INSTANCE.recipes.disableWithJei.getAsBoolean());
    }

    static boolean isEnabled() {
        return ClientConfig.INSTANCE.recipes.isEnabled() && !isReplaced();
    }

    private static @Nullable GuidePanel of(Screen screen) {
        return current != null && current.screen == screen ? current : null;
    }

    /** Se o inventário aberto, mesmo por baixo da tela de receitas, mostra este menu. */
    static boolean isOver(AbstractContainerMenu menu) {
        return current != null && current.screen.getMenu() == menu;
    }

    /** Se a lista ou os favoritos ocupam este lado da tela, onde o HUD apareceria por baixo deles. */
    static boolean occupies(boolean right) {
        return current != null && (right ? current.list : current.pins) != null;
    }

    private static void onInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen && Minecraft.getInstance().player != null) {
            current = new GuidePanel(screen);
            current.widgets.forEach(event::addListener);
            current.arrange();
        }
    }

    private static void onClosing(ScreenEvent.Closing event) {
        if (of(event.getScreen()) != null) {
            current = null;
        }
    }

    /** Refaz o lugar de tudo. O livro de receitas do jogo empurra o inventário sem avisar, então isto roda a cada quadro. */
    private void arrange() {
        this.list = null;
        this.pins = null;
        if (isEnabled()) {
            RecipeGuideConfig config = ClientConfig.INSTANCE.recipes;
            int right = this.screen.getLeftPos() + this.screen.getImageWidth() + (this.showsEffects() ? GuideLayout.EFFECTS_WIDTH : 0);
            this.list = GuideLayout.right(this.screen.width, this.screen.height, right, config.panelWidth.getAsDouble());
            // Fora do centro, o inventário divide a esquerda com o livro de receitas do jogo.
            boolean centered = this.screen.getLeftPos() == (this.screen.width - this.screen.getImageWidth()) / 2;
            if (config.showBookmarks.getAsBoolean() && centered && !ClientGuide.bookmarks().items().isEmpty()) {
                this.pins = GuideLayout.left(this.screen.height, this.screen.getLeftPos(), config.panelWidth.getAsDouble(), this.screen.width);
            }
        }
        this.widgets.forEach(widget -> widget.setVisible(this.list != null));
        if (this.list == null) {
            this.releaseFocus();
            return;
        }
        boolean cheatAllowed = isCheatAllowed();
        this.cheat.setVisible(cheatAllowed);
        this.previous.setPosition(this.list.x(), GuideLayout.MARGIN);
        this.next.setPosition(this.list.right() - BUTTON_WIDTH, GuideLayout.MARGIN);
        int bottom = this.list.bottom() + 3;
        this.search.setPosition(this.list.x() + 1, bottom);
        this.search.setWidth(this.list.width() - 2 - (cheatAllowed ? BUTTON_WIDTH + 2 : 0));
        this.cheat.setPosition(this.list.right() - BUTTON_WIDTH, bottom);
        int pages = this.list.pages(ClientGuide.found().size());
        page = Math.clamp(page, 0, pages - 1);
        this.previous.active = pages > 1;
        this.next.active = pages > 1;
    }

    private boolean showsEffects() {
        return this.screen.showsActiveEffects() && this.screen.getMinecraft().player != null && !this.screen.getMinecraft().player.getActiveEffects().isEmpty();
    }

    private void releaseFocus() {
        if (this.screen.getFocused() != null && this.widgets.contains(this.screen.getFocused())) {
            this.screen.setFocused(null);
        }
    }

    private static boolean isCheatAllowed() {
        return Minecraft.getInstance().player != null && CheatMode.isAllowed(Minecraft.getInstance().player);
    }

    /** Vira a página da lista, voltando ao começo depois da última. */
    private static void turn(int step) {
        if (current != null && current.list != null) {
            page = Math.floorMod(page + step, current.list.pages(ClientGuide.found().size()));
        }
    }

    /** Deixa os efeitos de poção no modo estreito, para sobrar espaço à lista. */
    private static void onEffects(ScreenEvent.RenderInventoryMobEffects event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel != null && panel.list != null) {
            event.setCompact(true);
        }
    }

    private static void onForeground(ScreenEvent.Render.Foreground event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel != null) {
            panel.arrange();
            panel.draw(event.getGuiGraphics());
        }
    }

    private void draw(GuiGraphicsExtractor graphics) {
        if (this.list != null) {
            List<ItemStack> found = ClientGuide.found();
            GuideStyle.panel(graphics, this.list.x() - 2, this.list.y() - 1, this.list.width() + 4, this.list.bottom() - this.list.y() + 2, GuideStyle.SIDE_PANEL);
            graphics.centeredText(this.screen.getFont(), Component.translatable("terracore.guide.page", page + 1, this.list.pages(found.size())),
                    this.list.x() + this.list.width() / 2, GuideLayout.MARGIN + 3, GuideStyle.TEXT);
            if (cheating && isCheatAllowed()) {
                graphics.outline(this.cheat.getX() - 1, this.cheat.getY() - 1, BUTTON_WIDTH + 2, GuideLayout.BAR_HEIGHT, 0xFFFFD75E);
            }
            this.drawItems(graphics, this.list, found, page);
        }
        if (this.pins != null) {
            List<ItemStack> pinned = ClientGuide.pinned();
            pinnedPage = Math.clamp(pinnedPage, 0, this.pins.pages(pinned.size()) - 1);
            graphics.text(this.screen.getFont(), Component.translatable("terracore.guide.bookmarks"), this.pins.x(), GuideLayout.MARGIN + 3, GuideStyle.TEXT);
            this.drawItems(graphics, this.pins, pinned, pinnedPage);
        }
    }

    private void drawItems(GuiGraphicsExtractor graphics, GuideLayout layout, List<ItemStack> stacks, int shownPage) {
        int hovered = layout.cellAt(graphics.mouseX(), graphics.mouseY());
        int first = shownPage * layout.capacity();
        for (int cell = 0; cell < layout.capacity() && first + cell < stacks.size(); cell++) {
            ItemStack stack = stacks.get(first + cell);
            if (cell == hovered) {
                GuideStyle.highlight(graphics, layout.cellX(cell), layout.cellY(cell), GuideStyle.HOVER);
                graphics.setComponentTooltipForNextFrame(this.screen.getFont(), this.tooltip(stack), graphics.mouseX(), graphics.mouseY());
            }
            graphics.fakeItem(stack, layout.cellX(cell) + 1, layout.cellY(cell) + 1);
        }
    }

    private List<Component> tooltip(ItemStack stack) {
        List<Component> lines = ClientGuide.tooltip(stack);
        if (cheating && isCheatAllowed()) {
            lines.add(Component.translatable("terracore.guide.cheat.hint").withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }

    private static @Nullable ItemStack stackAt(@Nullable GuideLayout layout, List<ItemStack> stacks, int shownPage, double mouseX, double mouseY) {
        int cell = layout == null ? -1 : layout.cellAt(mouseX, mouseY);
        int position = cell < 0 ? -1 : shownPage * layout.capacity() + cell;
        return position < 0 || position >= stacks.size() ? null : stacks.get(position);
    }

    /** Item do painel sob o mouse. */
    private @Nullable ItemStack listedAt(double mouseX, double mouseY) {
        @Nullable ItemStack listed = stackAt(this.list, ClientGuide.found(), page, mouseX, mouseY);
        return listed != null ? listed : stackAt(this.pins, ClientGuide.pinned(), pinnedPage, mouseX, mouseY);
    }

    private boolean covers(double mouseX, double mouseY) {
        return this.list != null && this.list.contains(mouseX, mouseY) || this.pins != null && this.pins.cellAt(mouseX, mouseY) >= 0;
    }

    private static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel == null) {
            return;
        }
        MouseButtonEvent mouse = event.getMouseButtonEvent();
        panel.pressed = panel.covers(mouse.x(), mouse.y());
        if (!panel.pressed) {
            panel.releaseFocus();
            return;
        }
        event.setCanceled(true);
        panel.click(mouse, event.isDoubleClick());
    }

    private void click(MouseButtonEvent mouse, boolean doubleClick) {
        for (AbstractWidget widget : this.widgets) {
            if (widget.mouseClicked(mouse, doubleClick)) {
                this.screen.setFocused(widget == this.search ? widget : null);
                return;
            }
        }
        this.releaseFocus();
        @Nullable ItemStack stack = this.listedAt(mouse.x(), mouse.y());
        if (stack == null || !mouse.isLeftMouse() && !mouse.isRightMouse()) {
            return;
        }
        if (cheating && isCheatAllowed()) {
            ClientPacketDistributor.sendToServer(new CheatItemPayload(stack.typeHolder(), mouse.isLeftMouse()));
        } else {
            GuideScreen.open(stack, mouse.isRightMouse());
        }
    }

    private static void onMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel != null && panel.pressed) {
            panel.pressed = false;
            panel.search.mouseReleased(event.getMouseButtonEvent());
            event.setCanceled(true);
        }
    }

    /** Selecionar texto na busca. O resto do painel não se arrasta. */
    private static void onMouseDragged(ScreenEvent.MouseDragged.Pre event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel != null && panel.pressed) {
            if (panel.search.isFocused()) {
                panel.search.mouseDragged(event.getMouseButtonEvent(), event.getDragX(), event.getDragY());
            }
            event.setCanceled(true);
        }
    }

    private static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel == null || event.getScrollDeltaY() == 0 || !panel.covers(event.getMouseX(), event.getMouseY())) {
            return;
        }
        int step = event.getScrollDeltaY() > 0 ? -1 : 1;
        if (panel.pins != null && panel.pins.cellAt(event.getMouseX(), event.getMouseY()) >= 0) {
            pinnedPage = Math.floorMod(pinnedPage + step, panel.pins.pages(ClientGuide.pinned().size()));
        } else {
            turn(step);
        }
        event.setCanceled(true);
    }

    private static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel != null && panel.keyPressed(event.getKeyEvent())) {
            event.setCanceled(true);
        }
    }

    private boolean keyPressed(KeyEvent key) {
        if (this.search.isFocused()) {
            // Enquanto se digita, nenhuma tecla pode chegar ao inventário: E o fecharia e Q jogaria itens fora.
            if (key.isEscape()) {
                this.releaseFocus();
            } else {
                this.search.keyPressed(key);
            }
            return true;
        }
        if (this.screen.isInputCaptured()) {
            return false;
        }
        if (TerraCoreKeys.TOGGLE_GUIDE.isActiveAndMatches(key)) {
            if (isReplaced()) {
                return false;
            }
            ClientConfig.INSTANCE.recipes.enabled.set(!ClientConfig.INSTANCE.recipes.isEnabled());
            ClientConfig.INSTANCE.recipes.enabled.save();
            return true;
        }
        if (!isEnabled()) {
            return false;
        }
        @Nullable ItemStack stack = this.stackUnderMouse();
        return stack != null && useKey(key, stack);
    }

    /** As teclas que valem sobre um item, na lista, no inventário e na tela de receitas. */
    static boolean useKey(KeyEvent key, ItemStack stack) {
        if (TerraCoreKeys.BOOKMARK.isActiveAndMatches(key)) {
            ClientGuide.togglePin(stack);
        } else if (TerraCoreKeys.SHOW_RECIPES.isActiveAndMatches(key)) {
            GuideScreen.open(stack, false);
        } else if (TerraCoreKeys.SHOW_USES.isActiveAndMatches(key)) {
            GuideScreen.open(stack, true);
        } else {
            return false;
        }
        return true;
    }

    private @Nullable ItemStack stackUnderMouse() {
        Minecraft minecraft = this.screen.getMinecraft();
        double mouseX = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        double mouseY = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
        if (this.covers(mouseX, mouseY)) {
            return this.listedAt(mouseX, mouseY);
        }
        @Nullable Slot slot = this.screen.getRawHoveredSlot();
        return slot == null || !slot.hasItem() ? null : slot.getItem();
    }

    /** O inventário criativo só repassa as letras em abas com busca, então elas vão direto para o campo. */
    private static void onCharTyped(ScreenEvent.CharacterTyped.Pre event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel != null && panel.search.isFocused()) {
            panel.search.charTyped(event.getCharacterEvent());
            event.setCanceled(true);
        }
    }

    private static void onPreedit(ScreenEvent.Preedit.Pre event) {
        @Nullable GuidePanel panel = of(event.getScreen());
        if (panel != null && panel.search.isFocused()) {
            panel.search.preeditUpdated(event.getPreeditEvent());
            event.setCanceled(true);
        }
    }
}

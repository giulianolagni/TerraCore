package com.terracore.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.terracore.core.Durations;
import com.terracore.guide.GuideCategory;
import com.terracore.guide.GuideRecipe;
import com.terracore.guide.IngredientMatcher;
import com.terracore.guide.TransferRecipePayload;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Receitas e usos de um item, com uma aba por mecânica. É uma camada sobre o inventário aberto, que continua aberto no
 * servidor, para que o botão {@code +} possa preencher a bancada.
 */
final class GuideScreen extends Screen {
    private static final Identifier ARROW = Identifier.withDefaultNamespace("container/furnace/burn_progress");
    private static final int ARROW_WIDTH = 24;
    private static final int ARROW_HEIGHT = 16;

    private static final int CELL = GuideLayout.CELL;
    private static final int WIDTH = 216;
    private static final int MAX_HEIGHT = 236;
    private static final int PADDING = 8;
    private static final int TAB = 22;
    private static final int VISIBLE_TABS = 8;
    private static final int TITLE_HEIGHT = 25;
    private static final int BUTTON = 14;
    private static final int LINE_HEIGHT = 10;
    private static final int RECIPE_GAP = 8;

    /** O que está sendo consultado. */
    private record View(ItemStack stack, boolean uses, Map<GuideCategory, List<GuideRecipe>> recipes) {
    }

    /** Uma receita já posicionada na página atual. */
    private record Placed(GuideRecipe recipe, int x, int y, List<FormattedCharSequence> notes, BitSet missing) {
    }

    private final Deque<View> history = new ArrayDeque<>();
    private View view;
    private GuideCategory category;
    private int firstTab;
    private int page;
    private List<GuideRecipe> recipes = List.of();
    private List<List<Integer>> pages = List.of();
    private List<Placed> placed = List.of();
    private int left;
    private int top;
    private int panelHeight;

    private GuideScreen(View view) {
        super(Component.translatable("terracore.guide.title"));
        this.view = view;
        this.category = view.recipes.keySet().iterator().next();
    }

    /** Mostra as receitas ou os usos do item. Sem nenhuma página, nada acontece. */
    static void open(ItemStack stack, boolean uses) {
        Item item = stack.getItem();
        View view = new View(stack.copyWithCount(1), uses, uses ? ClientGuide.index().usesOf(item) : ClientGuide.index().recipesFor(item));
        if (view.recipes.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof GuideScreen screen) {
            screen.history.push(screen.view);
            screen.show(view);
        } else {
            minecraft.gui.pushScreenLayer(new GuideScreen(view));
        }
    }

    private void show(View next) {
        this.view = next;
        this.category = next.recipes.keySet().iterator().next();
        this.firstTab = 0;
        this.page = 0;
        this.rebuildWidgets();
    }

    private void select(GuideCategory selected) {
        this.category = selected;
        this.page = 0;
        this.rebuildWidgets();
    }

    @Override
    protected void init() {
        this.panelHeight = Math.min(MAX_HEIGHT, this.height - 2 * GuideLayout.MARGIN);
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - this.panelHeight) / 2;
        this.recipes = this.view.recipes.get(this.category);
        List<Integer> heights = this.recipes.stream().map(recipe -> this.heightOf(recipe) + RECIPE_GAP).toList();
        this.pages = GuidePages.paginate(heights, this.contentBottom() - this.contentTop() + RECIPE_GAP);
        this.page = Math.clamp(this.page, 0, this.pages.size() - 1);
        this.addNavigation();
        this.placeRecipes();
    }

    private int contentTop() {
        return this.top + PADDING + TAB + TITLE_HEIGHT;
    }

    private int contentBottom() {
        return this.top + this.panelHeight - PADDING - BUTTON - 4;
    }

    private void addNavigation() {
        int bottom = this.top + this.panelHeight - PADDING - BUTTON;
        Button previous = this.button("terracore.guide.previous_page", Component.literal("<"), this.left + PADDING, bottom, button -> this.turn(-1));
        Button next = this.button("terracore.guide.next_page", Component.literal(">"), this.left + WIDTH - PADDING - BUTTON, bottom, button -> this.turn(1));
        previous.active = this.pages.size() > 1;
        next.active = this.pages.size() > 1;
        if (this.view.recipes.size() > VISIBLE_TABS) {
            Button before = this.button("terracore.guide.previous_tabs", Component.literal("<"), this.left + 2, this.top + PADDING, button -> this.moveTabs(-1));
            Button after = this.button("terracore.guide.next_tabs", Component.literal(">"), this.left + WIDTH - BUTTON - 2, this.top + PADDING, button -> this.moveTabs(1));
            before.active = this.firstTab > 0;
            after.active = this.firstTab + VISIBLE_TABS < this.view.recipes.size();
        }
    }

    private Button button(String description, Component label, int x, int y, Button.OnPress action) {
        Component text = Component.translatable(description);
        return this.addRenderableWidget(Button.builder(label, action).bounds(x, y, BUTTON, BUTTON).tooltip(Tooltip.create(text))
                .createNarration(narration -> text.copy()).build());
    }

    private void moveTabs(int step) {
        this.firstTab = Math.clamp(this.firstTab + step, 0, Math.max(0, this.view.recipes.size() - VISIBLE_TABS));
        this.rebuildWidgets();
    }

    private void turn(int step) {
        this.page = Math.floorMod(this.page + step, this.pages.size());
        this.rebuildWidgets();
    }

    private List<Component> notesOf(GuideRecipe recipe) {
        List<Component> notes = new ArrayList<>();
        if (recipe.ticks() > 0) {
            notes.add(Component.translatable("terracore.guide.time", Durations.describe(recipe.ticks())));
        }
        if (recipe.experience() > 0) {
            notes.add(Component.translatable("terracore.guide.experience", String.format(Locale.ROOT, "%.2f", recipe.experience())));
        }
        notes.addAll(recipe.notes());
        return notes;
    }

    private List<FormattedCharSequence> wrappedNotes(GuideRecipe recipe) {
        return this.notesOf(recipe).stream().flatMap(note -> this.font.split(note, WIDTH - 2 * PADDING).stream()).toList();
    }

    private int heightOf(GuideRecipe recipe) {
        return GuidePages.rows(recipe) * CELL + this.wrappedNotes(recipe).size() * LINE_HEIGHT + 2;
    }

    private void placeRecipes() {
        List<Placed> shown = new ArrayList<>();
        @Nullable AbstractCraftingMenu menu = this.openGrid();
        int y = this.contentTop();
        for (int index : this.pages.isEmpty() ? List.<Integer>of() : this.pages.get(this.page)) {
            GuideRecipe recipe = this.recipes.get(index);
            BitSet missing = new BitSet();
            if (menu != null && recipe.transferable() && recipe.fits(menu.getGridWidth(), menu.getGridHeight())) {
                missing = missing(recipe, menu);
                this.addTransferButton(recipe, menu, missing, y);
            }
            shown.add(new Placed(recipe, this.left + PADDING, y, this.wrappedNotes(recipe), missing));
            y += this.heightOf(recipe) + RECIPE_GAP;
        }
        this.placed = shown;
    }

    /** A bancada ou a grade 2x2 do inventário que está aberta por baixo. O inventário criativo não tem uma. */
    private @Nullable AbstractCraftingMenu openGrid() {
        return this.minecraft.player != null && this.minecraft.player.containerMenu instanceof AbstractCraftingMenu menu
                && GuidePanel.isOver(menu) ? menu : null;
    }

    private void addTransferButton(GuideRecipe recipe, AbstractCraftingMenu menu, BitSet missing, int y) {
        Button button = Button.builder(Component.literal("+"), pressed -> this.transfer(recipe, menu))
                .bounds(this.left + WIDTH - PADDING - BUTTON, y + CELL, BUTTON, BUTTON)
                .tooltip(Tooltip.create(missing.isEmpty() ? Component.translatable("terracore.guide.transfer")
                        : Component.translatable("terracore.guide.transfer.missing", missingNames(recipe, missing)).withStyle(ChatFormatting.RED)))
                .createNarration(narration -> Component.translatable("terracore.guide.transfer")).build();
        button.active = missing.isEmpty();
        this.addRenderableWidget(button);
    }

    /** Um exemplo de cada ingrediente que falta, sem repetir. */
    private static Component missingNames(GuideRecipe recipe, BitSet missing) {
        return ComponentUtils.formatList(missing.stream().mapToObj(input -> recipe.inputs().get(input).getFirst().create().getHoverName())
                .distinct().toList(), Component.literal(", "), name -> name);
    }

    /** Espaços da receita que o jogador não consegue preencher com o que tem no inventário e na bancada. */
    private static BitSet missing(GuideRecipe recipe, AbstractCraftingMenu menu) {
        Map<Item, Integer> available = new HashMap<>();
        Inventory inventory = Minecraft.getInstance().player.getInventory();
        inventory.getNonEquipmentItems().forEach(stack -> count(available, stack));
        menu.getInputGridSlots().stream().map(Slot::getItem).forEach(stack -> count(available, stack));
        List<Integer> used = new ArrayList<>();
        for (int input = 0; input < recipe.inputs().size(); input++) {
            if (!recipe.inputs().get(input).isEmpty()) {
                used.add(input);
            }
        }
        BitSet lacking = IngredientMatcher.missing(used.stream().map(input -> recipe.inputs().get(input).stream().map(option -> option.item().value())
                .collect(Collectors.toSet())).toList(), available);
        BitSet missing = new BitSet();
        lacking.stream().forEach(ingredient -> missing.set(used.get(ingredient)));
        return missing;
    }

    /** A bancada do jogo não aceita itens danificados, encantados ou renomeados pelo preenchimento automático. */
    private static void count(Map<Item, Integer> available, ItemStack stack) {
        if (!stack.isEmpty() && Inventory.isUsableForCrafting(stack)) {
            available.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
    }

    private void transfer(GuideRecipe recipe, AbstractCraftingMenu menu) {
        ClientPacketDistributor.sendToServer(new TransferRecipePayload(menu.containerId, recipe.id(), this.minecraft.hasShiftDown()));
        this.minecraft.gui.popScreenLayer();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        this.extractTransparentBackground(graphics);
        GuideStyle.panel(graphics, this.left, this.top, WIDTH, this.panelHeight, GuideStyle.PANEL);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        this.drawTabs(graphics);
        Component title = Component.translatable(this.view.uses ? "terracore.guide.uses_of" : "terracore.guide.recipes_for", this.view.stack.getHoverName());
        FormattedCharSequence line = this.font.split(title, WIDTH - 2 * PADDING).getFirst();
        graphics.centeredText(this.font, line, this.left + WIDTH / 2, this.top + PADDING + TAB, GuideStyle.TEXT);
        graphics.centeredText(this.font, this.category.title(), this.left + WIDTH / 2, this.top + PADDING + TAB + LINE_HEIGHT, GuideStyle.MUTED);
        graphics.centeredText(this.font, Component.translatable("terracore.guide.page", this.page + 1, this.pages.size()), this.left + WIDTH / 2,
                this.top + this.panelHeight - PADDING - BUTTON + 3, GuideStyle.MUTED);
        this.placed.forEach(recipe -> this.draw(graphics, recipe));
        @Nullable ItemStack hovered = this.stackAt(graphics.mouseX(), graphics.mouseY());
        if (hovered != null) {
            graphics.setComponentTooltipForNextFrame(this.font, ClientGuide.tooltip(hovered), graphics.mouseX(), graphics.mouseY());
        }
    }

    private List<GuideCategory> visibleTabs() {
        return this.view.recipes.keySet().stream().skip(this.firstTab).limit(VISIBLE_TABS).toList();
    }

    private int tabX(int tab, int count) {
        return this.left + (WIDTH - count * TAB) / 2 + tab * TAB;
    }

    private void drawTabs(GuiGraphicsExtractor graphics) {
        List<GuideCategory> tabs = this.visibleTabs();
        for (int tab = 0; tab < tabs.size(); tab++) {
            int x = this.tabX(tab, tabs.size());
            int y = this.top + 4;
            boolean hovered = this.tabAt(graphics.mouseX(), graphics.mouseY()) == tabs.get(tab);
            if (tabs.get(tab) == this.category) {
                GuideStyle.panel(graphics, x, y, TAB - 2, TAB - 2, 0xFF33463A);
            } else if (hovered) {
                graphics.fill(x, y, x + TAB - 2, y + TAB - 2, GuideStyle.HOVER);
            }
            graphics.fakeItem(tabs.get(tab).icon(), x + 2, y + 2);
            if (hovered) {
                graphics.setTooltipForNextFrame(tabs.get(tab).title(), graphics.mouseX(), graphics.mouseY());
            }
        }
    }

    private @Nullable GuideCategory tabAt(double mouseX, double mouseY) {
        List<GuideCategory> tabs = this.visibleTabs();
        int first = this.tabX(0, tabs.size());
        if (mouseY < this.top + 4 || mouseY >= this.top + 2 + TAB || mouseX < first || mouseX >= first + tabs.size() * TAB) {
            return null;
        }
        return tabs.get((int) ((mouseX - first) / TAB));
    }

    private int outputX(Placed recipe) {
        return recipe.x + GuidePages.columns(recipe.recipe) * CELL + ARROW_WIDTH + 12;
    }

    private void draw(GuiGraphicsExtractor graphics, Placed placed) {
        GuideRecipe recipe = placed.recipe;
        this.forEachSlot(placed, (options, input, x, y) -> {
            GuideStyle.slot(graphics, x, y);
            if (!options.isEmpty()) {
                GuideStyle.item(graphics, this.font, options.get(this.shown(recipe).in(options)).create(), x, y);
                if (input >= 0 && placed.missing.get(input)) {
                    GuideStyle.highlight(graphics, x, y, GuideStyle.MISSING);
                }
                if (GuideStyle.isInCell(graphics.mouseX(), graphics.mouseY(), x, y)) {
                    GuideStyle.highlight(graphics, x, y, GuideStyle.HOVER);
                }
            }
        });
        int rows = GuidePages.rows(recipe);
        if (!recipe.outputs().isEmpty()) {
            graphics.blitSprite(GuiPipeline.TEXTURED, ARROW, placed.x + GuidePages.columns(recipe) * CELL + 6, placed.y + (rows * CELL - ARROW_HEIGHT) / 2,
                    ARROW_WIDTH, ARROW_HEIGHT);
        }
        int y = placed.y + rows * CELL + 3;
        for (FormattedCharSequence note : placed.notes) {
            graphics.text(this.font, note, placed.x, y, GuideStyle.MUTED);
            y += LINE_HEIGHT;
        }
    }

    @FunctionalInterface
    private interface SlotVisitor {
        /** @param input posição do ingrediente, ou -1 em um resultado */
        void visit(List<ItemStackTemplate> options, int input, int x, int y);
    }

    private void forEachSlot(Placed placed, SlotVisitor visitor) {
        GuideRecipe recipe = placed.recipe;
        int columns = GuidePages.columns(recipe);
        int rows = GuidePages.rows(recipe);
        List<List<ItemStackTemplate>> cells = new ArrayList<>();
        int[] inputs = new int[columns * rows];
        for (int cell = 0; cell < columns * rows; cell++) {
            cells.add(List.of());
            inputs[cell] = -1;
        }
        for (int input = 0; input < recipe.inputs().size(); input++) {
            int cell = GuidePages.cell(recipe, input);
            cells.set(cell, recipe.inputs().get(input));
            inputs[cell] = input;
        }
        boolean fullGrid = recipe.category() == GuideCategory.CRAFTING;
        for (int cell = 0; cell < cells.size(); cell++) {
            if (fullGrid || inputs[cell] >= 0) {
                visitor.visit(cells.get(cell), inputs[cell], placed.x + cell % columns * CELL, placed.y + cell / columns * CELL);
            }
        }
        int outputRows = Math.ceilDiv(recipe.outputs().size(), GuidePages.OUTPUT_COLUMNS);
        int outputY = placed.y + (rows - outputRows) * CELL / 2;
        for (int output = 0; output < recipe.outputs().size(); output++) {
            visitor.visit(recipe.outputs().get(output), -1, this.outputX(placed) + output % GuidePages.OUTPUT_COLUMNS * CELL,
                    outputY + output / GuidePages.OUTPUT_COLUMNS * CELL);
        }
    }

    private GuidePages.Shown shown(GuideRecipe recipe) {
        for (List<ItemStackTemplate> options : this.view.uses ? recipe.inputs() : recipe.outputs()) {
            for (int option = 0; option < options.size(); option++) {
                if (this.view.stack.is(options.get(option).item())) {
                    return new GuidePages.Shown(options, option, Util.getMillis());
                }
            }
        }
        return new GuidePages.Shown(null, 0, Util.getMillis());
    }

    private @Nullable ItemStack stackAt(double mouseX, double mouseY) {
        ItemStack[] found = new ItemStack[1];
        for (Placed recipe : this.placed) {
            this.forEachSlot(recipe, (options, input, x, y) -> {
                if (!options.isEmpty() && GuideStyle.isInCell(mouseX, mouseY, x, y)) {
                    found[0] = options.get(this.shown(recipe.recipe).in(options)).create();
                }
            });
        }
        return found[0];
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        @Nullable GuideCategory tab = this.tabAt(event.x(), event.y());
        if (tab != null) {
            this.select(tab);
            return true;
        }
        @Nullable ItemStack stack = this.stackAt(event.x(), event.y());
        if (stack != null && (event.isLeftMouse() || event.isRightMouse())) {
            open(stack, event.isRightMouse());
            return true;
        }
        boolean outside = event.x() < this.left || event.x() >= this.left + WIDTH || event.y() < this.top || event.y() >= this.top + this.panelHeight;
        if (outside) {
            this.onClose();
        }
        return outside;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || this.pages.size() < 2) {
            return false;
        }
        this.turn(scrollY > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_BACKSPACE -> {
                if (this.history.isEmpty()) {
                    this.onClose();
                } else {
                    this.show(this.history.pop());
                }
                return true;
            }
            case InputConstants.KEY_PAGEUP -> {
                this.turn(-1);
                return true;
            }
            case InputConstants.KEY_PAGEDOWN -> {
                this.turn(1);
                return true;
            }
            default -> {
            }
        }
        double mouseX = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
        double mouseY = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
        @Nullable ItemStack stack = this.stackAt(mouseX, mouseY);
        if (stack != null && GuidePanel.useKey(event, stack)) {
            return true;
        }
        // Como nos inventários, a tecla que os abre também fecha.
        if (this.minecraft.options.keyInventory.isActiveAndMatches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Volta ao inventário que está por baixo. */
    @Override
    public void onClose() {
        this.minecraft.gui.popScreenLayer();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

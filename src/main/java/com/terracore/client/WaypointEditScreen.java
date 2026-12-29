package com.terracore.client;

import com.terracore.atlas.AtlasDimensions;
import com.terracore.atlas.Waypoint;
import com.terracore.atlas.WaypointIcon;
import com.terracore.atlas.WaypointShare;
import com.terracore.atlas.WaypointSharing;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/** Cria ou muda um marcador: nome, ícone, cor, lugar e se aparece. */
final class WaypointEditScreen extends Screen {
    private static final int WIDTH = 236;
    private static final int HEIGHT = 182;
    private static final int PADDING = 8;
    private static final int CELL = 20;
    private static final int CELL_SIZE = 18;
    private static final int BUTTON_HEIGHT = 20;
    private static final int MAX_COORDINATE_LENGTH = 9;
    private static final List<Integer> COLORS = List.of(0x5FB85A, 0x4FC98A, 0x6FC8F0, 0x4888D0, 0xB070E0, 0xE070B0, 0xD04848, 0xE8702E, 0xF0C030,
            0xB08A5A, 0xE8E8E8);

    private final AtlasSession atlas;
    private final Waypoint original;
    private final boolean creating;

    private String name;
    private WaypointIcon icon;
    private int color;
    private boolean visible;
    private String x;
    private String y;
    private String z;
    private int left;
    private int top;
    private @Nullable Button save;

    private WaypointEditScreen(AtlasSession atlas, Waypoint waypoint, boolean creating) {
        super(Component.translatable(creating ? "terracore.waypoint.new" : "terracore.waypoint.edit"));
        this.atlas = atlas;
        this.original = waypoint;
        this.creating = creating;
        this.name = waypoint.name();
        this.icon = waypoint.icon();
        this.color = waypoint.color();
        this.visible = waypoint.visible();
        this.x = Integer.toString(waypoint.pos().getX());
        this.y = Integer.toString(waypoint.pos().getY());
        this.z = Integer.toString(waypoint.pos().getZ());
    }

    static WaypointEditScreen create(AtlasSession atlas, GlobalPos location) {
        return new WaypointEditScreen(atlas, AtlasClient.draft(location), true);
    }

    static WaypointEditScreen edit(AtlasSession atlas, Waypoint waypoint) {
        return new WaypointEditScreen(atlas, waypoint, false);
    }

    @Override
    protected void init() {
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        int inner = this.left + PADDING;
        EditBox nameBox = new EditBox(this.font, inner, this.top + 22, WIDTH - 2 * PADDING, 18, Component.translatable("terracore.waypoint.name"));
        nameBox.setMaxLength(WaypointShare.MAX_NAME_LENGTH);
        nameBox.setValue(this.name);
        nameBox.setHint(this.original.kind() == Waypoint.Kind.CUSTOM ? Component.translatable("terracore.waypoint.name.hint")
                : this.original.kind().getTranslatedName());
        nameBox.setResponder(value -> this.name = value);
        this.addRenderableWidget(nameBox);
        this.setInitialFocus(nameBox);

        for (int i = 0; i < WaypointIcon.CHOICES.size(); i++) {
            WaypointIcon choice = WaypointIcon.CHOICES.get(i);
            this.addRenderableWidget(new PickButton(inner + i * CELL, this.top + 45, CELL_SIZE, choice.getTranslatedName(),
                    (graphics, buttonX, buttonY) -> MapPainter.sprite(graphics, choice.sprite(), buttonX + 9, buttonY + 9, 16, 0, 0xFFFFFFFF),
                    () -> this.icon == choice, () -> this.pick(choice)));
        }
        for (int i = 0; i < COLORS.size(); i++) {
            int choice = COLORS.get(i);
            this.addRenderableWidget(new PickButton(inner + i * CELL, this.top + 67, CELL_SIZE,
                    Component.translatable("terracore.waypoint.color", String.format("#%06X", choice)),
                    (graphics, buttonX, buttonY) -> graphics.fill(buttonX + 3, buttonY + 3, buttonX + 15, buttonY + 15, ARGB.opaque(choice)),
                    () -> this.color == choice, () -> this.color = choice));
        }

        this.coordinate("terracore.map.axis.x", this.x, 0, value -> this.x = value);
        this.coordinate("terracore.map.axis.y", this.y, 1, value -> this.y = value);
        this.coordinate("terracore.map.axis.z", this.z, 2, value -> this.z = value);
        this.addButtons(inner);
        this.validate();
    }

    /** O ícone sugere a cor, a não ser que o jogador já tenha escolhido outra. */
    private void pick(WaypointIcon choice) {
        if (this.color == this.icon.color()) {
            this.color = choice.color();
        }
        this.icon = choice;
    }

    private void coordinate(String axis, String value, int column, Consumer<String> setter) {
        int boxWidth = 58;
        int boxX = this.left + PADDING + column * (boxWidth + 17) + 12;
        EditBox box = new EditBox(this.font, boxX, this.top + 90, boxWidth, 18, Component.translatable(axis));
        box.setMaxLength(MAX_COORDINATE_LENGTH);
        box.setValue(value);
        // A posição da tenda e do trenó é a que o servidor informa.
        box.setEditable(this.isMovable());
        box.setResponder(changed -> {
            setter.accept(changed);
            this.validate();
        });
        this.addRenderableWidget(box);
    }

    private boolean isMovable() {
        return this.original.kind() == Waypoint.Kind.CUSTOM || this.original.kind() == Waypoint.Kind.DEATH;
    }

    private void addButtons(int inner) {
        int half = (WIDTH - 2 * PADDING - 4) / 2;
        int row = this.top + 132;
        this.addRenderableWidget(CycleButton.onOffBuilder(this.visible)
                .create(inner, row, half, BUTTON_HEIGHT, Component.translatable("terracore.waypoint.visible"), (button, value) -> this.visible = value));
        if (this.creating) {
            this.addRenderableWidget(Button.builder(Component.translatable("terracore.waypoint.list"),
                    button -> this.minecraft.gui.setScreen(new WaypointListScreen(this.atlas))).bounds(inner + half + 4, row, half, BUTTON_HEIGHT).build());
        } else {
            int quarter = (half - 4) / 2;
            Button share = this.addRenderableWidget(Button.builder(Component.translatable("terracore.waypoint.share"),
                    button -> this.share()).bounds(inner + half + 4, row, quarter, BUTTON_HEIGHT)
                    .tooltip(Component.translatable("terracore.waypoint.share.hint")).build());
            share.active = WaypointSharing.isAllowed();
            this.addRenderableWidget(Button.builder(Component.translatable("terracore.waypoint.delete"),
                    button -> WaypointActions.delete(this.atlas, this.original, this::onClose))
                    .bounds(inner + half + quarter + 8, row, half - quarter - 4, BUTTON_HEIGHT).build());
        }
        this.save = this.addRenderableWidget(Button.builder(Component.translatable("terracore.waypoint.save"), button -> this.saveAndClose())
                .bounds(inner, row + 24, half, BUTTON_HEIGHT).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose())
                .bounds(inner + half + 4, row + 24, half, BUTTON_HEIGHT).build());
    }

    private void validate() {
        if (this.save != null) {
            this.save.active = this.position() != null;
        }
    }

    private @Nullable BlockPos position() {
        OptionalInt blockX = parse(this.x);
        OptionalInt blockY = parse(this.y);
        OptionalInt blockZ = parse(this.z);
        if (blockX.isEmpty() || blockY.isEmpty() || blockZ.isEmpty()) {
            return null;
        }
        BlockPos pos = new BlockPos(blockX.getAsInt(), blockY.getAsInt(), blockZ.getAsInt());
        return WaypointShare.isInBounds(pos) ? pos : null;
    }

    private static OptionalInt parse(String value) {
        try {
            return OptionalInt.of(Integer.parseInt(value.strip()));
        } catch (NumberFormatException exception) {
            return OptionalInt.empty();
        }
    }

    private @Nullable Waypoint edited() {
        @Nullable BlockPos pos = this.position();
        return pos == null ? null : new Waypoint(this.original.id(), this.original.kind(), this.name, this.icon, this.color,
                GlobalPos.of(this.original.dimension(), pos), this.visible);
    }

    /** Compartilha o que está na tela, já guardado, para os amigos receberem o mesmo que o jogador tem. */
    private void share() {
        @Nullable Waypoint waypoint = this.edited();
        if (waypoint != null) {
            this.atlas.waypoints().put(waypoint);
            WaypointActions.share(waypoint);
            this.onClose();
        }
    }

    private void saveAndClose() {
        @Nullable Waypoint waypoint = this.edited();
        if (waypoint != null) {
            this.atlas.waypoints().put(waypoint);
            this.onClose();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && this.getFocused() instanceof EditBox) {
            this.saveAndClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        GuideStyle.panel(graphics, this.left, this.top, WIDTH, HEIGHT, GuideStyle.PANEL);
        graphics.text(this.font, this.title, this.left + PADDING, this.top + 8, GuideStyle.TEXT);
        String[] axes = {"terracore.map.axis.x", "terracore.map.axis.y", "terracore.map.axis.z"};
        for (int i = 0; i < axes.length; i++) {
            graphics.text(this.font, Component.translatable(axes[i]), this.left + PADDING + i * 75 + 2, this.top + 95, GuideStyle.MUTED);
        }
        graphics.text(this.font, Component.translatable("terracore.waypoint.dimension", AtlasDimensions.name(this.original.dimension())),
                this.left + PADDING, this.top + 116, GuideStyle.MUTED);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

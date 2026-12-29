package com.terracore.client;

import com.terracore.atlas.AtlasDimensions;
import com.terracore.atlas.Waypoint;
import com.terracore.atlas.WaypointSharing;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Todos os marcadores do mundo, os desta dimensão primeiro e do mais perto ao mais longe. */
final class WaypointListScreen extends Screen {
    private static final int HEADER = 28;
    private static final int FOOTER = 30;
    private static final int ROW = 26;
    private static final int ROW_WIDTH = 300;
    private static final int BUTTON = 18;

    private final AtlasSession atlas;
    private List<Waypoint> shown = List.of();
    private @Nullable Entries entries;

    WaypointListScreen(AtlasSession atlas) {
        super(Component.translatable("terracore.waypoint.list"));
        this.atlas = atlas;
    }

    @Override
    protected void init() {
        this.entries = this.addRenderableWidget(new Entries(this.minecraft, this.width, this.height - HEADER - FOOTER, HEADER));
        this.refresh();
        int y = this.height - FOOTER + 5;
        this.addRenderableWidget(Button.builder(Component.translatable("terracore.waypoint.new"), button -> this.create())
                .bounds(this.width / 2 - 124, y, 120, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).bounds(this.width / 2 + 4, y, 120, 20).build());
    }

    private void create() {
        @Nullable LocalPlayer player = this.minecraft.player;
        if (player != null) {
            this.minecraft.gui.pushScreenLayer(WaypointEditScreen.create(this.atlas, GlobalPos.of(player.level().dimension(), player.blockPosition())));
        }
    }

    /** Uma tela por cima, ou o próprio servidor, pode ter mudado a lista. */
    @Override
    public void tick() {
        if (!this.shown.equals(this.atlas.enabledWaypoints())) {
            this.refresh();
        }
    }

    private void refresh() {
        this.shown = this.atlas.enabledWaypoints();
        @Nullable LocalPlayer player = this.minecraft.player;
        if (this.entries != null && player != null) {
            double scroll = this.entries.scrollAmount();
            List<Waypoint> sorted = new ArrayList<>(this.shown);
            sorted.sort(Comparator.comparing((Waypoint waypoint) -> waypoint.dimension() != player.level().dimension())
                    .thenComparingDouble(waypoint -> distanceTo(player.position(), waypoint)));
            this.entries.replaceEntries(sorted.stream().map(waypoint -> new Row(waypoint, player)).toList());
            this.entries.setScrollAmount(scroll);
        }
    }

    private static double distanceTo(Vec3 position, Waypoint waypoint) {
        return Vec3.atCenterOf(waypoint.pos()).distanceTo(position);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(this.font, this.title, this.width / 2, 10, GuideStyle.TEXT);
        if (this.shown.isEmpty()) {
            graphics.centeredText(this.font, Component.translatable("terracore.waypoint.list.empty"), this.width / 2, this.height / 2 - 4, GuideStyle.MUTED);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class Entries extends ContainerObjectSelectionList<Row> {
        private Entries(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, ROW);
        }

        @Override
        public int getRowWidth() {
            return Math.min(ROW_WIDTH, this.getWidth() - 24);
        }
    }

    private final class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final Waypoint waypoint;
        private final Component place;
        private final List<PickButton> buttons = new ArrayList<>();

        private Row(Waypoint waypoint, LocalPlayer player) {
            this.waypoint = waypoint;
            boolean here = waypoint.dimension() == player.level().dimension();
            this.place = Component.translatable("terracore.waypoint.list.place", waypoint.pos().getX(), waypoint.pos().getY(), waypoint.pos().getZ(),
                    here ? WaypointMarkers.distance(distanceTo(player.position(), waypoint)) : AtlasDimensions.name(waypoint.dimension()));
            AtlasSession session = WaypointListScreen.this.atlas;
            this.button(waypoint.visible() ? "terracore.waypoint.hide" : "terracore.waypoint.show", waypoint.visible() ? "shown" : "hidden",
                    () -> session.waypoints().put(waypoint.withVisible(!waypoint.visible())));
            this.button("terracore.waypoint.edit", "edit",
                    () -> WaypointListScreen.this.minecraft.gui.pushScreenLayer(WaypointEditScreen.edit(session, waypoint)));
            if (WaypointSharing.isAllowed()) {
                this.button("terracore.waypoint.share.hint", "share", () -> {
                    WaypointActions.share(waypoint);
                    WaypointListScreen.this.onClose();
                });
            }
            this.button("terracore.waypoint.delete", "delete", () -> WaypointActions.delete(session, waypoint, () -> {
            }));
        }

        private void button(String description, String icon, Runnable action) {
            this.buttons.add(new PickButton(0, 0, BUTTON, Component.translatable(description), WaypointActions.icon(icon), () -> false, action));
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            int left = this.getContentX();
            int top = this.getContentY();
            MapPainter.waypoint(graphics, this.waypoint, left + 10, top + 11, 18, this.waypoint.visible() ? 1 : 0.45);
            int buttonX = this.getContentRight() - this.buttons.size() * (BUTTON + 2);
            graphics.enableScissor(left, top, buttonX - 2, top + ROW);
            graphics.text(WaypointListScreen.this.font, this.waypoint.displayName(), left + 24, top + 2,
                    this.waypoint.visible() ? GuideStyle.TEXT : GuideStyle.MUTED);
            graphics.text(WaypointListScreen.this.font, this.place, left + 24, top + 13, GuideStyle.MUTED);
            graphics.disableScissor();
            for (PickButton button : this.buttons) {
                button.setPosition(buttonX, top + 2);
                button.extractRenderState(graphics);
                buttonX += BUTTON + 2;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return this.buttons;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return this.buttons;
        }
    }
}

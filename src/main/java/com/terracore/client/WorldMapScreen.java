package com.terracore.client;

import com.terracore.atlas.AtlasDimensions;
import com.terracore.atlas.MapLayers;
import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapTeleport;
import com.terracore.atlas.MapTeleportPayload;
import com.terracore.atlas.MapTileKey;
import com.terracore.atlas.Waypoint;
import com.terracore.config.section.MinimapConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Mapa em tela cheia de tudo o que o jogador explorou. Arrastar move, a roda aproxima, o clique direito cria ou muda um
 * marcador e o esquerdo escolhe um ponto.
 */
final class WorldMapScreen extends Screen {
    private static final int BAR = 26;
    private static final double SCROLL_ZOOM = 1.25;
    /** Rapidez com que o mapa chega à aproximação pedida, por segundo. */
    private static final double ZOOM_SPEED = 14;
    /** Mover menos que isto, em pixels, ainda conta como clique. */
    private static final double CLICK_TOLERANCE = 3;
    private static final int MARKER = 15;
    private static final double LABEL_ZOOM = 0.75;
    private static final int GRID = 0x18FFFFFF;

    /** Um ponto escolhido para o teleporte. Só o de um marcador tem altura certa. */
    private record Target(BlockPos pos, boolean exactHeight, @Nullable Waypoint waypoint) {
    }

    private final AtlasSession atlas;
    private ResourceKey<Level> dimension;
    private int layer;
    private MapView view;
    private double wantedZoom;
    private double zoomX;
    private double zoomY;
    private long lastFrame = Util.getMillis();
    private double dragged = Double.NaN;
    private @Nullable Target target;
    private @Nullable Button teleport;

    WorldMapScreen(AtlasSession atlas) {
        super(Component.translatable("terracore.map.title"));
        this.atlas = atlas;
        @Nullable LocalPlayer player = Minecraft.getInstance().player;
        this.dimension = player == null ? Level.OVERWORLD : player.level().dimension();
        this.layer = atlas.capture().layer();
        Vec3 center = player == null ? Vec3.ZERO : player.position();
        this.wantedZoom = 1;
        this.view = new MapView(center.x, center.z, 1, 0);
    }

    @Override
    protected void init() {
        this.wantedZoom = Math.max(this.wantedZoom, this.minZoom());
        int x = this.width - 4;
        List<Integer> layers = this.layers();
        x -= 130;
        this.addRenderableWidget(CycleButton.builder(WorldMapScreen::layerName, this.layer).withValues(layers).displayOnlyValue()
                .create(x, 3, 130, 20, Component.translatable("terracore.map.layer"), (button, chosen) -> this.layer = chosen)).active = layers.size() > 1;
        x -= 124;
        List<ResourceKey<Level>> dimensions = this.dimensions();
        this.addRenderableWidget(CycleButton.builder(AtlasDimensions::name, this.dimension).withValues(dimensions).displayOnlyValue()
                .create(x, 3, 120, 20, Component.translatable("terracore.map.dimension"), (button, chosen) -> this.show(chosen))).active = dimensions.size() > 1;

        int y = this.height - BAR + 3;
        this.addRenderableWidget(Button.builder(Component.translatable("terracore.waypoint.list"),
                button -> this.minecraft.gui.pushScreenLayer(new WaypointListScreen(this.atlas))).bounds(4, y, 90, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("terracore.map.center"), button -> this.centerOnPlayer())
                .bounds(98, y, 90, 20).build());
        this.teleport = this.addRenderableWidget(Button.builder(Component.translatable("terracore.map.teleport"), button -> this.teleport())
                .bounds(this.width - 94, y, 90, 20).tooltip(Component.translatable("terracore.map.teleport.hint")).build());
        this.updateTeleport();
    }

    private double minZoom() {
        return Math.max(MinimapConfig.MIN_ZOOM / 4, MapView.minZoom(this.width, this.height, MapTextures.MAX_VISIBLE));
    }

    /** As visitadas, na ordem do jogo e depois as dos outros mods. */
    private List<ResourceKey<Level>> dimensions() {
        List<ResourceKey<Level>> known = List.of(Level.OVERWORLD, Level.NETHER, Level.END);
        List<ResourceKey<Level>> found = new ArrayList<>(this.atlas.tiles().explored().stream().map(MapTileKey::dimension).distinct().toList());
        if (!found.contains(this.dimension)) {
            found.add(this.dimension);
        }
        found.sort(Comparator.comparingInt((ResourceKey<Level> key) -> known.contains(key) ? known.indexOf(key) : known.size())
                .thenComparing(key -> key.identifier().toString()));
        return found;
    }

    /** A superfície e as fatias já vistas, de cima para baixo. */
    private List<Integer> layers() {
        TreeSet<Integer> slices = new TreeSet<>(Comparator.reverseOrder());
        this.atlas.tiles().explored().stream().filter(key -> key.dimension() == this.dimension).map(MapTileKey::layer).forEach(slices::add);
        slices.add(this.layer);
        List<Integer> layers = new ArrayList<>(slices);
        if (layers.remove((Integer) MapLayers.SURFACE)) {
            layers.addFirst(MapLayers.SURFACE);
        }
        return layers;
    }

    private static Component layerName(int layer) {
        return layer == MapLayers.SURFACE ? Component.translatable("terracore.map.layer.surface")
                : Component.translatable("terracore.map.layer.caves", MapLayers.bottomOf(layer), MapLayers.topOf(layer));
    }

    /** Troca de dimensão e mostra a região explorada mais perto do que estava na tela. */
    private void show(ResourceKey<Level> chosen) {
        this.dimension = chosen;
        this.target = null;
        if (this.isHere()) {
            this.centerOnPlayer();
            return;
        }
        Optional<MapTileKey> nearest = this.atlas.tiles().explored().stream().filter(key -> key.dimension() == chosen).min(Comparator.comparingDouble(
                key -> Math.hypot(key.minBlockX() + MapRegion.SIZE / 2.0 - this.view.centerX(), key.minBlockZ() + MapRegion.SIZE / 2.0 - this.view.centerZ())));
        nearest.ifPresent(key -> {
            this.layer = key.layer();
            this.view = new MapView(key.minBlockX() + MapRegion.SIZE / 2.0, key.minBlockZ() + MapRegion.SIZE / 2.0, this.view.zoom(), 0);
        });
        this.rebuildWidgets();
    }

    private boolean isHere() {
        return this.minecraft.player != null && this.minecraft.player.level().dimension() == this.dimension;
    }

    private void centerOnPlayer() {
        @Nullable LocalPlayer player = this.minecraft.player;
        if (player != null) {
            this.dimension = player.level().dimension();
            this.layer = this.atlas.capture().layer();
            this.view = new MapView(player.getX(), player.getZ(), this.view.zoom(), 0);
            this.rebuildWidgets();
        }
    }

    private void updateTeleport() {
        if (this.teleport != null) {
            this.teleport.active = this.target != null && this.minecraft.player != null && MapTeleport.isAllowed(this.minecraft.player);
        }
    }

    private void teleport() {
        if (this.target != null) {
            ClientPacketDistributor.sendToServer(new MapTeleportPayload(GlobalPos.of(this.dimension, this.target.pos), this.target.exactHeight));
            this.onClose();
        }
    }

    private double cursorX(double mouseX) {
        return mouseX - this.width / 2.0;
    }

    private double cursorY(double mouseY) {
        return mouseY - this.height / 2.0;
    }

    private boolean isOnMap(double mouseY) {
        return mouseY >= BAR && mouseY < this.height - BAR;
    }

    /** Aproxima aos poucos até a escala pedida. */
    private void animate() {
        long now = Util.getMillis();
        double seconds = Math.min(0.1, (now - this.lastFrame) / 1000.0);
        this.lastFrame = now;
        double ratio = this.wantedZoom / this.view.zoom();
        if (ratio != 1) {
            double zoom = Math.abs(ratio - 1) < 0.002 ? this.wantedZoom : this.view.zoom() * Math.pow(ratio, 1 - Math.exp(-ZOOM_SPEED * seconds));
            this.view = this.view.zoomedAt(zoom, this.zoomX, this.zoomY);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        this.animate();
        graphics.fill(0, 0, this.width, this.height, ARGB.opaque(MapPainter.UNEXPLORED));
        double centerX = this.width / 2.0;
        double centerY = this.height / 2.0;
        MapPainter.terrain(graphics, this.atlas, this.dimension, this.layer, this.view,
                MapPolygon.rectangle(-centerX, -centerY, centerX, centerY), centerX, centerY, 1);
        if (this.view.zoom() >= 4) {
            this.drawChunkGrid(graphics);
        }
        graphics.nextStratum();
        this.drawCreatures(graphics);
        this.drawWaypoints(graphics);
        graphics.nextStratum();
        graphics.fill(0, 0, this.width, BAR, GuideStyle.PANEL);
        graphics.fill(0, this.height - BAR, this.width, this.height, GuideStyle.PANEL);
        graphics.fill(0, BAR - 1, this.width, BAR, GuideStyle.BORDER);
        graphics.fill(0, this.height - BAR, this.width, this.height - BAR + 1, GuideStyle.BORDER);
    }

    private void drawChunkGrid(GuiGraphicsExtractor graphics) {
        double chunk = 16 * this.view.zoom();
        double startX = this.width / 2.0 + this.view.screenX(Math.floor(this.view.worldX(-this.width / 2.0, 0) / 16) * 16, 0);
        double startY = this.height / 2.0 + this.view.screenY(0, Math.floor(this.view.worldZ(0, -this.height / 2.0) / 16) * 16);
        for (double x = startX; x < this.width; x += chunk) {
            graphics.fill((int) x, BAR, (int) x + 1, this.height - BAR, GRID);
        }
        for (double y = startY; y < this.height; y += chunk) {
            graphics.fill(0, (int) y, this.width, (int) y + 1, GRID);
        }
    }

    private double screenX(double worldX) {
        return this.width / 2.0 + this.view.screenX(worldX, 0);
    }

    private double screenY(double worldZ) {
        return this.height / 2.0 + this.view.screenY(0, worldZ);
    }

    private void drawCreatures(GuiGraphicsExtractor graphics) {
        @Nullable LocalPlayer player = this.minecraft.player;
        if (player == null || !this.isHere()) {
            return;
        }
        float partialTick = graphics.partialTicks();
        for (MapRadar.Blip blip : MapRadar.blips()) {
            Vec3 position = blip.entity().getPosition(partialTick);
            double x = this.screenX(position.x);
            double y = this.screenY(position.z);
            new MapQuads.Builder().polygon(MapPolygon.circle(3, 10), x, y).submit(graphics, 0xB0000000);
            new MapQuads.Builder().polygon(MapPolygon.circle(2.25, 10), x, y).submit(graphics, ARGB.opaque(blip.kind().color()));
            if (blip.kind() == MapRadar.Kind.PLAYER) {
                graphics.centeredText(this.font, blip.entity().getDisplayName(), (int) x, (int) y + 6, GuideStyle.TEXT);
            }
        }
        Vec3 position = player.getPosition(partialTick);
        MapPainter.player(graphics, this.screenX(position.x), this.screenY(position.z), player.getViewYRot(partialTick), 0, 14, 1);
    }

    private List<Waypoint> waypoints() {
        return this.atlas.enabledWaypoints().stream().filter(waypoint -> waypoint.visible() && waypoint.dimension() == this.dimension).toList();
    }

    private void drawWaypoints(GuiGraphicsExtractor graphics) {
        @Nullable Waypoint hovered = this.waypointAt(graphics.mouseX(), graphics.mouseY());
        for (Waypoint waypoint : this.waypoints()) {
            double x = this.screenX(waypoint.pos().getX() + 0.5);
            double y = this.screenY(waypoint.pos().getZ() + 0.5);
            if (x < -MARKER || x > this.width + MARKER || y < BAR || y > this.height - BAR) {
                continue;
            }
            boolean chosen = this.target != null && this.target.waypoint != null && this.target.waypoint.id().equals(waypoint.id());
            MapPainter.waypoint(graphics, waypoint, x, y, waypoint == hovered || chosen ? MARKER + 4 : MARKER, 1);
            if (waypoint == hovered || chosen || this.view.zoom() >= LABEL_ZOOM) {
                Component name = waypoint.displayName();
                int half = this.font.width(name) / 2;
                graphics.fill((int) x - half - 2, (int) y + 9, (int) x + half + 2, (int) y + 19, 0x70000000);
                graphics.text(this.font, name, (int) x - half, (int) y + 10, GuideStyle.TEXT);
            }
        }
        if (this.target != null && this.target.waypoint == null) {
            int x = (int) this.screenX(this.target.pos.getX() + 0.5);
            int y = (int) this.screenY(this.target.pos.getZ() + 0.5);
            graphics.fill(x - 6, y, x + 7, y + 1, GuideStyle.TEXT);
            graphics.fill(x, y - 6, x + 1, y + 7, GuideStyle.TEXT);
        }
    }

    /** O marcador sob o cursor. O último desenhado fica por cima, então é o primeiro a ser procurado. */
    private @Nullable Waypoint waypointAt(double mouseX, double mouseY) {
        if (!this.isOnMap(mouseY)) {
            return null;
        }
        for (Waypoint waypoint : this.waypoints().reversed()) {
            if (Math.hypot(this.screenX(waypoint.pos().getX() + 0.5) - mouseX, this.screenY(waypoint.pos().getZ() + 0.5) - mouseY) <= MARKER / 2.0 + 1) {
                return waypoint;
            }
        }
        return null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.text(this.font, this.title, 8, 9, GuideStyle.TEXT);
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (this.isOnMap(mouseY)) {
            BlockPos pos = this.blockAt(mouseX, mouseY);
            Component place = this.surfaceAt(pos).isPresent()
                    ? Component.translatable("terracore.map.coordinates", pos.getX(), this.surfaceAt(pos).get(), pos.getZ())
                    : Component.translatable("terracore.map.coordinates.flat", pos.getX(), pos.getZ());
            graphics.text(this.font, place, 196, this.height - BAR + 9, GuideStyle.TEXT);
        } else {
            // Rola quando não cabe antes do botão de teleporte, como o texto dos botões do jogo.
            graphics.textRenderer().acceptScrolling(Component.translatable("terracore.map.help").withColor(GuideStyle.MUTED & 0xFFFFFF),
                    196, 196, this.width - 98, this.height - BAR, this.height);
        }
        @Nullable Waypoint hovered = this.waypointAt(mouseX, mouseY);
        if (hovered != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(hovered.displayName());
            lines.add(Component.translatable("terracore.map.coordinates", hovered.pos().getX(), hovered.pos().getY(), hovered.pos().getZ())
                    .withColor(GuideStyle.MUTED & 0xFFFFFF));
            if (this.isHere() && this.minecraft.player != null) {
                lines.add(WaypointMarkers.distance(Vec3.atCenterOf(hovered.pos()).distanceTo(this.minecraft.player.position())).copy()
                        .withColor(GuideStyle.MUTED & 0xFFFFFF));
            }
            graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    private BlockPos blockAt(double mouseX, double mouseY) {
        double x = this.view.worldX(this.cursorX(mouseX), this.cursorY(mouseY));
        double z = this.view.worldZ(this.cursorX(mouseX), this.cursorY(mouseY));
        return BlockPos.containing(x, 0, z);
    }

    /** Altura do chão no mapa, se o lugar já foi explorado. */
    private Optional<Integer> surfaceAt(BlockPos pos) {
        MapTileKey key = MapTileKey.ofBlock(this.dimension, this.layer, pos.getX(), pos.getZ());
        @Nullable MapRegion region = this.atlas.tiles().get(key);
        return region != null && region.isExplored(pos.getX(), pos.getZ()) ? Optional.of(region.height(pos.getX(), pos.getZ())) : Optional.empty();
    }

    /** Lugar para um marcador novo: em cima do chão, ou na altura do jogador onde o mapa está vazio. */
    private BlockPos standingAt(double mouseX, double mouseY) {
        BlockPos pos = this.blockAt(mouseX, mouseY);
        int fallback = this.isHere() && this.minecraft.player != null ? this.minecraft.player.getBlockY() : 64;
        return pos.atY(this.surfaceAt(pos).map(height -> height + 1).orElse(fallback));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (!this.isOnMap(event.y())) {
            return false;
        }
        if (event.isLeftMouse()) {
            this.dragged = 0;
            return true;
        }
        if (event.isRightMouse() && AtlasClient.canUseWaypoints()) {
            @Nullable Waypoint waypoint = this.waypointAt(event.x(), event.y());
            this.minecraft.gui.pushScreenLayer(waypoint != null ? WaypointEditScreen.edit(this.atlas, waypoint)
                    : WaypointEditScreen.create(this.atlas, GlobalPos.of(this.dimension, this.standingAt(event.x(), event.y()))));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (Double.isNaN(this.dragged)) {
            return super.mouseDragged(event, dx, dy);
        }
        this.dragged += Math.hypot(dx, dy);
        this.view = new MapView(this.view.centerX() - dx / this.view.zoom(), this.view.centerZ() - dy / this.view.zoom(), this.view.zoom(), 0);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (Double.isNaN(this.dragged)) {
            return super.mouseReleased(event);
        }
        if (this.dragged <= CLICK_TOLERANCE) {
            @Nullable Waypoint waypoint = this.waypointAt(event.x(), event.y());
            // Uma fatia de caverna já diz a altura do chão; na superfície o servidor procura a atual.
            this.target = waypoint != null ? new Target(waypoint.pos(), true, waypoint)
                    : new Target(this.standingAt(event.x(), event.y()), this.layer != MapLayers.SURFACE, null);
            this.updateTeleport();
        }
        this.dragged = Double.NaN;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (super.mouseScrolled(x, y, scrollX, scrollY)) {
            return true;
        }
        this.zoomBy(Math.pow(SCROLL_ZOOM, scrollY), this.cursorX(x), this.cursorY(y));
        return true;
    }

    private void zoomBy(double factor, double aroundX, double aroundY) {
        this.wantedZoom = Math.clamp(this.wantedZoom * factor, this.minZoom(), MinimapConfig.MAX_ZOOM);
        this.zoomX = aroundX;
        this.zoomY = aroundY;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (TerraCoreKeys.OPEN_MAP.matches(event)) {
            this.onClose();
            return true;
        }
        if (TerraCoreKeys.ZOOM_IN.matches(event) || TerraCoreKeys.ZOOM_OUT.matches(event)) {
            this.zoomBy(TerraCoreKeys.ZOOM_IN.matches(event) ? SCROLL_ZOOM : 1 / SCROLL_ZOOM, 0, 0);
            return true;
        }
        return super.keyPressed(event);
    }

    /** Uma tela por cima pode ter apagado o marcador escolhido, e perder a bússola fecha o mapa. */
    @Override
    public void tick() {
        if (!AtlasClient.canUseMap()) {
            this.onClose();
        } else if (this.target != null && this.target.waypoint != null
                && this.atlas.waypoints().get(this.target.waypoint.id()).filter(Waypoint::visible).isEmpty()) {
            this.target = null;
        }
        this.updateTeleport();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

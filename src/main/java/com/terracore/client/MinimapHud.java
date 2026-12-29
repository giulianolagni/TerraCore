package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.atlas.AtlasDimensions;
import com.terracore.atlas.Waypoint;
import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.Wind;
import com.terracore.config.ClientConfig;
import com.terracore.config.section.MinimapConfig;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Minimapa com moldura de bússola: terreno, criaturas, marcadores, vento, estação e tempo. */
final class MinimapHud {
    /** Largura da moldura fora do mapa. */
    private static final int FRAME = 4;
    private static final int SIDES = 64;
    private static final int LINE_HEIGHT = 9;
    private static final int TEXT_GAP = 4;
    private static final int RIM_ICON = 12;
    private static final int MARKER = 11;
    private static final double LETTER_SCALE = 0.75;

    private static final int DARK_EDGE = 0x2A1D12;
    private static final int BRASS = 0xB98A3E;
    private static final int BRASS_LIGHT = 0xE6C06A;
    private static final int PLATE = 0x1C1712;
    private static final int NORTH = 0xFF7A60;
    private static final int LETTER = 0xF0E2C0;
    private static final int TEXT_BACKGROUND = 0x000000;
    private static final double TEXT_BACKGROUND_ALPHA = 0.35;

    private static final Identifier WIND_ARROW = TerraCore.id("map/wind_arrow");

    /** Direção do último vento, em radianos; não se sabe até o primeiro soprar. */
    private static double windAngle = Double.NaN;

    private MinimapHud() {
    }

    static void render(GuiGraphicsExtractor graphics) {
        HudLayout.setMinimap(null);
        Minecraft minecraft = Minecraft.getInstance();
        MinimapConfig config = ClientConfig.INSTANCE.minimap;
        @Nullable LocalPlayer player = minecraft.player;
        @Nullable AtlasSession atlas = AtlasClient.session();
        if (!config.isEnabled() || player == null || minecraft.level == null || atlas == null || !AtlasClient.canUseMap()
                || GuidePanel.occupies(config.anchor.get().isRight()) || minecraft.gui.hud.isHidden()
                || minecraft.gui.screen() instanceof WorldMapScreen || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        List<Component> lines = lines(config, minecraft.level, player);
        int size = config.size.getAsInt();
        int width = size + 2 * FRAME;
        int height = width + (lines.isEmpty() ? 0 : TEXT_GAP + lines.size() * LINE_HEIGHT);
        HudAnchor anchor = config.anchor.get();
        int reach = config.offsetX.getAsInt() + width;
        int offsetY = config.offsetY.getAsInt() + (anchor == HudAnchor.TOP_RIGHT ? StatusHud.effectIconsHeight(player) : 0);
        var placement = HudMath.avoidChat(anchor, config.chatBehavior.get(), StatusHud.chat(minecraft), graphics.guiHeight(),
                anchor.isRight() ? graphics.guiWidth() - reach : config.offsetX.getAsInt(), height, HudMath.clearOfHotbar(anchor, graphics.guiWidth(),
                        reach, offsetY, Math.max(minecraft.gui.hud.leftHeight, minecraft.gui.hud.rightHeight)));
        double opacity = config.opacity.getAsDouble() * placement.visibility();
        if (opacity < 0.02) {
            return;
        }
        var corner = HudMath.place(anchor, graphics.guiWidth(), graphics.guiHeight(), width, height, config.offsetX.getAsInt(), placement.offsetY());
        HudLayout.setMinimap(new HudMath.Rect(corner.x(), corner.y(), width, height));

        float partialTick = graphics.partialTicks();
        Vec3 position = player.getPosition(partialTick);
        double half = size / 2.0;
        MapView view = new MapView(position.x, position.z, config.zoom.getAsDouble(),
                config.rotate.getAsBoolean() ? MapView.facingUp(player.getViewYRot(partialTick)) : 0);
        Frame frame = new Frame(graphics, config, view, corner.x() + width / 2.0, corner.y() + width / 2.0, half, opacity);
        frame.drawBackground();
        MapPainter.terrain(graphics, atlas, minecraft.level.dimension(), atlas.capture().layer(), view, frame.shape(0), frame.x, frame.y, opacity);
        frame.drawCreatures(player, partialTick);
        frame.drawWaypoints(atlas, minecraft.level, partialTick);
        MapPainter.player(graphics, frame.x, frame.y, player.getViewYRot(partialTick), view.rotation(), 10, opacity);
        frame.drawRim(minecraft.font);
        if (config.showWind.getAsBoolean()) {
            frame.drawWind(minecraft.level);
        }
        frame.drawCorners(minecraft.level, player);
        drawLines(graphics, minecraft.font, lines, corner.x(), corner.y() + width + TEXT_GAP, width, opacity);
    }

    static void clear() {
        windAngle = Double.NaN;
        HudLayout.setMinimap(null);
    }

    private static List<Component> lines(MinimapConfig config, ClientLevel level, LocalPlayer player) {
        List<Component> lines = new ArrayList<>(2);
        BlockPos pos = player.blockPosition();
        if (config.showCoordinates.getAsBoolean()) {
            lines.add(Component.translatable("terracore.map.coordinates", pos.getX(), pos.getY(), pos.getZ()));
        }
        if (config.showBiome.getAsBoolean()) {
            Holder<Biome> biome = level.getBiome(pos);
            biome.unwrapKey().ifPresent(key -> lines.add(AtlasDimensions.biomeName(key.identifier())));
        }
        return lines;
    }

    private static void drawLines(GuiGraphicsExtractor graphics, Font font, List<Component> lines, int x, int y, int width, double opacity) {
        if (lines.isEmpty()) {
            return;
        }
        graphics.fill(x, y - 2, x + width, y + lines.size() * LINE_HEIGHT, ARGB.color((int) (opacity * TEXT_BACKGROUND_ALPHA * 255), TEXT_BACKGROUND));
        for (int i = 0; i < lines.size(); i++) {
            float scale = MinimapMath.textScale(font.width(lines.get(i)), width - 4);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + width / 2F, y + i * LINE_HEIGHT + 4 * (1 - scale));
            graphics.pose().scale(scale);
            graphics.centeredText(font, lines.get(i), 0, 0, ARGB.white((float) opacity));
            graphics.pose().popMatrix();
        }
    }

    /** Um quadro do minimapa, com o centro em {@code (x, y)}. */
    private record Frame(GuiGraphicsExtractor graphics, MinimapConfig config, MapView view, double x, double y, double half, double opacity) {
        private boolean isRound() {
            return this.config.shape.get() == MinimapShape.ROUND;
        }

        /** Forma do mapa com a borda deslocada para fora. */
        private MapPolygon shape(double margin) {
            double reach = this.half + margin;
            return this.isRound() ? MapPolygon.circle(reach, SIDES) : MapPolygon.rectangle(-reach, -reach, reach, reach);
        }

        private int color(int rgb, double alpha) {
            return ARGB.color((int) Math.round(this.opacity * alpha * 255), rgb);
        }

        private void drawBackground() {
            new MapQuads.Builder().polygon(this.shape(0.5), this.x, this.y).submit(this.graphics, this.color(MapPainter.UNEXPLORED, 0.9));
        }

        private void ring(double inner, double outer, int rgb) {
            new MapQuads.Builder().ring(this.shape(outer), this.shape(inner), this.x, this.y).submit(this.graphics, this.color(rgb, 1));
        }

        private void drawRim(Font font) {
            this.ring(0, 0.75, DARK_EDGE);
            this.ring(0.75, 1.5, BRASS_LIGHT);
            this.ring(1.5, 3.25, BRASS);
            this.ring(3.25, FRAME, DARK_EDGE);
            this.drawLetter(font, "terracore.map.north", 0, -1, NORTH);
            this.drawLetter(font, "terracore.map.east", 1, 0, LETTER);
            this.drawLetter(font, "terracore.map.south", 0, 1, LETTER);
            this.drawLetter(font, "terracore.map.west", -1, 0, LETTER);
        }

        /** Ponto da moldura na direção dada, em coordenadas do mundo. */
        private double[] rimPoint(double worldX, double worldZ, double margin) {
            double far = 4 * this.half;
            double dx = this.view.screenX(this.view.centerX() + worldX, this.view.centerZ() + worldZ) / this.view.zoom() * far;
            double dy = this.view.screenY(this.view.centerX() + worldX, this.view.centerZ() + worldZ) / this.view.zoom() * far;
            return this.shape(margin).pullInside(dx, dy);
        }

        private void drawLetter(Font font, String key, int worldX, int worldZ, int rgb) {
            double[] point = this.rimPoint(worldX, worldZ, FRAME / 2.0);
            new MapQuads.Builder().polygon(MapPolygon.circle(5, 16), this.x + point[0], this.y + point[1]).submit(this.graphics, this.color(BRASS, 1));
            new MapQuads.Builder().polygon(MapPolygon.circle(4.25, 16), this.x + point[0], this.y + point[1]).submit(this.graphics, this.color(PLATE, 1));
            Component letter = Component.translatable(key);
            this.graphics.pose().pushMatrix();
            this.graphics.pose().translate((float) (this.x + point[0]), (float) (this.y + point[1]));
            this.graphics.pose().scale((float) LETTER_SCALE);
            this.graphics.pose().translate(-(font.width(letter) - 1) / 2F, -3.5F);
            this.graphics.text(font, letter, 0, 0, this.color(rgb, 1), false);
            this.graphics.pose().popMatrix();
        }

        private void drawCreatures(LocalPlayer player, float partialTick) {
            MapPolygon inside = this.shape(-2);
            MapPolygon outline = MapPolygon.circle(2.25, 8);
            MapPolygon dot = MapPolygon.circle(1.5, 8);
            // Um lote por cor e opacidade: dezenas de criaturas viram poucos desenhos.
            MapQuads.Builder outlines = new MapQuads.Builder();
            Map<MapRadar.Kind, MapQuads.Builder> near = new EnumMap<>(MapRadar.Kind.class);
            Map<MapRadar.Kind, MapQuads.Builder> far = new EnumMap<>(MapRadar.Kind.class);
            for (MapRadar.Blip blip : MapRadar.blips()) {
                Vec3 position = blip.entity().getPosition(partialTick);
                double dx = this.view.screenX(position.x, position.z);
                double dy = this.view.screenY(position.x, position.z);
                double[] pulled = inside.pullInside(dx, dy);
                if (blip.entity().isRemoved() || pulled[0] != dx || pulled[1] != dy) {
                    continue;
                }
                boolean sameHeight = MinimapMath.heightFade(position.y - player.getY()) > 0.6;
                if (sameHeight) {
                    outlines.polygon(outline, this.x + dx, this.y + dy);
                }
                (sameHeight ? near : far).computeIfAbsent(blip.kind(), kind -> new MapQuads.Builder()).polygon(dot, this.x + dx, this.y + dy);
            }
            outlines.submit(this.graphics, this.color(0x000000, 0.7));
            far.forEach((kind, dots) -> dots.submit(this.graphics, this.color(kind.color(), 0.45)));
            near.forEach((kind, dots) -> dots.submit(this.graphics, this.color(kind.color(), 1)));
        }

        /** Os distantes ficam presos à borda, para mostrar a direção. */
        private void drawWaypoints(AtlasSession atlas, ClientLevel level, float partialTick) {
            MapPolygon inside = this.shape(-MARKER / 2.0);
            for (Waypoint waypoint : atlas.enabledWaypoints()) {
                if (!waypoint.visible() || waypoint.dimension() != level.dimension() || !this.isShown(waypoint.kind())) {
                    continue;
                }
                Vec3 position = Vec3.atCenterOf(waypoint.pos());
                if (waypoint.kind() == Waypoint.Kind.SLED) {
                    // Perto do jogador, o trenó aparece onde está agora, e não onde o servidor o anotou.
                    @Nullable Entity sled = level.getEntity(waypoint.id());
                    position = sled == null ? position : sled.getPosition(partialTick);
                }
                double dx = this.view.screenX(position.x, position.z);
                double dy = this.view.screenY(position.x, position.z);
                double[] point = inside.pullInside(dx, dy);
                boolean distant = point[0] != dx || point[1] != dy;
                MapPainter.waypoint(this.graphics, waypoint, this.x + point[0], this.y + point[1], distant ? MARKER - 3 : MARKER, this.opacity);
            }
        }

        private boolean isShown(Waypoint.Kind kind) {
            return switch (kind) {
                case TENT -> this.config.showTent.getAsBoolean();
                case SLED -> this.config.showSled.getAsBoolean();
                case CUSTOM, DEATH -> ClientConfig.INSTANCE.waypoints.showOnMinimap.getAsBoolean();
            };
        }

        /** Seta para onde o vento sopra, o mesmo que empurra as criaturas e gira o catavento, ou a brisa que leva as folhas. */
        private void drawWind(ClientLevel level) {
            Wind wind = ExtremeWeather.wind(level);
            if (wind.speed() == 0) {
                wind = AutumnLeaves.wind();
            }
            if (wind.speed() > 0) {
                windAngle = wind.angle();
            }
            if (Double.isNaN(windAngle)) {
                return;
            }
            double[] point = this.rimPoint(Math.cos(windAngle), Math.sin(windAngle), -8);
            MapPainter.sprite(this.graphics, WIND_ARROW, this.x + point[0], this.y + point[1], 12, windAngle + Math.PI / 2 + this.view.rotation(),
                    this.color(0xFFFFFF, MinimapMath.windAlpha(wind.speed())));
        }

        /** Estação à esquerda e tempo à direita, nos cantos de baixo, que a moldura redonda deixa livres. */
        private void drawCorners(ClientLevel level, LocalPlayer player) {
            double corner = this.half + FRAME - RIM_ICON / 2.0;
            SeasonState season = Seasons.get(level);
            if (this.config.showSeason.getAsBoolean() && season.active()) {
                this.drawPlate(TerraCore.id("hud/season_" + season.date().phase().season().name().toLowerCase(Locale.ROOT)), -corner, corner);
            }
            if (this.config.showWeather.getAsBoolean() && level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling()) {
                this.drawPlate(TerraCore.id("map/weather_" + weather(level, player)), corner, corner);
            }
        }

        private void drawPlate(Identifier icon, double offsetX, double offsetY) {
            new MapQuads.Builder().polygon(MapPolygon.circle(RIM_ICON / 2.0 + 1.75, 20), this.x + offsetX, this.y + offsetY)
                    .submit(this.graphics, this.color(BRASS, 1));
            new MapQuads.Builder().polygon(MapPolygon.circle(RIM_ICON / 2.0 + 1, 20), this.x + offsetX, this.y + offsetY)
                    .submit(this.graphics, this.color(PLATE, 1));
            MapPainter.sprite(this.graphics, icon, this.x + offsetX, this.y + offsetY, RIM_ICON - 1, 0, this.color(0xFFFFFF, 1));
        }

        private static String weather(ClientLevel level, LocalPlayer player) {
            if (level.isRaining()) {
                Biome.Precipitation falling = ExtremeWeather.adjustPrecipitation(level, player.blockPosition(),
                        level.getBiome(player.blockPosition()).value().getPrecipitationAt(player.blockPosition(), level.getSeaLevel()));
                return switch (falling) {
                    case SNOW -> "snow";
                    case RAIN -> level.isThundering() ? "storm" : "rain";
                    case NONE -> "cloudy";
                };
            }
            return level.isDarkOutside() ? "night" : "clear";
        }
    }
}

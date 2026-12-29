package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.almanac.AlmanacModule;
import com.terracore.almanac.AlmanacTopic;
import com.terracore.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** Tela do almanaque: uma aba por assunto, dos dois lados, e a página, que rola quando o texto não cabe. */
final class AlmanacScreen extends Screen {
    private static final Identifier PAGE = TerraCore.id("almanac/page");
    private static final TabSprites LEFT_TABS = TabSprites.of("tab_left");
    private static final TabSprites RIGHT_TABS = TabSprites.of("tab_right");

    private static final int MAX_PAGE_WIDTH = 290;
    private static final int MAX_PAGE_HEIGHT = 210;
    private static final int TAB_SIZE = 24;
    private static final int TAB_SPACING = 2;
    /** Quanto as abas entram por baixo da borda da página. */
    private static final int TAB_OVERLAP = 3;
    private static final int MARGIN = 8;
    private static final int BUTTON_WIDTH = 120;
    private static final int BUTTON_HEIGHT = 20;
    private static final int PAGE_BORDER = 9;
    private static final int TITLE_HEIGHT = 16;

    private static final int INK = 0xFF3B2411;
    private static final int TITLE_INK = 0xFF7C2D16;
    private static final int WARNING_INK = 0xFFA31621;
    private static final int RULE = 0x603B2411;

    /** A última aba aberta, para voltar a ela na próxima consulta. */
    private static AlmanacTopic topic = AlmanacTopic.SEASONS;

    private int left;
    private int top;
    private int pageWidth;
    private int pageHeight;
    private @Nullable Page page;

    AlmanacScreen() {
        super(Component.translatable(AlmanacModule.ALMANAC.get().getDescriptionId()));
    }

    @Override
    protected void init() {
        this.pageWidth = Math.min(MAX_PAGE_WIDTH, this.width - 2 * (MARGIN + TAB_SIZE - TAB_OVERLAP));
        this.pageHeight = Math.min(MAX_PAGE_HEIGHT, this.height - 3 * MARGIN - BUTTON_HEIGHT);
        this.left = (this.width - this.pageWidth) / 2;
        this.top = (this.height - this.pageHeight - MARGIN - BUTTON_HEIGHT) / 2;
        AlmanacTopic[] topics = AlmanacTopic.values();
        int perSide = (topics.length + 1) / 2;
        for (int i = 0; i < topics.length; i++) {
            boolean isLeft = i < perSide;
            int x = isLeft ? this.left - TAB_SIZE + TAB_OVERLAP : this.left + this.pageWidth - TAB_OVERLAP;
            this.addRenderableWidget(new TopicTab(x, this.top + PAGE_BORDER + i % perSide * (TAB_SIZE + TAB_SPACING), topics[i], isLeft ? LEFT_TABS : RIGHT_TABS));
        }
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .pos(this.left + (this.pageWidth - BUTTON_WIDTH) / 2, this.top + this.pageHeight + MARGIN).width(BUTTON_WIDTH).build());
        this.showPage();
    }

    private void select(AlmanacTopic selected) {
        if (topic != selected) {
            topic = selected;
            this.showPage();
        }
    }

    private void showPage() {
        if (this.page != null) {
            this.removeWidget(this.page);
        }
        int y = this.top + PAGE_BORDER + TITLE_HEIGHT;
        this.page = this.addRenderableWidget(new Page(this.font, topic, this.left + PAGE_BORDER, y,
                this.pageWidth - 2 * PAGE_BORDER - AbstractScrollArea.SCROLLBAR_WIDTH, this.top + this.pageHeight - PAGE_BORDER - y));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blitSprite(GuiPipeline.TEXTURED, PAGE, this.left, this.top, this.pageWidth, this.pageHeight);
        int x = this.left + PAGE_BORDER;
        int y = this.top + PAGE_BORDER;
        graphics.text(this.font, topic.title().copy().withStyle(ChatFormatting.BOLD), x + 4, y + 2, TITLE_INK, false);
        graphics.fill(x, y + TITLE_HEIGHT - 3, this.left + this.pageWidth - PAGE_BORDER, y + TITLE_HEIGHT - 2, RULE);
    }

    /** O mundo segue em volta do leitor, como em qualquer livro. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static void drawIcon(GuiGraphicsExtractor graphics, AlmanacTopic.Icon icon, int x, int y) {
        switch (icon) {
            case AlmanacTopic.ItemIcon item -> graphics.fakeItem(item.stack(), x, y);
            case AlmanacTopic.SpriteIcon sprite ->
                    graphics.blitSprite(GuiPipeline.TEXTURED, sprite.sprite(), x, y, HudMath.ICON, HudMath.ICON);
        }
    }

    /** As abas de um lado, com os cantos arredondados para fora da página. */
    private record TabSprites(Identifier normal, Identifier highlighted, Identifier selected) {
        static TabSprites of(String name) {
            return new TabSprites(TerraCore.id("almanac/" + name), TerraCore.id("almanac/" + name + "_highlighted"), TerraCore.id("almanac/" + name + "_selected"));
        }
    }

    /** Uma aba com o ícone do assunto. O nome aparece como dica e é lido pelo narrador. */
    private final class TopicTab extends AbstractButton {
        private final AlmanacTopic target;
        private final TabSprites sprites;

        TopicTab(int x, int y, AlmanacTopic target, TabSprites sprites) {
            super(x, y, TAB_SIZE, TAB_SIZE, target.title());
            this.target = target;
            this.sprites = sprites;
            this.setTooltip(Tooltip.create(target.title()));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            select(this.target);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            Identifier sprite = topic == this.target ? this.sprites.selected : this.isHighlighted() ? this.sprites.highlighted : this.sprites.normal;
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite, this.getX(), this.getY(), this.getWidth(), this.getHeight());
            int margin = (TAB_SIZE - HudMath.ICON) / 2;
            drawIcon(graphics, this.target.icon(), this.getX() + margin, this.getY() + margin);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    /** O texto de um assunto, já quebrado em linhas para a largura da página. */
    private static final class Page extends AbstractTextAreaWidget {
        private static final int TEXT_INDENT = HudMath.ICON + 6;
        private static final int SECTION_GAP = 7;
        private static final int LINE_HEIGHT = 10;
        /** A barra do jogo, sem o trilho preto, que destoaria do papel. */
        private static final ScrollbarSettings SCROLLBAR = new ScrollbarSettings(Identifier.withDefaultNamespace("widget/scroller"), null, null,
                SCROLLBAR_WIDTH, 32, 2 * LINE_HEIGHT, true);

        private final Font font;
        private final List<Block> blocks = new ArrayList<>();
        private final Component narration;
        private final int innerHeight;

        Page(Font font, AlmanacTopic topic, int x, int y, int width, int height) {
            super(x, y, width, height, topic.title(), SCROLLBAR, false, false);
            this.font = font;
            int textWidth = width - this.totalInnerPadding() - TEXT_INDENT;
            var spoken = Component.empty();
            int bottom = 0;
            if (ServerConfig.SPEC.isLoaded() && !topic.isEnabled()) {
                Component notice = Component.translatable("terracore.almanac.disabled");
                bottom = this.add(new Block(bottom, null, List.of(), font.split(notice, width - this.totalInnerPadding()), WARNING_INK));
                spoken.append(notice).append(CommonComponents.NEW_LINE);
            }
            for (AlmanacTopic.Section section : topic.sections()) {
                bottom = this.add(new Block(bottom, section.icon(), font.split(section.title().copy().withStyle(ChatFormatting.BOLD), textWidth),
                        font.split(section.text(), textWidth), INK));
                spoken.append(section.title()).append(CommonComponents.NEW_LINE).append(section.text()).append(CommonComponents.NEW_LINE);
            }
            this.innerHeight = bottom - SECTION_GAP;
            this.narration = spoken;
        }

        /** Acrescenta um trecho e devolve onde começa o próximo. */
        private int add(Block block) {
            this.blocks.add(block);
            return block.top + block.height() + SECTION_GAP;
        }

        @Override
        protected int getInnerHeight() {
            return this.innerHeight;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            for (Block block : this.blocks) {
                int y = this.getInnerTop() + block.top;
                if (!this.withinContentAreaTopBottom(y, y + block.height())) {
                    continue;
                }
                int x = this.getInnerLeft();
                if (block.icon != null) {
                    drawIcon(graphics, block.icon, x, y);
                    x += TEXT_INDENT;
                }
                y = this.drawLines(graphics, block.title, x, y, TITLE_INK);
                this.drawLines(graphics, block.text, x, y, block.ink);
            }
        }

        private int drawLines(GuiGraphicsExtractor graphics, List<FormattedCharSequence> lines, int x, int y, int color) {
            for (FormattedCharSequence line : lines) {
                graphics.text(this.font, line, x, y, color, false);
                y += LINE_HEIGHT;
            }
            return y;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, this.getMessage());
            output.add(NarratedElementType.HINT, this.narration);
        }

        private record Block(int top, AlmanacTopic.@Nullable Icon icon, List<FormattedCharSequence> title, List<FormattedCharSequence> text, int ink) {
            int height() {
                return Math.max(this.icon == null ? 0 : HudMath.ICON, (this.title.size() + this.text.size()) * LINE_HEIGHT);
            }
        }
    }

    static void open() {
        Minecraft.getInstance().gui.setScreen(new AlmanacScreen());
    }
}

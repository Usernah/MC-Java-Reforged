package net.jr.screens.crafting;

import java.util.List;
import net.jr.Java_reforged;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.render.GuiGraphicsExtractorBridge;
import net.jr.client.ui.tooltip.TooltipPresentation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public record RecipeMaterialsTooltip(Component title, List<RecipeMaterialsTooltip.Row> rows)
        implements TooltipComponent, ClientTooltipComponent {
    private static final int AVAILABLE_COLOR = 0xFFC0C0C0;
    private static final int MISSING_COLOR = 0xFFFF5555;

    public RecipeMaterialsTooltip {
        title = TooltipPresentation.font().apply(title);
        rows = List.copyOf(rows);
    }

    @SubscribeEvent
    static void register(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(RecipeMaterialsTooltip.class, tooltip -> tooltip);
    }

    @Override
    public int getHeight(Font font) {
        Layout layout = Layout.read(font);
        return layout.titleHeight() + layout.rowHeight() * this.rows.size() + layout.bottomPadding();
    }

    @Override
    public int getWidth(Font font) {
        Layout layout = Layout.read(font);
        int rowWidth = this.rows.stream()
                .mapToInt(row -> Math.max(layout.iconSize(),
                        layout.textOffset() + font.width(row.label()) * layout.textScale()))
                .max().orElse(0);
        return Math.max(font.width(this.title) * layout.textScale(), rowWidth);
    }

    @Override
    public void extractText(GuiGraphicsExtractor graphics, Font font, int x, int y) {
        Layout layout = Layout.read(font);
        TooltipPresentation.extractText(graphics, font, this.title.getVisualOrderText(),
                x, y, 0xFFFFFFFF, layout.textScale());
        y += layout.titleHeight() + (layout.rowHeight() - layout.textHeight()) / 2;
        for (Row row : this.rows) {
            TooltipPresentation.extractText(graphics, font, row.label().getVisualOrderText(),
                    x + layout.textOffset(), y,
                    row.available() >= row.required() ? AVAILABLE_COLOR : MISSING_COLOR, layout.textScale());
            y += layout.rowHeight();
        }
    }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        Layout layout = Layout.read(font);
        var items = (GuiGraphicsExtractorBridge) graphics;
        y += layout.titleHeight() + (layout.rowHeight() - layout.iconSize()) / 2;
        for (Row row : this.rows) {
            items.javaReforged$renderItemAtSize(row.icon(), x, y, 0, layout.iconSize(), false);
            y += layout.rowHeight();
        }
    }

    private record Layout(int textScale, int textHeight, int titleHeight, int rowHeight, int textOffset,
                          int iconSize, int bottomPadding) {
        private static Layout read(Font font) {
            UiDataValues data = TooltipPresentation.data();
            int textScale = TooltipPresentation.textScale(data.integer("text_scale"));
            int textHeight = font.lineHeight * textScale;
            int iconSize = Math.max(1, data.integer("materials_icon_size"));
            int rowHeight = Math.max(data.integer("materials_row_height"), Math.max(textHeight, iconSize));
            return new Layout(textScale, textHeight, textHeight + data.integer("materials_title_gap"),
                    rowHeight, data.integer("materials_text_offset"), iconSize,
                    data.integer("materials_bottom_padding"));
        }
    }

    public record Row(ItemStack icon, int available, int required) {
        Component label() {
            return TooltipPresentation.font().apply(Component.literal(
                    this.icon.getHoverName().getString() + "  " + this.available + "/" + this.required
            ));
        }
    }
}

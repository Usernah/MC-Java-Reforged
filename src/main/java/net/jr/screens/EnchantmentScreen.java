package net.jr.screens;

import java.util.Arrays;
import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.DslContainer;
import net.jr.api.client.ui.PresentationRebuildableScreen;
import net.jr.api.client.ui.UiContainerFile;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.components.widgets.Button;
import net.jr.client.ui.container.DslContainerSize;
import net.jr.client.ui.container.actions.ContainerItemSlotFocusController;
import net.jr.client.ui.container.slots.CustomItemSlotLayout;
import net.jr.client.ui.container.slots.ItemSlotGrid;
import net.jr.client.ui.container.slots.VanillaItemSlotLayer;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.registry.ModUi;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

public final class EnchantmentScreen extends AbstractContainerScreen<EnchantmentMenu>
        implements DslContainer, CustomItemSlotLayout, PresentationRebuildableScreen {
    private static final int OFFER_COUNT = 3;

    private final Inventory inventory;
    private final UiDataValues screenData = ModUi.ENCHANTMENT_DAT.readData();
    private final RandomSource random = RandomSource.create();
    private final Button[] offers = new Button[OFFER_COUNT];
    private final OfferText[] offerTexts = new OfferText[OFFER_COUNT];
    private final OfferState[] offerStates = new OfferState[OFFER_COUNT];
    private final int[] offerCosts = new int[OFFER_COUNT];
    private final Asset[] enabledIcons = new Asset[OFFER_COUNT];
    private final Asset[] disabledIcons = new Asset[OFFER_COUNT];
    private Asset offerEnabled;
    private Asset offerDisabled;
    private Asset offerHighlighted;
    private OfferTextStyle runeStyle;
    private OfferTextStyle levelStyle;
    private int offerIconSize;
    private int offerIconInset;
    private int runeHighlightColor;
    private int offerSeed;
    private ItemSlotGrid slots;
    private GuiEventListener pressedWidget;
    private BookModel book;
    private ItemStack lastItem = ItemStack.EMPTY;
    private float previousOpen;
    private float open;
    private float previousFlip;
    private float flip;
    private float flipTarget;
    private float flipVelocity;

    public EnchantmentScreen(EnchantmentMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, DslContainerSize.resolve(ModUi.ENCHANTMENT, 176, 166));
    }

    private EnchantmentScreen(
            EnchantmentMenu menu, Inventory inventory, Component title, DslContainerSize size
    ) {
        super(menu, inventory, title, size.width(), size.height());
        this.inventory = inventory;
    }

    public static boolean hasResources() {
        UiDocumentManager documents = UiDocumentManager.getInstance();
        return documents.isCompiled(ModUi.ENCHANTMENT) && documents.isLoaded(ModUi.ENCHANTMENT_DAT);
    }

    @Override
    public UiContainerFile dslFile() {
        return ModUi.ENCHANTMENT;
    }

    @Override
    public EnchantmentScreen rebuildForPresentation() {
        return new EnchantmentScreen(this.menu, this.inventory, this.title);
    }

    @Override
    protected void init() {
        super.init();
        this.pressedWidget = null;
        this.dslData().exposeText("enchantment.title", () -> this.title.getString());
        this.dslData().exposeText("enchantment.inventory_title", () -> this.playerInventoryTitle.getString());
        this.slots = this.dslItemSlotGrid("menu");
        if (this.slots == null) {
            throw new IllegalStateException("Enchantment DSL must declare item_slots id 'menu'");
        }
        this.book = new BookModel(this.minecraft.getEntityModels().bakeLayer(ModelLayers.BOOK));
        this.offerEnabled = this.screenData.asset("offer_enabled_texture");
        this.offerDisabled = this.screenData.asset("offer_disabled_texture");
        this.offerHighlighted = this.screenData.asset("offer_highlighted_texture");
        this.offerIconSize = this.screenData.contains("offer_icon_size")
                ? this.screenData.integer("offer_icon_size") : 32;
        this.offerIconInset = this.screenData.contains("offer_icon_inset")
                ? this.screenData.integer("offer_icon_inset") : 1;
        this.runeStyle = OfferTextStyle.read(this.screenData, "rune");
        this.levelStyle = OfferTextStyle.read(this.screenData, "level");
        this.runeHighlightColor = this.screenData.color("rune_highlight_color");
        for (int index = 0; index < OFFER_COUNT; index++) {
            int offer = index;
            String icon = "level_" + (index + 1);
            this.enabledIcons[index] = this.screenData.asset(icon + "_texture");
            this.disabledIcons[index] = this.screenData.asset(icon + "_disabled_texture");
            Button button = new Button(this.dsl("offer_" + (index + 1)));
            button.onPress(widget -> this.selectOffer(offer));
            button.setRenderer((graphics, widget, mouseX, mouseY, partialTick) ->
                    this.extractOffer(graphics, button, offer));
            this.offers[index] = button;
        }
        Arrays.fill(this.offerStates, null);
        this.refreshOfferText();
        this.refreshOfferStates();
    }

    private void selectOffer(int index) {
        if (this.minecraft.gameMode != null && this.menu.clickMenuButton(this.minecraft.player, index)) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, index);
            ContainerItemSlotFocusController.focusItemSlot(this, this.menu.getSlot(0));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.minecraft.player.experienceDisplayStartTick = this.minecraft.player.tickCount;
        if (this.offerSeed != this.menu.getEnchantmentSeed()
                || !Arrays.equals(this.offerCosts, this.menu.costs)) {
            this.refreshOfferText();
        }
        this.refreshOfferStates();
        this.tickBook();
    }

    private void refreshOfferText() {
        this.offerSeed = this.menu.getEnchantmentSeed();
        System.arraycopy(this.menu.costs, 0, this.offerCosts, 0, OFFER_COUNT);
        EnchantmentNames names = EnchantmentNames.getInstance();
        names.initSeed(this.offerSeed);
        for (int index = 0; index < OFFER_COUNT; index++) {
            int cost = this.offerCosts[index];
            if (cost <= 0) {
                this.offerTexts[index] = null;
                continue;
            }
            Component costText = Component.literal(Integer.toString(cost))
                    .withStyle(style -> style.withFont(this.levelStyle.font().asFontDescription()));
            int costWidth = Math.round(this.font.width(costText) * this.levelStyle.size());
            Button button = this.offers[index];
            int availableWidth = button.getWidth() - this.runeStyle.x() - this.levelStyle.x() - costWidth;
            int textWidth = Math.max(1, (int)(availableWidth / this.runeStyle.size()));
            Component name = Component.literal(names.getRandomName(this.font, Integer.MAX_VALUE).getString())
                    .withStyle(style -> style.withFont(this.runeStyle.font().asFontDescription()));
            FormattedCharSequence runes = this.font.split(name, textWidth)
                    .stream().findFirst().orElse(FormattedCharSequence.EMPTY);
            this.offerTexts[index] = new OfferText(runes, costText, costWidth);
        }
    }

    private void refreshOfferStates() {
        var player = this.minecraft.player;
        int lapis = this.menu.getGoldCount();
        for (int index = 0; index < OFFER_COUNT; index++) {
            int cost = this.menu.costs[index];
            OfferState state = new OfferState(
                    cost, this.menu.enchantClue[index], this.menu.levelClue[index],
                    player.experienceLevel >= cost, lapis >= index + 1,
                    player.getAbilities().instabuild, player.hasInfiniteMaterials()
            );
            if (state.equals(this.offerStates[index])) {
                continue;
            }
            this.offerStates[index] = state;
            Button button = this.offers[index];
            button.setActive(cost > 0 && state.enchantment() >= 0
                    && (state.instabuild() || (state.enoughLevels() && state.enoughLapis())));
            button.setTooltip(cost > 0 ? Tooltip.create(this.offerTooltip(index)) : null);
        }
    }

    private Component offerTooltip(int index) {
        OfferState state = this.offerStates[index];
        int price = index + 1;
        var enchantment = this.minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(state.enchantment());
        MutableComponent text = Component.empty().append(Component.translatable(
                "container.enchant.clue",
                enchantment.<Object>map(holder -> Enchantment.getFullname(holder, state.level())).orElse("")
        ).withStyle(ChatFormatting.WHITE));
        if (enchantment.isEmpty()) {
            return text.append("\n\n").append(Component.translatable(
                    "neoforge.container.enchant.limitedEnchantability").withStyle(ChatFormatting.RED));
        }
        if (state.infiniteMaterials()) {
            return text;
        }
        text.append("\n\n");
        if (!state.enoughLevels()) {
            return text.append(Component.translatable(
                    "container.enchant.level.requirement", state.cost()).withStyle(ChatFormatting.RED));
        }
        MutableComponent lapis = price == 1 ? Component.translatable("container.enchant.lapis.one")
                : Component.translatable("container.enchant.lapis.many", price);
        MutableComponent levels = price == 1 ? Component.translatable("container.enchant.level.one")
                : Component.translatable("container.enchant.level.many", price);
        return text.append(lapis.withStyle(state.enoughLapis() ? ChatFormatting.GRAY : ChatFormatting.RED))
                .append("\n").append(levels.withStyle(ChatFormatting.GRAY));
    }

    private void extractOffer(GuiGraphicsExtractor graphics, Button button, int index) {
        boolean active = button.isActive();
        boolean highlighted = active && button.isHoveredOrFocused();
        Asset background = highlighted ? this.offerHighlighted : active ? this.offerEnabled : this.offerDisabled;
        int x = button.getX();
        int y = button.getY();
        Draw.image(background, x, y, button.getWidth(), button.getHeight()).draw(graphics);
        OfferText text = this.offerTexts[index];
        if (text == null) {
            return;
        }
        Asset level = active ? this.enabledIcons[index] : this.disabledIcons[index];
        Draw.image(level, x + this.offerIconInset, y + this.offerIconInset,
                this.offerIconSize, this.offerIconSize).draw(graphics);
        Draw.TextBuilder runes = Draw.text(text.runes(), x + this.runeStyle.x(), y + this.runeStyle.y());
        this.runeStyle.apply(runes, active);
        if (highlighted) {
            runes.color(this.runeHighlightColor);
        }
        runes.draw(graphics);
        Draw.TextBuilder cost = Draw.text(text.cost(),
                x + button.getWidth() - this.levelStyle.x() - text.costWidth(), y + this.levelStyle.y());
        this.levelStyle.apply(cost, active);
        cost.draw(graphics);
    }

    private void tickBook() {
        ItemStack item = this.menu.getSlot(0).getItem();
        if (!ItemStack.matches(item, this.lastItem)) {
            this.lastItem = item.copy();
            do {
                this.flipTarget += this.random.nextInt(4) - this.random.nextInt(4);
            } while (Math.abs(this.flip - this.flipTarget) <= 1.0F);
        }

        this.previousOpen = this.open;
        this.previousFlip = this.flip;
        boolean hasOffers = this.offerCosts[0] > 0 || this.offerCosts[1] > 0 || this.offerCosts[2] > 0;
        this.open = Mth.clamp(this.open + (hasOffers ? 0.2F : -0.2F), 0.0F, 1.0F);
        float speed = Mth.clamp((this.flipTarget - this.flip) * 0.4F, -0.2F, 0.2F);
        this.flipVelocity += (speed - this.flipVelocity) * 0.9F;
        this.flip += this.flipVelocity;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
        float delta = this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        graphics.book(
                this.book, this.screenData.asset("book_texture").res(), this.screenData.decimal("book_size"),
                Mth.lerp(delta, this.previousOpen, this.open), Mth.lerp(delta, this.previousFlip, this.flip),
                this.leftPos + this.screenData.integer("book_left"),
                this.topPos + this.screenData.integer("book_top"),
                this.leftPos + this.screenData.integer("book_right"),
                this.topPos + this.screenData.integer("book_bottom")
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractDslContent(graphics, mouseX, mouseY, partialTick);
        this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public ItemSlotGrid itemSlotGrid() {
        return this.slots;
    }

    @Override
    public VanillaItemSlotLayer itemSlotLayer() {
        return this.slots.itemSlotLayer();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        GuiEventListener child = this.getChildAt(event.x(), event.y()).orElse(null);
        if (child != null && child.mouseClicked(event, doubleClick)) {
            if (event.button() == 0) {
                this.pressedWidget = child;
            }
            return true;
        }
        return this.itemSlotLayer().mouseClicked(this.slots, event.x(), event.y(), event.button(),
                true, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && this.pressedWidget != null) {
            GuiEventListener widget = this.pressedWidget;
            this.pressedWidget = null;
            widget.mouseReleased(event);
            return true;
        }
        return this.itemSlotLayer().mouseReleased(this.slots, event.x(), event.y(), event.button(),
                true, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() == 0 && this.pressedWidget != null) {
            return this.pressedWidget.mouseDragged(event, dragX, dragY);
        }
        return this.itemSlotLayer().mouseDragged(this.slots, event.x(), event.y(), event.button(), dragX, dragY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return this.itemSlotLayer().keyPressed(this.slots, event.key(), event.scancode()) || super.keyPressed(event);
    }

    private record OfferText(FormattedCharSequence runes, Component cost, int costWidth) {}

    private record OfferTextStyle(
            float size, Asset font, int color, int disabledColor, int shadowColor, int x, int y
    ) {
        private static OfferTextStyle read(UiDataValues data, String prefix) {
            return new OfferTextStyle(
                    data.decimal(prefix + "_size"), data.asset(prefix + "_font"),
                    data.color(prefix + "_color"), data.color(prefix + "_disabled_color"),
                    data.color(prefix + "_shadow_color"), data.integer(prefix + "_x"), data.integer(prefix + "_y")
            );
        }

        private void apply(Draw.TextBuilder text, boolean active) {
            text.scale(this.size).color(active ? this.color : this.disabledColor)
                    .shadowColor(this.shadowColor).shadow((this.shadowColor >>> 24) != 0);
        }
    }

    private record OfferState(
            int cost, int enchantment, int level, boolean enoughLevels, boolean enoughLapis,
            boolean instabuild, boolean infiniteMaterials
    ) {}
}

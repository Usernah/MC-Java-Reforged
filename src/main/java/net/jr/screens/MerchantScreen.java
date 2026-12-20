package net.jr.screens;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.jr.client.components.widgets.ScrollPanelElement;
import net.jr.client.ui.navigation.UiInputModeController;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.jetbrains.annotations.Nullable;

public final class MerchantScreen extends DslMenuScreen<MerchantMenu> {
    private static final int FIRST_PAYMENT = 0;
    private static final int SECOND_PAYMENT = 1;
    private static final int RESULT = 2;
    private List<OfferState> displayedOffers = List.of();
    private List<Map<String, ?>> rows = List.of();
    private int selectedTrade;
    private int previewTrade = -1;

    public MerchantScreen(MerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.MERCHANT, 390, 267);
    }

    @Override
    protected void init() {
        super.init();
        this.updateOffers();
        this.dslData().exposeText("merchant.title", this::merchantTitle);
        this.dslData().exposeText("merchant.trades", () -> Component.translatable("merchant.trades").getString());
        this.dslData().exposeCollection("merchant.offers", () -> this.rows);
        this.dslData().exposeNumber("merchant.selected", () -> this.selectedTrade);
        this.dslData().exposeBoolean("merchant.out_of_stock", this::isPreviewOutOfStock);
        this.dslData().exposeItem("merchant.first_payment", () -> this.previewStack(FIRST_PAYMENT));
        this.dslData().exposeItem("merchant.second_payment", () -> this.previewStack(SECOND_PAYMENT));
        this.dslData().exposeItem("merchant.result", () -> this.previewStack(RESULT));
        this.dslData().exposeBoolean("merchant.show_progress", this::showProgress);
        this.dslData().exposeNumber("merchant.progress", () -> this.progress(0));
        this.dslData().exposeNumber("merchant.future_progress", () -> this.progress(this.previewXp()));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateOffers();
    }

    private void updateOffers() {
        var offers = this.menu.getOffers();
        boolean changed = offers.size() != this.displayedOffers.size();
        for (int index = 0; !changed && index < offers.size(); index++) {
            changed = !this.displayedOffers.get(index).matches(offers.get(index));
        }
        if (!changed) return;

        List<OfferState> states = new ArrayList<>(offers.size());
        List<Map<String, ?>> entries = new ArrayList<>(offers.size());
        for (MerchantOffer offer : offers) {
            int index = states.size();
            states.add(new OfferState(offer, offer.getUses(), offer.getDemand(), offer.getSpecialPriceDiff()));
            ItemStack costA = offer.getCostA();
            ItemStack costB = offer.getCostB();
            ItemStack result = offer.getResult();
            String label = describe(costA) + (costB.isEmpty() ? "" : " + " + describe(costB))
                + " → " + describe(result);
            String tooltip = offer.isOutOfStock() && this.menu.canRestock()
                ? label + "\n" + Component.translatable("merchant.deprecated").getString() : label;
            entries.add(Map.of(
                "first", costA, "second", costB, "result", result,
                "first_count", count(costA), "second_count", count(costB), "result_count", count(result),
                "out_of_stock", offer.isOutOfStock(), "label", label, "tooltip", tooltip,
                "action", (Runnable) () -> this.selectTrade(index, offer)
            ));
        }
        this.displayedOffers = states;
        this.rows = entries;
        if (this.selectedTrade >= offers.size()) this.selectedTrade = 0;
    }

    private void selectTrade(int index, MerchantOffer offer) {
        var offers = this.menu.getOffers();
        var connection = this.minecraft.getConnection();
        if (connection == null || index >= offers.size() || offers.get(index) != offer) return;

        this.selectedTrade = index;
        this.menu.setSelectionHint(index);
        this.menu.tryMoveItems(index);
        connection.send(new ServerboundSelectTradePacket(index));
    }

    private String merchantTitle() {
        int level = this.menu.getTraderLevel();
        return this.menu.showProgressBar() && level >= 1 && level <= 5
            ? Component.translatable("merchant.title", this.title,
                Component.translatable("merchant.level." + level)).getString()
            : this.title.getString();
    }

    private boolean showProgress() {
        int level = this.menu.getTraderLevel();
        return this.menu.showProgressBar() && level >= 1 && VillagerData.canLevelUp(level);
    }

    private float progress(int extraXp) {
        if (!this.showProgress()) return 0.0F;
        int level = this.menu.getTraderLevel();
        int min = VillagerData.getMinXpPerLevel(level);
        int max = VillagerData.getMaxXpPerLevel(level);
        return Math.clamp((float) (this.menu.getTraderXp() - min + extraXp) / (max - min), 0.0F, 1.0F);
    }

    private int previewXp() {
        MerchantOffer offer = this.previewOffer();
        return this.previewTrade < 0 || this.previewTrade == this.selectedTrade
            ? this.menu.getFutureTraderXp() : offer == null || offer.isOutOfStock() ? 0 : offer.getXp();
    }

    private @Nullable MerchantOffer previewOffer() {
        int index = this.previewTrade >= 0 ? this.previewTrade : this.selectedTrade;
        var offers = this.menu.getOffers();
        return index < offers.size() ? offers.get(index) : null;
    }

    private boolean isPreviewOutOfStock() {
        MerchantOffer offer = this.previewOffer();
        return offer != null && offer.isOutOfStock();
    }

    private ItemStack previewStack(int slot) {
        MerchantOffer offer = this.previewOffer();
        if (offer == null || this.previewTrade < 0
                || this.menu.getSlot(FIRST_PAYMENT).hasItem()
                || this.menu.getSlot(SECOND_PAYMENT).hasItem()
                || this.menu.getSlot(RESULT).hasItem()) {
            return ItemStack.EMPTY;
        }
        return switch (slot) {
            case FIRST_PAYMENT -> offer.getCostA();
            case SECOND_PAYMENT -> offer.getCostB();
            case RESULT -> offer.getResult();
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        if (focused instanceof ScrollPanelElement && this.itemSlotGrid() != null) {
            this.itemSlotLayer().clearFocusedItemSlot();
        }
        super.setFocused(focused);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.previewTrade = -1;
        for (GuiEventListener child : this.children()) {
            if (!(child instanceof ScrollPanelElement panel)) continue;
            GuiEventListener offer = UiInputModeController.isFocusNavigationActive()
                ? this.getFocused() == panel ? panel.getFocused() : null
                : panel.isMouseOver(mouseX, mouseY) ? panel.getChildAt(mouseX, mouseY).orElse(null) : null;
            if (offer != null) this.previewTrade = panel.children().indexOf(offer);
            break;
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public MerchantScreen rebuildForPresentation() {
        MerchantScreen screen = new MerchantScreen(this.menu, this.inventory, this.title);
        screen.selectedTrade = this.selectedTrade;
        return screen;
    }

    private static String describe(ItemStack stack) {
        return stack.getCount() + "× " + stack.getHoverName().getString();
    }

    private static String count(ItemStack stack) {
        return stack.getCount() > 1 ? Integer.toString(stack.getCount()) : "";
    }

    private record OfferState(MerchantOffer offer, int uses, int demand, int specialPrice) {
        boolean matches(MerchantOffer current) {
            return this.offer == current && this.uses == current.getUses()
                && this.demand == current.getDemand() && this.specialPrice == current.getSpecialPriceDiff();
        }
    }
}

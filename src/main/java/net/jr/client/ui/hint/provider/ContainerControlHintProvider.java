package net.jr.client.ui.hint.provider;

import net.jr.client.ui.hint.ControlHintContext;
import net.jr.client.ui.hint.model.ControlHintRequest;
import net.jr.client.input.binding.ModKeyBindings;
import net.jr.client.runtime.input.GamepadInputHandler;
import net.jr.client.ui.container.actions.ContainerItemSlotFocusController;
import net.jr.client.ui.container.slots.CustomItemSlotLayout;
import net.jr.client.ui.navigation.UiInputModeController;
import net.jr.mixin.accessors.AbstractContainerScreenAccessor;
import net.jr.client.ui.container.actions.CreativeContainerActions;
import net.jr.client.ui.container.actions.CreativeCatalogActionHost;
import net.jr.client.components.navigation.UiAction;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class ContainerControlHintProvider implements ControlHintProvider {
    @Override
    public boolean supports(ControlHintContext context) {
        return context.containerScreen() != null;
    }

    @Override
    public List<ControlHintRequest> buildHints(ControlHintContext context) {
        AbstractContainerScreen<?> screen = context.containerScreen();
        if (screen == null) {
            return List.of();
        }

        List<ControlHintRequest> hints = new ArrayList<>();
        if (screen.getMenu() instanceof ChestMenu || screen.getMenu() instanceof ShulkerBoxMenu) {
            hints.add(new ControlHintRequest(ModKeyBindings.UI_TAKE_ALL, Component.translatable("hint.container.java_reforged.take_all")));
            hints.add(new ControlHintRequest(ModKeyBindings.UI_STORE_ALL, Component.translatable("hint.container.java_reforged.store_all")));
        }

        ItemStack carried = screen.getMenu().getCarried();
        if (screen instanceof CreativeCatalogActionHost creativeHost) {
            switch (creativeHost.creativeCatalogTarget()) {
                case CATALOG_ITEM -> {
                    if (carried.isEmpty()) {
                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_CONFIRM,
                                Component.translatable("hint.container.java_reforged.take")
                        ));
                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_QUICK_MOVE,
                                Component.translatable("hint.container.java_reforged.add_to_hotbar")
                        ));
                    } else {

                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_CONFIRM,
                                Component.translatable("hint.container.java_reforged.delete")
                        ));
                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_QUICK_MOVE,
                                Component.translatable("hint.container.java_reforged.delete")
                        ));
                    }
                }
                case HOTBAR_ITEM -> {
                    Slot hotbarSlot = targetSlot(screen);
                    if (!carried.isEmpty() && hotbarSlot != null) {
                        boolean sameStack = hotbarSlot.getItem().isEmpty()
                                || ItemStack.isSameItemSameComponents(carried, hotbarSlot.getItem());
                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_CONFIRM,
                                Component.translatable(sameStack
                                        ? "hint.container.java_reforged.take"
                                        : "hint.container.java_reforged.swap")
                        ));
                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_ALTERNATE,
                                Component.translatable(sameStack
                                        ? "hint.container.java_reforged.place"
                                        : "hint.container.java_reforged.swap")
                        ));
                    } else {
                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_CONFIRM,
                                Component.translatable("hint.container.java_reforged.take")
                        ));
                        hints.add(new ControlHintRequest(
                                ModKeyBindings.UI_ALTERNATE,
                                Component.translatable("hint.container.java_reforged.take_half")
                        ));
                    }
                    hints.add(new ControlHintRequest(
                            ModKeyBindings.UI_QUICK_MOVE,
                            Component.translatable("hint.container.java_reforged.delete")
                    ));
                }
                case NONE -> {
                }
            }
            hints.add(new ControlHintRequest(ModKeyBindings.UI_BACK, Component.translatable("hint.container.java_reforged.exit")));
            return hints;
        }

        if (screen instanceof RecipeControlHintHost recipeHost) {
            RecipeControlHintHost.Activation primary =
                    recipeHost.controlHintActivation(UiAction.ACCEPT);
            RecipeControlHintHost.Activation alternate =
                    recipeHost.controlHintActivation(UiAction.ALTERNATE);
            if (primary == RecipeControlHintHost.Activation.CRAFT) {
                hints.add(new ControlHintRequest(
                        ModKeyBindings.UI_CONFIRM,
                        Component.translatable("hint.container.java_reforged.craft")
                ));
            } else if (primary == RecipeControlHintHost.Activation.VIEW_VARIANTS) {
                hints.add(new ControlHintRequest(
                        ModKeyBindings.UI_CONFIRM,
                        Component.translatable("hint.container.java_reforged.view_variants")
                ));
            }
            if (alternate == RecipeControlHintHost.Activation.MATERIALS) {
                hints.add(new ControlHintRequest(
                        ModKeyBindings.UI_ALTERNATE,
                        Component.translatable("hint.container.java_reforged.materials")
                ));
            }
        }

        Slot targetSlot = targetSlot(screen);
        if (!carried.isEmpty() && targetSlot != null) {
            boolean sameStack = targetSlot.getItem().isEmpty()
                || ItemStack.isSameItemSameComponents(carried, targetSlot.getItem());
            Component primaryLabel = Component.translatable(sameStack ? "hint.container.java_reforged.take" : "hint.container.java_reforged.swap");
            Component alternateLabel = Component.translatable(sameStack ? "hint.container.java_reforged.place" : "hint.container.java_reforged.swap");
            hints.add(new ControlHintRequest(ModKeyBindings.UI_CONFIRM, primaryLabel));
            hints.add(new ControlHintRequest(ModKeyBindings.UI_ALTERNATE, alternateLabel));
        } else if (targetSlot != null && targetSlot.hasItem()) {
            if (screen instanceof CreativeModeInventoryScreen) {
                if (CreativeContainerActions.isCreativePickerSlot(screen, targetSlot)
                        || CreativeContainerActions.isCreativeHotbarSlot(screen, targetSlot)) {
                    Component label = CreativeContainerActions.isCreativeHotbarSlot(screen, targetSlot)
                        ? Component.translatable("hint.container.java_reforged.delete")
                        : Component.translatable("hint.container.java_reforged.quick_move");
                    hints.add(new ControlHintRequest(ModKeyBindings.UI_QUICK_MOVE, label));
                }
            } else {
                hints.add(new ControlHintRequest(ModKeyBindings.UI_CONFIRM, Component.translatable("hint.container.java_reforged.take")));
                hints.add(new ControlHintRequest(ModKeyBindings.UI_ALTERNATE, Component.translatable("hint.container.java_reforged.take_half")));
                hints.add(new ControlHintRequest(ModKeyBindings.UI_QUICK_MOVE, Component.translatable("hint.container.java_reforged.quick_move")));
            }
        }

        hints.add(new ControlHintRequest(ModKeyBindings.UI_BACK, Component.translatable("hint.container.java_reforged.exit")));
        return hints;
    }

    private static Slot targetSlot(AbstractContainerScreen<?> screen) {
        if (UiInputModeController.isFocusNavigationActive()) {
            Integer focusedIndex = ContainerItemSlotFocusController.getFocusedItemSlotIndex(screen);
            if (focusedIndex != null && focusedIndex >= 0 && focusedIndex < screen.getMenu().slots.size()) {
                return screen.getMenu().slots.get(focusedIndex);
            }
        } else {
            CustomItemSlotLayout layout = CustomItemSlotLayout.active(screen);
            if (layout != null) {
                return layout.itemSlotLayer().getItemSlotAt(
                    layout.itemSlotGrid(), GamepadInputHandler.cursorX(), GamepadInputHandler.cursorY()
                );
            }
        }
        return ((AbstractContainerScreenAccessor) screen).javaReforged$getHoveredItemSlot();
    }
}

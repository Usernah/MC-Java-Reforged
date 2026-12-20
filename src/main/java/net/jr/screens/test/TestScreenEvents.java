package net.jr.screens.test;

import net.jr.Java_reforged;
import net.jr.api.client.local.Client;
import net.jr.registry.ModUi;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.mixin.accessors.AbstractMountInventoryScreenAccessor;
import net.jr.screens.AnvilScreen;
import net.jr.screens.BeaconScreen;
import net.jr.screens.CartographyTableScreen;
import net.jr.screens.CrafterScreen;
import net.jr.screens.BrewingStandScreen;
import net.jr.screens.EnchantmentScreen;
import net.jr.screens.FurnaceScreen;
import net.jr.screens.GrindstoneScreen;
import net.jr.screens.HorseInventoryScreen;
import net.jr.screens.LoomScreen;
import net.jr.screens.MerchantScreen;
import net.jr.screens.SmithingScreen;
import net.jr.screens.StorageContainerScreen;
import net.jr.screens.InventoryScreen;
import net.jr.screens.crafting.Crafting3x3Screen;
import net.jr.screens.crafting.ClassicCrafting3x3Screen;
import net.jr.client.runtime.state.CraftingMode;
import net.jr.screens.inventory.CreativeInventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class TestScreenEvents {
    private TestScreenEvents() {
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            var documents = UiDocumentManager.getInstance();
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen screen
                    && documents.isCompiled(ModUi.SHULKER)) {
                event.setNewScreen(new StorageContainerScreen<>(
                    screen.getMenu(), player.getInventory(), screen.getTitle(), ModUi.SHULKER));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.CartographyTableScreen screen
                    && documents.isCompiled(ModUi.CARTOGRAPHY_TABLE)) {
                event.setNewScreen(new CartographyTableScreen(screen.getMenu(), player.getInventory(), screen.getTitle()));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.CrafterScreen screen
                    && documents.isCompiled(ModUi.CRAFTER)) {
                event.setNewScreen(new CrafterScreen(screen.getMenu(), player.getInventory(), screen.getTitle()));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.LoomScreen screen
                    && documents.isCompiled(ModUi.LOOM)) {
                event.setNewScreen(new LoomScreen(screen.getMenu(), player.getInventory(), screen.getTitle()));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.MerchantScreen screen
                    && documents.isCompiled(ModUi.MERCHANT)) {
                event.setNewScreen(new MerchantScreen(screen.getMenu(), player.getInventory(), screen.getTitle()));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.HopperScreen screen
                    && documents.isCompiled(ModUi.HOPPER)) {
                event.setNewScreen(new StorageContainerScreen<>(
                    screen.getMenu(), player.getInventory(), screen.getTitle(), ModUi.HOPPER));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.DispenserScreen screen
                    && documents.isCompiled(ModUi.DISPENSER)) {
                event.setNewScreen(new StorageContainerScreen<>(
                    screen.getMenu(), player.getInventory(), screen.getTitle(), ModUi.DISPENSER));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.AnvilScreen screen
                    && documents.isCompiled(ModUi.ANVIL)) {
                event.setNewScreen(new AnvilScreen(screen.getMenu(), player.getInventory(), screen.getTitle()));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.HorseInventoryScreen screen
                    && documents.isCompiled(ModUi.HORSE_INVENTORY)) {
                var mount = ((AbstractMountInventoryScreenAccessor) screen).javaReforged$getMount();
                event.setNewScreen(new HorseInventoryScreen(
                    screen.getMenu(), player.getInventory(), screen.getTitle(), mount));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.SmithingScreen screen
                    && documents.isCompiled(ModUi.SMITHING)) {
                event.setNewScreen(new SmithingScreen(screen.getMenu(), player.getInventory(), screen.getTitle()));
                return;
            }
            if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.BeaconScreen screen
                    && documents.isCompiled(ModUi.BEACON)) {
                event.setNewScreen(new BeaconScreen(screen.getMenu(), player.getInventory(), screen.getTitle()));
                return;
            }
        }
        if (event.getNewScreen() instanceof AbstractFurnaceScreen<?> screen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && FurnaceScreen.hasResources(screen.getMenu())) {
                event.setNewScreen(new FurnaceScreen(
                        screen.getMenu(), minecraft.player.getInventory(), screen.getTitle()
                ));
            }
            return;
        }

        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.BrewingStandScreen screen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && BrewingStandScreen.hasResources()) {
                event.setNewScreen(new BrewingStandScreen(
                        screen.getMenu(), minecraft.player.getInventory(), screen.getTitle()
                ));
            }
            return;
        }

        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.GrindstoneScreen screen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && GrindstoneScreen.hasResources()) {
                event.setNewScreen(new GrindstoneScreen(
                        screen.getMenu(), minecraft.player.getInventory(), screen.getTitle()
                ));
            }
            return;
        }

        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.EnchantmentScreen screen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && EnchantmentScreen.hasResources()) {
                event.setNewScreen(new EnchantmentScreen(
                        screen.getMenu(),
                        minecraft.player.getInventory(),
                        screen.getTitle()
                ));
            }
            return;
        }

        if (event.getNewScreen() instanceof CraftingScreen craftingScreen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null) {
                int slotId = Client.slotId(minecraft.player);
                if (Client.get(slotId).options().craftingMode().get() == CraftingMode.CLASSIC) {
                    event.setNewScreen(new ClassicCrafting3x3Screen(
                            craftingScreen.getMenu(),
                            minecraft.player.getInventory(),
                            craftingScreen.getTitle()
                    ));
                } else {
                    event.setNewScreen(new Crafting3x3Screen(
                            craftingScreen.getMenu(),
                            minecraft.player.getInventory(),
                            craftingScreen.getTitle(),
                            slotId
                    ));
                }
            }
            return;
        }

        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen inventoryScreen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && !minecraft.player.hasInfiniteMaterials()) {
                event.setNewScreen(new InventoryScreen(
                        inventoryScreen.getMenu(),
                        minecraft.player.getInventory(),
                        inventoryScreen.getTitle()
                ));
            }
            return;
        }

        if (event.getNewScreen() instanceof CreativeModeInventoryScreen creativeScreen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null) {
                event.setNewScreen(new CreativeInventoryScreen(
                        minecraft.player,
                        creativeScreen.getTitle()
                ));
            }
            return;
        }

        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.StonecutterScreen stonecutterScreen) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && net.jr.screens.StonecutterScreen.hasResources()) {
                event.setNewScreen(new net.jr.screens.StonecutterScreen(
                        stonecutterScreen.getMenu(),
                        minecraft.player.getInventory(),
                        stonecutterScreen.getTitle()
                ));
            }
        }
    }
}

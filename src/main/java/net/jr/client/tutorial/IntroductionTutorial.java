package net.jr.client.tutorial;

import static net.jr.client.tutorial.Tutorial.glyph;
import static net.jr.client.tutorial.Tutorial.objective;
import static net.jr.client.tutorial.Tutorial.page;
import static net.jr.client.tutorial.Tutorial.text;

import java.util.List;
import java.util.function.BiPredicate;
import net.jr.api.client.input.InputMode;
import net.jr.client.ui.hint.glyph.GlyphThemeChoice;
import net.jr.client.input.binding.ModKeyBindings;
import net.jr.client.runtime.client.ClientInstance;
import net.jr.client.ui.hint.glyph.GamepadGlyphComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec2;

final class IntroductionTutorial {
    private static final String KEY = "tutorial.java_reforged.intro.";
    private static final int REQUIRED_DIRECTIONS = 2;
    private static final float LOOK_DEGREES = 15.0F;
    private static final int MOVE_TICKS = 3;
    private static final int LOG_COUNT = 4;
    private static final int HOTBAR_SLOTS = 9;

    private IntroductionTutorial() {
    }

    static Tutorial create() {
        Tutorial.Argument move = () -> GlyphThemeChoice.hintMode() == InputMode.GAMEPAD
            ? GamepadGlyphComponents.current().stickLeft()
            : glyph(() -> Minecraft.getInstance().options.keyUp).resolve();
        Tutorial.Argument look = () -> GlyphThemeChoice.hintMode() == InputMode.GAMEPAD
            ? GamepadGlyphComponents.current().stickRight()
            : Component.translatable(KEY + "mouse");

        return new Tutorial("introduction", client -> client.screen() == null
            && client.gameMode().getPlayerMode() == GameType.SURVIVAL,
            null, List.of(
                page(text(KEY + "welcome")).advanceOnAccept(),
                objective(text(KEY + "look", look), IntroductionTutorial::lookAround),
                objective(text(KEY + "move", move), IntroductionTutorial::moveAround),
                objective(text(KEY + "sprint", move), client -> () -> client.player().isSprinting() ? 1 : 0),
                objective(text(KEY + "jump", glyph(() -> Minecraft.getInstance().options.keyJump)),
                    client -> jump()),
                objective(text(KEY + "wood", glyph(() -> Minecraft.getInstance().options.keyAttack)),
                    client -> cutLogs()),
                objective(text(KEY + "hotbar", glyph(() -> ModKeyBindings.GAMEPLAY_HOTBAR_PREV),
                    glyph(() -> ModKeyBindings.GAMEPLAY_HOTBAR_NEXT)),
                    IntroductionTutorial::cycleHotbar),
                objective(text(KEY + "open_crafting", glyph(() -> ModKeyBindings.GAMEPLAY_CRAFTING)),
                    client -> () -> craftingIsOpen(client) ? 1 : 0),
                objective(text(KEY + "planks"), client -> craft(IntroductionTutorial::craftedPlanks)),
                objective(text(KEY + "crafting_table"), client -> craft((result, grid) -> result.is(Items.CRAFTING_TABLE))),
                objective(text(KEY + "close_crafting", glyph(() -> ModKeyBindings.UI_BACK)),
                    client -> () -> client.screen() == null ? 1 : 0),
                page(text(KEY + "complete")).advanceOnAccept()
            ));
    }

    private static boolean craftingIsOpen(ClientInstance client) {
        return client.screen() instanceof AbstractContainerScreen<?> screen
            && (screen.getMenu() instanceof InventoryMenu || screen.getMenu() instanceof CraftingMenu);
    }

    private static Tutorial.Progress lookAround(ClientInstance client) {
        float startYaw = client.player().getYRot();
        float startPitch = client.player().getXRot();
        return new Tutorial.Progress() {
            private int directions;

            @Override
            public int current() {
                return Integer.bitCount(this.directions) >= REQUIRED_DIRECTIONS ? 1 : 0;
            }

            @Override
            public void tick(ClientInstance activeClient) {
                LocalPlayer player = activeClient.player();
                float yaw = Mth.wrapDegrees(player.getYRot() - startYaw);
                float pitch = player.getXRot() - startPitch;
                if (yaw >= LOOK_DEGREES) this.directions |= 1;
                if (yaw <= -LOOK_DEGREES) this.directions |= 2;
                if (pitch >= LOOK_DEGREES) this.directions |= 4;
                if (pitch <= -LOOK_DEGREES) this.directions |= 8;
            }
        };
    }

    private static Tutorial.Progress moveAround(ClientInstance client) {
        return new Tutorial.Progress() {
            private double lastX = client.player().getX();
            private double lastZ = client.player().getZ();
            private int directions;
            private int direction;
            private int ticks;

            @Override
            public int current() {
                return Integer.bitCount(this.directions) >= REQUIRED_DIRECTIONS ? 1 : 0;
            }

            @Override
            public void tick(ClientInstance activeClient) {
                LocalPlayer player = activeClient.player();
                double dx = player.getX() - this.lastX;
                double dz = player.getZ() - this.lastZ;
                this.lastX = player.getX();
                this.lastZ = player.getZ();
                Vec2 input = player.input.getMoveVector();
                int next = activeClient.screen() == null && dx * dx + dz * dz > 1.0E-6
                    ? movementDirection(input) : 0;
                this.ticks = next != 0 && next == this.direction ? this.ticks + 1 : 1;
                this.direction = next;
                if (this.ticks >= MOVE_TICKS) {
                    this.directions |= next;
                }
            }
        };
    }

    private static int movementDirection(Vec2 input) {
        if (Math.max(Math.abs(input.x), Math.abs(input.y)) < 0.1F) {
            return 0;
        }
        if (Math.abs(input.x) > Math.abs(input.y)) {
            return input.x > 0.0F ? 1 : 2;
        }
        return input.y > 0.0F ? 4 : 8;
    }

    private static Tutorial.Progress jump() {
        return new Tutorial.Progress() {
            private boolean jumped;

            @Override
            public int current() {
                return this.jumped ? 1 : 0;
            }

            @Override
            public void jumped() {
                this.jumped = true;
            }
        };
    }

    private static Tutorial.Progress cutLogs() {
        return new Tutorial.Progress() {
            private int count;

            @Override
            public int current() {
                return this.count;
            }

            @Override
            public int target() {
                return LOG_COUNT;
            }

            @Override
            public void blockBroken(BlockState block) {
                if (block.is(BlockTags.LOGS) && this.count < LOG_COUNT) {
                    this.count++;
                }
            }
        };
    }

    private static Tutorial.Progress cycleHotbar(ClientInstance client) {
        return new Tutorial.Progress() {
            private int previous = client.player().getInventory().getSelectedSlot();
            private boolean movedLeft;
            private boolean movedRight;

            @Override
            public int current() {
                return this.movedLeft && this.movedRight ? 1 : 0;
            }

            @Override
            public void tick(ClientInstance activeClient) {
                int selected = activeClient.player().getInventory().getSelectedSlot();
                int delta = Math.floorMod(selected - this.previous + HOTBAR_SLOTS / 2, HOTBAR_SLOTS)
                    - HOTBAR_SLOTS / 2;
                this.previous = selected;
                this.movedLeft |= delta < 0;
                this.movedRight |= delta > 0;
            }
        };
    }

    private static Tutorial.Progress craft(BiPredicate<ItemStack, Container> matches) {
        return new Tutorial.Progress() {
            private boolean crafted;

            @Override
            public int current() {
                return this.crafted ? 1 : 0;
            }

            @Override
            public void crafted(ItemStack result, Container ingredients) {
                this.crafted |= matches.test(result, ingredients);
            }
        };
    }

    private static boolean craftedPlanks(ItemStack result, Container ingredients) {
        if (!result.is(ItemTags.PLANKS) || result.getCount() < 4) {
            return false;
        }
        boolean foundLog = false;
        for (int slot = 0; slot < ingredients.getContainerSize(); slot++) {
            ItemStack ingredient = ingredients.getItem(slot);
            if (ingredient.isEmpty()) {
                continue;
            }
            if (foundLog || !ingredient.is(ItemTags.LOGS)) {
                return false;
            }
            foundLog = true;
        }
        return foundLog;
    }
}

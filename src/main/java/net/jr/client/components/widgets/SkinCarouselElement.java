package net.jr.client.components.widgets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.jr.api.client.skin.SkinDefinition;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.components.interfaces.IWidgetSoundHandler;
import net.jr.client.components.navigation.UiAction;
import net.jr.client.skin.PlayerSkinAdapter;
import net.jr.client.ui.dsl.DslNode;
import net.jr.client.ui.dsl.UiDslKind;
import net.jr.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

public final class SkinCarouselElement extends JavaBaseWidget {
    public static final UiDslKind<SkinCarouselElement> DSL =
        new UiDslKind<>("skin_carousel", SkinCarouselElement.class);

    private static final IWidgetSoundHandler SOUNDS = (manager, widget, event) -> {
        if (event == IWidgetSoundHandler.Event.PRESS) {
            manager.play(SimpleSoundInstance.forUI(ModSounds.UI_CLICK.get(), 1.0F, 1.0F));
        } else if (event == IWidgetSoundHandler.Event.FOCUS) {
            manager.play(SimpleSoundInstance.forUI(ModSounds.UI_HOVER.get(), 1.0F, 1.0F));
        }
    };

    private final UiDataValues data;
    private final List<SkinDefinition> skins;
    private final Consumer<SkinDefinition> selection;
    private int selectedIndex;
    private int transitionDirection;
    private long transitionStartedAt;

    public SkinCarouselElement(
        DslNode dsl,
        UiDataValues data,
        List<SkinDefinition> skins,
        String selectedSkinId,
        Consumer<SkinDefinition> selection
    ) {
        super(dsl, Component.empty());
        this.data = data;
        this.skins = List.copyOf(skins);
        this.selection = selection;
        this.selectedIndex = this.initialIndex(selectedSkinId);
        this.setSoundHandler(SOUNDS);
        this.setActive(!this.skins.isEmpty());
        this.completeDslConstruction(DSL);
    }

    public SkinDefinition selectedSkin() {
        return this.skins.isEmpty() ? null : this.skins.get(this.selectedIndex);
    }

    @Override
    protected void extractWidgetRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        if (this.data.isLoaded() && !this.skins.isEmpty()) {
            float progress = this.transitionProgress();
            float eased = progress * progress * (3.0F - 2.0F * progress);
            int direction = this.transitionDirection;
            List<RenderEntry> entries = new ArrayList<>(6);

            if (direction != 0) {
                int outgoingOffset = -3 * direction;
                entries.add(new RenderEntry(
                    this.skinAt(outgoingOffset),
                    Pose.lerp(this.pose(-2 * direction), this.pose(outgoingOffset), eased)
                ));
            }
            for (int offset = -2; offset <= 2; offset++) {
                Pose target = this.pose(offset);
                Pose current = direction == 0
                    ? target
                    : Pose.lerp(this.pose(offset + direction), target, eased);
                entries.add(new RenderEntry(this.skinAt(offset), current));
            }
            entries.sort(Comparator.comparingDouble(entry -> entry.pose().size()));
            int clipX = this.getX() + this.data.integer("clip_x");
            int clipY = this.getY() + this.data.integer("clip_y");
            int clipWidth = this.data.integer("clip_w");
            int clipHeight = this.data.integer("clip_h");
            if (clipWidth > 0 && clipHeight > 0) {
                graphics.enableScissor(clipX, clipY, clipX + clipWidth, clipY + clipHeight);
                try {
                    for (RenderEntry entry : entries) {
                        this.renderSkin(graphics, partialTick, entry.skin(), entry.pose());
                    }
                } finally {
                    graphics.disableScissor();
                }
            }
        }
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected Object resolveDslProperty(String name) {
        SkinDefinition selected = this.selectedSkin();
        return switch (name) {
            case "selected" -> selected != null;
            case "selected_id" -> selected == null ? "" : selected.id();
            case "selected_name" -> selected == null ? "" : selected.displayName().getString();
            case "selected_index" -> this.selectedIndex;
            case "skin_count" -> this.skins.size();
            case "transitioning" -> this.transitionDirection != 0;
            default -> throw new IllegalArgumentException(
                "Unknown skin carousel DSL data: ${this." + name + "}"
            );
        };
    }

    @Override
    public boolean handleUiAction(UiAction action) {
        return switch (action) {
            case MOVE_LEFT -> this.move(-1);
            case MOVE_RIGHT -> this.move(1);
            case ACCEPT -> this.acceptSelection();
            default -> false;
        };
    }

    @Override
    public boolean prefersDirectFocusAction() {
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return switch (event.key()) {
            case GLFW.GLFW_KEY_LEFT -> this.move(-1);
            case GLFW.GLFW_KEY_RIGHT -> this.move(1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE ->
                this.acceptSelection();
            default -> false;
        };
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (this.skins.isEmpty()) {
            return;
        }
        float relativeX = (float)mouseX - this.getX();
        float centerX = this.pose(0).centerX();
        if (Math.abs(relativeX - centerX) <= this.data.decimal("selected_click_radius")) {
            this.acceptSelection();
        } else {
            this.move(relativeX < centerX ? -1 : 1);
        }
    }

    private boolean move(int direction) {
        if (this.skins.size() < 2 || this.transitionDirection != 0) {
            return !this.skins.isEmpty();
        }
        this.selectedIndex = Math.floorMod(this.selectedIndex + direction, this.skins.size());
        this.transitionDirection = direction;
        this.transitionStartedAt = Util.getMillis();
        return true;
    }

    private boolean acceptSelection() {
        SkinDefinition selected = this.selectedSkin();
        if (selected == null) {
            return false;
        }
        this.selection.accept(selected);
        return true;
    }

    private float transitionProgress() {
        if (this.transitionDirection == 0) {
            return 1.0F;
        }
        int duration = Math.max(1, this.data.integer("transition_duration_ms"));
        float progress = Mth.clamp(
            (Util.getMillis() - this.transitionStartedAt) / (float)duration,
            0.0F,
            1.0F
        );
        if (progress >= 1.0F) {
            this.transitionDirection = 0;
        }
        return progress;
    }

    private SkinDefinition skinAt(int relativeIndex) {
        return this.skins.get(Math.floorMod(this.selectedIndex + relativeIndex, this.skins.size()));
    }

    private int initialIndex(String selectedSkinId) {
        for (int index = 0; index < this.skins.size(); index++) {
            if (this.skins.get(index).id().equals(selectedSkinId)) {
                return index;
            }
        }
        return 0;
    }

    private Pose pose(int offset) {
        String prefix = switch (Mth.clamp(offset, -3, 3)) {
            case -3 -> "hidden_left";
            case -2 -> "outer_left";
            case -1 -> "inner_left";
            case 0 -> "center";
            case 1 -> "inner_right";
            case 2 -> "outer_right";
            default -> "hidden_right";
        };
        return new Pose(
            this.data.decimal(prefix + "_x"),
            this.data.decimal(prefix + "_top"),
            this.data.decimal(prefix + "_bottom"),
            this.data.decimal(prefix + "_width"),
            this.data.decimal(prefix + "_size"),
            this.data.decimal(prefix + "_yaw")
        );
    }

    private void renderSkin(
        GuiGraphicsExtractor graphics,
        float partialTick,
        SkinDefinition definition,
        Pose pose
    ) {
        if (pose.size() <= 0.0F || pose.width() <= 0.0F
            || pose.bottom() <= pose.top()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        AvatarRenderState state;
        if (player == null) {
            state = new AvatarRenderState();
            var dimensions = EntityTypes.PLAYER.getDimensions();
            state.entityType = EntityTypes.PLAYER;
            state.boundingBoxWidth = dimensions.width();
            state.boundingBoxHeight = dimensions.height();
        } else if (minecraft.getEntityRenderDispatcher().extractEntity(player, partialTick) instanceof AvatarRenderState avatar) {
            state = avatar;
        } else {
            return;
        }

        state.skin = PlayerSkinAdapter.resolve(definition);
        state.bodyRot = 180.0F + pose.yaw();
        state.yRot = 0.0F;
        state.xRot = 0.0F;
        state.walkAnimationPos = Util.getMillis() / 1000.0F
            * this.data.decimal("walk_frequency");
        state.walkAnimationSpeed = this.data.decimal("walk_amplitude");
        state.ageInTicks = Util.getMillis() / 50.0F;
        state.attackTime = 0.0F;
        state.isUsingItem = false;
        state.isCrouching = false;
        state.isFallFlying = false;
        state.isVisuallySwimming = false;
        state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        state.heldOnHead.clear();
        state.headItem.clear();
        state.rightHandItemStack = ItemStack.EMPTY;
        state.leftHandItemStack = ItemStack.EMPTY;
        state.headEquipment = ItemStack.EMPTY;
        state.chestEquipment = ItemStack.EMPTY;
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
        state.nameTag = null;
        state.scoreText = null;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.boundingBoxWidth /= state.scale;
        state.boundingBoxHeight /= state.scale;
        state.scale = 1.0F;

        float centerX = this.getX() + pose.centerX();
        int left = Math.round(centerX - pose.width() / 2.0F);
        int right = Math.round(centerX + pose.width() / 2.0F);
        int top = Math.round(this.getY() + pose.top());
        int bottom = Math.round(this.getY() + pose.bottom());
        Quaternionf rotation = new Quaternionf().rotateZ((float)Math.PI);
        Quaternionf xRotation = new Quaternionf().rotateX(
            (float)Math.toRadians(this.data.decimal("model_pitch"))
        );
        rotation.mul(xRotation);
        Vector3f translation = new Vector3f(
            0.0F,
            state.boundingBoxHeight / 2.0F + this.data.decimal("model_offset_y"),
            0.0F
        );
        graphics.entity(
            state,
            Math.round(pose.size()),
            translation,
            rotation,
            xRotation,
            left,
            top,
            right,
            bottom
        );
    }

    private record Pose(
        float centerX,
        float top,
        float bottom,
        float width,
        float size,
        float yaw
    ) {
        private static Pose lerp(Pose from, Pose to, float progress) {
            return new Pose(
                Mth.lerp(progress, from.centerX, to.centerX),
                Mth.lerp(progress, from.top, to.top),
                Mth.lerp(progress, from.bottom, to.bottom),
                Mth.lerp(progress, from.width, to.width),
                Mth.lerp(progress, from.size, to.size),
                Mth.rotLerp(progress, from.yaw, to.yaw)
            );
        }
    }

    private record RenderEntry(SkinDefinition skin, Pose pose) {
    }
}

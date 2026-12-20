package net.jr.screens;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.jr.api.client.resource.Asset;
import net.jr.client.components.widgets.Button;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;

public final class BeaconScreen extends DslMenuScreen<BeaconMenu> implements ContainerListener {
    private final List<PowerButton> powers = new ArrayList<>();
    private Holder<MobEffect> primary;
    private Holder<MobEffect> secondary;
    private Holder<MobEffect> upgradeTooltipEffect;
    private Button upgrade;
    private Button confirm;

    public BeaconScreen(BeaconMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.BEACON, 300, 323);
        this.primary = menu.getPrimaryEffect();
        this.secondary = menu.getSecondaryEffect();
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeText("beacon.primary_label",
            () -> Component.translatable("block.minecraft.beacon.primary").getString());
        this.dslData().exposeText("beacon.secondary_label",
            () -> Component.translatable("block.minecraft.beacon.secondary").getString());
        this.dslData().exposeBoolean("beacon.upgrade_selected",
            () -> this.primary != null && this.primary.equals(this.secondary));
        this.dslData().exposeAsset("beacon.upgrade_icon", () -> icon(this.primary));
        this.powers.clear();
        List<List<Holder<MobEffect>>> effects = BeaconBlockEntity.BEACON_EFFECTS;
        int index = 0;
        for (int tier = 0; tier < effects.size(); tier++) {
            for (Holder<MobEffect> effect : effects.get(tier)) {
                String id = "power_" + index++;
                boolean primaryPower = tier < 3;
                this.dslData().exposeBoolean("beacon." + id + "_selected", () ->
                    effect.equals(primaryPower ? this.primary : this.secondary));
                this.dslData().exposeAsset("beacon." + id + "_icon", () -> icon(effect));
                Button button = new Button(this.dsl(id)).onPress(ignored -> this.select(effect, primaryPower));
                button.setTooltip(Tooltip.create(effectName(effect)));
                this.powers.add(new PowerButton(button, tier));
            }
        }
        this.upgrade = new Button(this.dsl("upgrade")).onPress(ignored -> this.select(this.primary, false));
        this.upgradeTooltipEffect = null;
        this.confirm = new Button(this.dsl("confirm")).onPress(ignored -> this.confirm());
        this.confirm.setTooltip(Tooltip.create(CommonComponents.GUI_DONE));
        new Button(this.dsl("cancel")).onPress(ignored -> this.onClose()).setTooltip(
            Tooltip.create(CommonComponents.GUI_CANCEL));
        this.menu.addSlotListener(this);
        this.updateButtons();
    }

    private static Component effectName(Holder<MobEffect> effect) {
        return Component.translatable(effect.value().getDescriptionId());
    }

    private static Asset icon(Holder<MobEffect> effect) {
        if (effect == null) return Asset.MC("textures/mob_effect/speed.png");
        var sprite = Hud.getMobEffectSprite(effect);
        return Asset.NamespaceAndPatch(sprite.getNamespace(), "textures/" + sprite.getPath() + ".png");
    }

    private void select(Holder<MobEffect> effect, boolean primaryPower) {
        if (effect == null) return;
        if (primaryPower) {
            if (effect.equals(this.primary)) return;
            this.primary = effect;
            if (!effect.equals(this.secondary)) this.secondary = null;
        } else {
            this.secondary = effect;
        }
        this.updateButtons();
    }

    private void confirm() {
        if (this.primary == null || !this.menu.hasPayment() || this.minecraft.getConnection() == null) return;
        this.minecraft.getConnection().send(
            new ServerboundSetBeaconPacket(Optional.of(this.primary), Optional.ofNullable(this.secondary)));
        this.onClose();
    }

    private void updateButtons() {
        int levels = this.menu.getLevels();
        for (PowerButton power : this.powers) {
            power.button().setActive(power.tier() < levels);
        }
        this.upgrade.setVisible(this.primary != null);
        this.upgrade.setActive(this.primary != null && levels >= 4);
        if (!Objects.equals(this.primary, this.upgradeTooltipEffect)) {
            this.upgradeTooltipEffect = this.primary;
            this.upgrade.setTooltip(this.primary == null ? null :
                Tooltip.create(Component.translatable(this.primary.value().getDescriptionId()).append(" II")));
        }
        this.confirm.setActive(this.menu.hasPayment() && this.primary != null);
    }

    @Override
    public void slotChanged(AbstractContainerMenu menu, int index, ItemStack stack) {
        if (index == 0) this.updateButtons();
    }

    @Override
    public void dataChanged(AbstractContainerMenu menu, int id, int value) {
        this.primary = this.menu.getPrimaryEffect();
        this.secondary = this.menu.getSecondaryEffect();
        this.updateButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateButtons();
    }

    @Override
    public void removed() {
        this.menu.removeSlotListener(this);
        super.removed();
    }

    @Override
    public BeaconScreen rebuildForPresentation() {
        BeaconScreen screen = new BeaconScreen(this.menu, this.inventory, this.title);
        screen.primary = this.primary;
        screen.secondary = this.secondary;
        return screen;
    }

    private record PowerButton(Button button, int tier) {}
}

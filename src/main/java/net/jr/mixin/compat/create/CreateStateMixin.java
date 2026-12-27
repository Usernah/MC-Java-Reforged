package net.jr.mixin.compat.create;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = {
    "com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer",
    "com.simibubi.create.content.equipment.zapper.terrainzapper.WorldshaperRenderHandler",
    "com.simibubi.create.content.equipment.armor.NetheriteBacktankFirstPersonRenderer",
    "com.simibubi.create.content.equipment.armor.CardboardArmorStealthOverlay",
    "com.simibubi.create.content.equipment.extendoGrip.ExtendoGripRenderHandler",
    "com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedClientHandler",
    "com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueHandler",
    "com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueRenderer",
    "com.simibubi.create.content.kinetics.belt.item.BeltConnectorHandler",
    "com.simibubi.create.content.contraptions.chassis.ChassisRangeDisplay",
    "com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointHandler",
    "com.simibubi.create.content.trains.track.TrackPlacementClient",
    "com.simibubi.create.content.trains.track.TrackPlacement",
    "dev.engine_room.create_flywheel.backend.engine.uniform.FrameUniforms",
    "com.simibubi.create.content.trains.track.CurvedTrackInteraction",
    "com.simibubi.create.content.trains.track.TrackTargetingClient",
    "com.simibubi.create.content.trains.TrainHUD",
    "com.simibubi.create.content.trains.entity.TrainRelocator",
    "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorInteractionHandler",
    "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRidingHandler",
    "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorConnectionHandler",
    "com.simibubi.create.content.logistics.packagePort.PackagePortTargetSelectionHandler",
    "com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConnectionHandler",
    "com.simibubi.create.content.logistics.depot.EjectorTargetHandler",
    "com.simibubi.create.content.equipment.toolbox.ToolboxHandlerClient",
    "com.simibubi.create.content.contraptions.wrench.RadialWrenchHandler",
    "com.simibubi.create.content.contraptions.minecart.CouplingHandlerClient",
    "com.simibubi.create.content.contraptions.actors.seat.ContraptionPlayerPassengerRotation",
    "com.simibubi.create.content.equipment.goggles.GoggleOverlayRenderer",
    "com.simibubi.create.content.redstone.link.controller.LinkedControllerClientHandler",
    "com.simibubi.create.content.contraptions.actors.trainControls.ControlsHandler",
    "com.simibubi.create.content.contraptions.elevator.ElevatorControlsHandler",
    "net.createmod.catnip.api.client.outliner.Outliner",
    "com.simibubi.create.CreateClient",
    "com.simibubi.create.foundation.sound.SoundScapes",
    "com.simibubi.create.content.kinetics.fan.AirCurrent$Client",
    "com.simibubi.create.content.trains.CameraDistanceModifier"
}, remap = false)
abstract class CreateStateMixin {
}

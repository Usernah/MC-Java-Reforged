package net.jr.mixin.compat.create;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = {
    "dev.engine_room.create_flywheel.impl.FlywheelNeoForge",
    "com.simibubi.create.content.fluids.drain.ItemDrainRenderer",
    "com.simibubi.create.content.kinetics.belt.BeltRenderer",
    "com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRenderer",
    "com.simibubi.create.content.logistics.depot.DepotRenderer",
    "com.simibubi.create.content.logistics.tableCloth.TableClothRenderer",
    "com.simibubi.create.content.schematics.client.SchematicAndQuillHandler",
    "com.simibubi.create.content.contraptions.actors.contraptionControls.ContraptionControlsRenderer",
    "com.simibubi.create.content.decoration.slidingDoor.DoorControl",
    "com.simibubi.create.content.decoration.steamWhistle.WhistleBlockEntityClient",
    "com.simibubi.create.content.equipment.potatoCannon.AllPotatoProjectileRenderModes$Billboard",
    "com.simibubi.create.content.equipment.zapper.ShootableGadgetRenderHandler",
    "com.simibubi.create.content.processing.burner.BlazeBurnerMovementClient",
    "com.simibubi.create.content.redstone.link.LinkRenderer",
    "com.simibubi.create.content.trains.entity.CarriageParticles",
    "com.simibubi.create.content.trains.entity.CarriageSounds",
    "com.simibubi.create.content.trains.graph.TrackGraphVisualizer",
    "com.simibubi.create.content.trains.track.TrackBlockOutline",
    "com.simibubi.create.foundation.block.BigOutlines",
    "com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer",
    "com.simibubi.create.foundation.sound.SoundScape"
}, remap = false)
abstract class CreateCameraMixin {
}

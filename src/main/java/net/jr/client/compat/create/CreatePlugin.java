package net.jr.client.compat.create;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class CreatePlugin implements IMixinConfigPlugin {
    private static final Set<String> HANDLERS = Set.of(
        "SCHEMATIC_SENDER", "SCHEMATIC_HANDLER", "SCHEMATIC_AND_QUILL_HANDLER",
        "GLUE_HANDLER", "ZAPPER_RENDER_HANDLER", "POTATO_CANNON_RENDER_HANDLER",
        "SOUL_PULSE_EFFECT_HANDLER", "RAILWAYS", "VALUE_SETTINGS_HANDLER"
    );

    @Override
    public void postApply(String name, ClassNode target, String mixin, IMixinInfo info) {
        if (mixin.endsWith(".CreateStateMixin") || mixin.endsWith(".CreateEventsMixin")
                || mixin.endsWith(".CreateCameraMixin")) {
            routeCamera(target);
        }
        if (!mixin.endsWith(".CreateStateMixin")) return;
        boolean handlers = name.equals("com.simibubi.create.CreateClient");
        boolean frame = target.name.equals("dev/engine_room/create_flywheel/backend/engine/uniform/FrameUniforms");
        List<String> fields = new ArrayList<>();
        for (FieldNode field : target.fields) {
            if ((field.access & Opcodes.ACC_STATIC) == 0 || field.value != null) continue;
            boolean selected = handlers ? HANDLERS.contains(field.name)
                : frame ? field.desc.startsWith("Lorg/joml/") || field.name.equals("firstWrite")
                    || field.name.equals("clientTicks")
                : local(field);
            if (!selected) continue;
            field.access &= ~Opcodes.ACC_FINAL;
            fields.add(field.name);
        }
        if (fields.isEmpty()) return;
        MethodNode init = target.methods.stream().filter(m -> m.name.equals("<clinit>")).findFirst().orElse(null);
        if (init == null) {
            init = new MethodNode(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
            init.instructions.add(new InsnNode(Opcodes.RETURN));
            target.methods.add(init);
        }
        if (!handlers && !frame) {
            MethodNode reset = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                "javaReforged$initializeView", "()V", null, null);
            init.accept(reset);
            for (var instruction : reset.instructions.toArray()) {
                if (instruction instanceof FieldInsnNode write && write.getOpcode() == Opcodes.PUTSTATIC
                        && write.owner.equals(target.name) && !fields.contains(write.name)) {
                    int size = org.objectweb.asm.Type.getType(write.desc).getSize();
                    reset.instructions.set(write, new InsnNode(size == 2 ? Opcodes.POP2 : Opcodes.POP));
                }
            }
            target.methods.add(reset);
        }
        InsnList register = new InsnList();
        register.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/invoke/MethodHandles", "lookup",
            "()Ljava/lang/invoke/MethodHandles$Lookup;", false));
        register.add(new LdcInsnNode(String.join(",", fields)));
        register.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/jr/client/compat/create/CreateState", "register",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;)V", false));
        var exit = init.instructions.getLast();
        while (exit != null && exit.getOpcode() != Opcodes.RETURN) exit = exit.getPrevious();
        if (exit == null) throw new IllegalStateException("Missing Create initializer exit " + name);
        init.instructions.insertBefore(exit, register);
        init.maxStack = Math.max(init.maxStack, 2);
    }

    private static void routeCamera(ClassNode target) {
        for (MethodNode method : target.methods) {
            for (var instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
                if (call.owner.equals("net/minecraft/client/renderer/GameRenderer") && call.name.equals("mainCamera")
                        && call.desc.equals("()Lnet/minecraft/client/Camera;")) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = "net/jr/client/compat/create/CreateState";
                    call.desc = "(Lnet/minecraft/client/renderer/GameRenderer;)Lnet/minecraft/client/Camera;";
                } else if (call.owner.equals("net/minecraft/client/Minecraft") && call.name.equals("getCameraEntity")
                        && call.desc.equals("()Lnet/minecraft/world/entity/Entity;")) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = "net/jr/client/compat/create/CreateState";
                    call.desc = "(Lnet/minecraft/client/Minecraft;)Lnet/minecraft/world/entity/Entity;";
                }
            }
        }
    }

    private static boolean local(FieldNode field) {
        if ((field.access & Opcodes.ACC_SYNTHETIC) != 0 || field.name.equals("PACKET_RATE")) return false;
        if (field.desc.equals("Lnet/createmod/catnip/api/client/outliner/Outliner;")) return true;
        if ((field.access & Opcodes.ACC_FINAL) == 0) return true;
        return field.desc.startsWith("Ljava/util/") || field.desc.endsWith("/LerpedFloat;")
            || field.desc.endsWith("/PhysicalFloat;");
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        var loader = FMLLoader.getCurrentOrNull();
        if (loader == null) return false;
        var file = loader.getLoadingModList().getModFileById("create");
        return file != null && file.getMods().stream()
            .anyMatch(mod -> mod.getModId().equals("create") && mod.getVersion().toString().contains("adapted"));
    }
    @Override public void acceptTargets(Set<String> own, Set<String> other) {}
    @Override public List<String> getMixins() { return List.of(); }
    @Override public void preApply(String name, ClassNode target, String mixin, IMixinInfo info) {}
}

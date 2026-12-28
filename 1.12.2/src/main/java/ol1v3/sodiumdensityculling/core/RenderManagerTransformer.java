package ol1v3.sodiumdensityculling.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * {@code RenderManager.shouldRender(entity, ...)}, the per-entity, per-frame "draw this?" gate, starts with
 * {@code if (DensityCuller.isHidden(entity)) return false;}. A hidden entity costs nothing more: no model, no shadow, no
 * name tag, no hitbox. It still ticks and can still be hit, so gameplay is unchanged.
 */
public final class RenderManagerTransformer implements IClassTransformer {
    private static final String TARGET = "net.minecraft.client.renderer.entity.RenderManager";
    private static final String DESCRIPTOR = "(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;DDD)Z";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !TARGET.equals(transformedName)) return bytes;

        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!method.desc.equals(DESCRIPTOR) || !method.name.equals("func_178635_a") && !method.name.equals("shouldRender")) continue;

            LabelNode draw = new LabelNode();
            InsnList check = new InsnList();
            check.add(new VarInsnNode(Opcodes.ALOAD, 1));
            check.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "ol1v3/sodiumdensityculling/cull/DensityCuller", "isHidden",
                "(Lnet/minecraft/entity/Entity;)Z", false));
            check.add(new JumpInsnNode(Opcodes.IFEQ, draw));
            check.add(new InsnNode(Opcodes.ICONST_0));
            check.add(new InsnNode(Opcodes.IRETURN));
            check.add(draw);
            check.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            method.instructions.insert(check);

            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            return writer.toByteArray();
        }
        LogManager.getLogger("Sodium Density Culling").error("RenderManager.shouldRender was not found: nothing is culled");
        return bytes;
    }
}

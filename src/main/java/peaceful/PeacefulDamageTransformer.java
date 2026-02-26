package peaceful;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/**
 * Patches EntityPlayer.attackEntityFrom(DamageSource, float) to call
 * PeacefulDamageHelper.fixSource() at the beginning.
 *
 * Also patches EntityLivingBase as fallback in case EntityPlayer
 * doesn't override attackEntityFrom.
 */
public class PeacefulDamageTransformer implements IClassTransformer {

    private static final String ENTITY_PLAYER = "net.minecraft.entity.player.EntityPlayer";
    private static final String ENTITY_LIVING = "net.minecraft.entity.EntityLivingBase";

    private static boolean patched = false;

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null)
            return null;

        if (transformedName.equals(ENTITY_PLAYER)) {
            return transformClass(basicClass, "EntityPlayer");
        }

        // Fallback: if EntityPlayer didn't have the method, patch EntityLivingBase
        if (!patched && transformedName.equals(ENTITY_LIVING)) {
            return transformClass(basicClass, "EntityLivingBase");
        }

        return basicClass;
    }

    private byte[] transformClass(byte[] basicClass, String className) {
        System.out.println("[PeacefulDamageFix] Transforming " + className + "...");

        try {
            ClassReader cr = new ClassReader(basicClass);
            ClassNode classNode = new ClassNode();
            cr.accept(classNode, 0);

            for (MethodNode method : classNode.methods) {
                // Match attackEntityFrom by name (MCP or SRG)
                // AND by signature shape: (L<something>;F)Z
                if (isAttackEntityFrom(method)) {
                    patchMethod(method);
                }
            }

            if (!patched) {
                System.out.println("[PeacefulDamageFix]   WARNING: attackEntityFrom not found in " + className);
                System.out.println("[PeacefulDamageFix]   Methods in class:");
                for (MethodNode m : classNode.methods) {
                    if (m.desc.contains("F)Z") || m.name.contains("attack") || m.name.contains("func_70097")) {
                        System.out.println("[PeacefulDamageFix]     " + m.name + " " + m.desc);
                    }
                }
                return basicClass; // Don't write unmodified class
            }

            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            classNode.accept(cw);
            System.out.println("[PeacefulDamageFix] " + className + " transformed successfully!");
            return cw.toByteArray();
        } catch (Exception e) {
            System.err.println("[PeacefulDamageFix] ERROR: " + e.getMessage());
            e.printStackTrace();
            return basicClass;
        }
    }

    private boolean isAttackEntityFrom(MethodNode method) {
        // Check method name: MCP, SRG, or obfuscated
        boolean nameMatch = method.name.equals("attackEntityFrom")
                || method.name.equals("func_70097_a")
                || method.name.equals("a"); // obfuscated name

        if (!nameMatch)
            return false;

        // Check descriptor shape: (L<DamageSource>;F)Z
        // DamageSource class name varies: net/minecraft/util/DamageSource, ro, etc.
        // Match pattern: starts with "(L", contains ";F)Z" at end
        String desc = method.desc;
        return desc.endsWith(";F)Z") && desc.startsWith("(L");
    }

    private void patchMethod(MethodNode method) {
        System.out.println("[PeacefulDamageFix]   Patching: " + method.name + method.desc);
        patched = true;

        // Inject at the start:
        // PeacefulDamageHelper.fixSource(source, this);
        // source = ALOAD 1 (first param, DamageSource)
        // this = ALOAD 0 (entity instance)
        InsnList inject = new InsnList();
        inject.add(new VarInsnNode(Opcodes.ALOAD, 1)); // DamageSource
        inject.add(new VarInsnNode(Opcodes.ALOAD, 0)); // Entity (this)
        inject.add(new MethodInsnNode(
                Opcodes.INVOKESTATIC,
                "peaceful/PeacefulDamageHelper",
                "fixSource",
                "(Ljava/lang/Object;Ljava/lang/Object;)V",
                false));

        method.instructions.insert(inject);
    }
}

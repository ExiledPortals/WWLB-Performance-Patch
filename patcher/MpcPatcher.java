import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassWriter;
import jdk.internal.org.objectweb.asm.Opcodes;
import jdk.internal.org.objectweb.asm.tree.AbstractInsnNode;
import jdk.internal.org.objectweb.asm.tree.ClassNode;
import jdk.internal.org.objectweb.asm.tree.FieldInsnNode;
import jdk.internal.org.objectweb.asm.tree.InsnList;
import jdk.internal.org.objectweb.asm.tree.JumpInsnNode;
import jdk.internal.org.objectweb.asm.tree.LocalVariableNode;
import jdk.internal.org.objectweb.asm.tree.MethodInsnNode;
import jdk.internal.org.objectweb.asm.tree.MethodNode;
import jdk.internal.org.objectweb.asm.tree.VarInsnNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public final class MpcPatcher {

    private static final String ESCORT_CLASS = "data/scripts/campaign/econ/conditions/derelictEscort/niko_MPC_derelictEscort.class";
    private static final String TERRAIN_CLASS = "data/scripts/campaign/econ/conditions/terrain/hyperspace/niko_MPC_realspaceHyperspace.class";
    private static final String HELPER_PACKAGE = "mpcperfpatch/";

    private static final String MARKET_UTILS = "data/utilities/niko_MPC_marketUtils";
    private static final String MARKET_API = "Lcom/fs/starfarer/api/campaign/econ/MarketAPI;";
    private static final String AUTOMATON = "Lcom/fs/starfarer/api/impl/campaign/terrain/HyperspaceAutomaton;";
    private static final String TERRAIN_PLUGIN = "Lcom/fs/starfarer/api/impl/campaign/terrain/HyperspaceTerrainPlugin;";
    private static final String PAUSE_HELPER = "mpcperfpatch/StormSimulationPause";

    public static void main(String[] args) throws IOException {
        Path originalJar = Path.of(args[0]);
        Path patchedJar = Path.of(args[1]);
        Path helperClasses = Path.of(args[2]);

        boolean patchedEscort = false;
        boolean patchedTerrain = false;
        try (ZipFile in = new ZipFile(originalJar.toFile());
             ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(patchedJar))) {
            for (ZipEntry entry : in.stream().toList()) {
                if (entry.getName().startsWith(HELPER_PACKAGE)) {
                    throw new IllegalStateException("Jar is already patched: " + entry.getName());
                }
                byte[] bytes;
                try (InputStream entryStream = in.getInputStream(entry)) {
                    bytes = entryStream.readAllBytes();
                }
                if (entry.getName().equals(ESCORT_CLASS)) {
                    bytes = patchEscortSpawns(bytes);
                    patchedEscort = true;
                } else if (entry.getName().equals(TERRAIN_CLASS)) {
                    bytes = patchTerrainAdvance(bytes);
                    patchedTerrain = true;
                }
                writeEntry(out, entry.getName(), bytes);
            }
            if (!patchedEscort || !patchedTerrain) {
                throw new IllegalStateException("Target classes not found in " + originalJar);
            }
            try (Stream<Path> helperFiles = Files.walk(helperClasses)) {
                for (Path helperFile : helperFiles.filter(path -> path.toString().endsWith(".class")).toList()) {
                    String entryName = helperClasses.relativize(helperFile).toString().replace('\\', '/');
                    writeEntry(out, entryName, Files.readAllBytes(helperFile));
                }
            }
        }
        System.out.println("Patched " + patchedJar);
    }

    private static void writeEntry(ZipOutputStream out, String name, byte[] bytes) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(bytes);
        out.closeEntry();
    }

    private static byte[] patchEscortSpawns(byte[] classBytes) {
        ClassNode escortClass = read(classBytes);
        MethodNode method = method(escortClass, "tryToSpawnEscortsOnAllFleets", "()V");
        int marketSlot = localSlot(method, "market", MARKET_API);

        List<JumpInsnNode> simulateChecks = new ArrayList<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call
                    && call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && call.name.equals("getDERELICT_ESCORT_SIMULATE_FLEETS")
                    && call.desc.equals("()Z")
                    && nextReal(call) instanceof JumpInsnNode jump
                    && jump.getOpcode() == Opcodes.IFEQ) {
                simulateChecks.add(jump);
            }
        }
        if (simulateChecks.size() != 1) {
            throw new IllegalStateException("Expected one simulate-fleets check, found " + simulateChecks.size());
        }
        JumpInsnNode skipRouteSpawns = simulateChecks.get(0);

        InsnList onlyWhenInhabited = new InsnList();
        onlyWhenInhabited.add(new FieldInsnNode(Opcodes.GETSTATIC, MARKET_UTILS, "INSTANCE", "L" + MARKET_UTILS + ";"));
        onlyWhenInhabited.add(new VarInsnNode(Opcodes.ALOAD, marketSlot));
        onlyWhenInhabited.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, MARKET_UTILS, "isInhabited", "(" + MARKET_API + ")Z", false));
        onlyWhenInhabited.add(new JumpInsnNode(Opcodes.IFEQ, skipRouteSpawns.label));
        method.instructions.insert(skipRouteSpawns, onlyWhenInhabited);
        return write(escortClass);
    }

    private static byte[] patchTerrainAdvance(byte[] classBytes) {
        ClassNode terrainClass = read(classBytes);
        MethodNode method = method(terrainClass, "advance", "(F)V");

        String automatonOwner = null;
        List<AbstractInsnNode> returns = new ArrayList<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (automatonOwner == null && insn instanceof FieldInsnNode field
                    && field.getOpcode() == Opcodes.GETFIELD && field.name.equals("auto") && field.desc.equals(AUTOMATON)) {
                automatonOwner = field.owner;
            }
            if (insn.getOpcode() == Opcodes.RETURN) {
                returns.add(insn);
            }
            if (insn.getOpcode() == Opcodes.ATHROW) {
                throw new IllegalStateException("advance throws directly; restore path would be skipped");
            }
        }
        if (automatonOwner == null || returns.isEmpty()) {
            throw new IllegalStateException("advance no longer matches: auto field or return not found");
        }
        if (!method.tryCatchBlocks.isEmpty()) {
            throw new IllegalStateException("advance has try/catch blocks; restore path not guaranteed");
        }

        method.instructions.insert(swapAutomaton(automatonOwner, "begin", "(" + TERRAIN_PLUGIN + AUTOMATON + ")" + AUTOMATON));
        for (AbstractInsnNode returnInsn : returns) {
            method.instructions.insertBefore(returnInsn, swapAutomaton(automatonOwner, "end", "(" + AUTOMATON + ")" + AUTOMATON));
        }
        return write(terrainClass);
    }

    private static InsnList swapAutomaton(String automatonOwner, String helperMethod, String helperDesc) {
        InsnList swap = new InsnList();
        swap.add(new VarInsnNode(Opcodes.ALOAD, 0));
        if (helperMethod.equals("begin")) {
            swap.add(new VarInsnNode(Opcodes.ALOAD, 0));
        }
        swap.add(new VarInsnNode(Opcodes.ALOAD, 0));
        swap.add(new FieldInsnNode(Opcodes.GETFIELD, automatonOwner, "auto", AUTOMATON));
        swap.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PAUSE_HELPER, helperMethod, helperDesc, false));
        swap.add(new FieldInsnNode(Opcodes.PUTFIELD, automatonOwner, "auto", AUTOMATON));
        return swap;
    }

    private static ClassNode read(byte[] classBytes) {
        ClassNode node = new ClassNode();
        new ClassReader(classBytes).accept(node, 0);
        return node;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static MethodNode method(ClassNode owner, String name, String desc) {
        return owner.methods.stream()
                .filter(candidate -> candidate.name.equals(name) && candidate.desc.equals(desc))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(owner.name + "." + name + desc + " not found"));
    }

    private static int localSlot(MethodNode method, String name, String desc) {
        List<LocalVariableNode> matches = method.localVariables.stream()
                .filter(local -> local.name.equals(name) && local.desc.equals(desc))
                .toList();
        if (matches.size() != 1) {
            throw new IllegalStateException("Expected one local '" + name + "', found " + matches.size());
        }
        return matches.get(0).index;
    }

    private static AbstractInsnNode nextReal(AbstractInsnNode insn) {
        AbstractInsnNode next = insn.getNext();
        while (next != null && next.getOpcode() < 0) {
            next = next.getNext();
        }
        return next;
    }
}

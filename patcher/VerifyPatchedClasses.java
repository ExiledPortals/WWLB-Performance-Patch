import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;

public final class VerifyPatchedClasses {

    private static final String[] CLASSES = {
            "data.scripts.campaign.econ.conditions.derelictEscort.niko_MPC_derelictEscort",
            "data.scripts.campaign.econ.conditions.terrain.hyperspace.niko_MPC_realspaceHyperspace",
            "mpcperfpatch.StormSimulationPause",
            "mpcperfpatch.PausedAutomaton",
    };

    public static void main(String[] jars) throws Exception {
        URL[] urls = new URL[jars.length];
        for (int i = 0; i < jars.length; i++) {
            urls[i] = Path.of(jars[i]).toUri().toURL();
        }
        try (URLClassLoader loader = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader())) {
            for (String className : CLASSES) {
                Class.forName(className, true, loader);
                System.out.println("verified " + className);
            }
        }
    }
}

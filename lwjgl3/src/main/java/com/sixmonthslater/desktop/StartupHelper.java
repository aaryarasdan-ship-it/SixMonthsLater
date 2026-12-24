package com.sixmonthslater.desktop;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

/**
 * Ensures macOS launches the JVM with -XstartOnFirstThread even when started
 * directly from a standalone JAR instead of via Gradle.
 */
public final class StartupHelper {
    private static final String JVM_RESTARTED_ARG = "jvmIsRestarted";

    private StartupHelper() {}

    public static boolean startNewJvmIfRequired() {
        String osName = System.getProperty("os.name").toLowerCase();
        if (!osName.contains("mac")) {
            return false;
        }

        if ("true".equals(System.getProperty(JVM_RESTARTED_ARG))) {
            return false;
        }

        List<String> inputArgs = ManagementFactory.getRuntimeMXBean().getInputArguments();
        for (String arg : inputArgs) {
            if ("-XstartOnFirstThread".equals(arg)) {
                return false;
            }
        }

        String javaExec = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        String classpath = System.getProperty("java.class.path");
        String mainClass = DesktopLauncher.class.getName();

        List<String> command = new ArrayList<>();
        command.add(javaExec);
        command.add("-XstartOnFirstThread");
        command.add("-D" + JVM_RESTARTED_ARG + "=true");
        command.add("-cp");
        command.add(classpath);
        command.add(mainClass);

        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.inheritIO();
            pb.start();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}

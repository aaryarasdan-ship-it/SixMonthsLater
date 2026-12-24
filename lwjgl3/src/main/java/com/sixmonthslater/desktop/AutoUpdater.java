package com.sixmonthslater.desktop;

import com.sixmonthslater.GameVersion;

import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight GitHub Releases self-updater.
 * On launch, checks https://api.github.com/repos/aaryarasdan-ship-it/SixMonthsLater/releases/latest
 * for a newer SixMonthsLater.jar, downloads it into ~/.sixmonthslater/bin/, and relaunches it
 * using the bundled JVM—so friends install the app once and receive updates automatically
 * without losing saves in ~/.sixmonthslater/saves/.
 */
public final class AutoUpdater {
    private static final String SKIP_PROP = "sml.skipUpdate";
    private static final String ASSET_NAME = "SixMonthsLater.jar";
    private static final String LATEST_API =
            "https://api.github.com/repos/" + GameVersion.GITHUB_REPO + "/releases/latest";

    private AutoUpdater() {}

    /**
     * Checks for updates and launches a newer cached/downloaded JAR if available.
     * Returns true if a newer JAR process was spawned (caller should exit).
     */
    public static boolean checkAndRelaunchIfUpdated() {
        if ("true".equals(System.getProperty(SKIP_PROP))) {
            return false;
        }

        Path binDir = Paths.get(System.getProperty("user.home"), ".sixmonthslater", "bin");
        Path cachedJar = binDir.resolve(ASSET_NAME);
        Path versionFile = binDir.resolve("version.txt");

        String cachedVersion = readCachedVersion(versionFile);
        String bestLocalVersion = compareVersions(cachedVersion, GameVersion.VERSION) > 0
                ? cachedVersion : GameVersion.VERSION;

        // 1. Check GitHub Releases (fast timeout so offline play starts immediately)
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(4))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(LATEST_API))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SixMonthsLater-Updater/" + GameVersion.VERSION)
                    .GET()
                    .build();

            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                String body = resp.body();
                String remoteTag = extractJsonString(body, "tag_name");
                String downloadUrl = extractAssetUrl(body, ASSET_NAME);

                if (remoteTag != null && downloadUrl != null) {
                    String remoteVersion = normalizeVersion(remoteTag);
                    if (compareVersions(remoteVersion, bestLocalVersion) > 0) {
                        System.out.println("[Updater] Downloading Six Months Later v" + remoteVersion + "...");
                        Files.createDirectories(binDir);
                        Path tmpFile = binDir.resolve(ASSET_NAME + ".tmp");

                        HttpRequest dlReq = HttpRequest.newBuilder()
                                .uri(URI.create(downloadUrl))
                                .timeout(Duration.ofSeconds(45))
                                .header("User-Agent", "SixMonthsLater-Updater/" + GameVersion.VERSION)
                                .GET()
                                .build();
                        HttpResponse<InputStream> dlResp = client.send(dlReq, HttpResponse.BodyHandlers.ofInputStream());
                        if (dlResp.statusCode() == 200) {
                            try (InputStream in = dlResp.body()) {
                                Files.copy(in, tmpFile, StandardCopyOption.REPLACE_EXISTING);
                            }
                            Files.move(tmpFile, cachedJar, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                            Files.writeString(versionFile, remoteVersion, StandardCharsets.UTF_8);
                            cachedVersion = remoteVersion;
                            System.out.println("[Updater] Updated to v" + remoteVersion + "!");
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // Offline or GitHub unreachable — continue launching locally without blocking gameplay
        }

        // 2. If cached JAR is newer than our currently running bundled version, launch it
        if (Files.exists(cachedJar) && compareVersions(cachedVersion, GameVersion.VERSION) > 0) {
            return spawnUpdatedJar(cachedJar);
        }
        return false;
    }

    private static boolean spawnUpdatedJar(Path jarPath) {
        try {
            String javaExec = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
            String osName = System.getProperty("os.name").toLowerCase();

            List<String> cmd = new ArrayList<>();
            cmd.add(javaExec);
            if (osName.contains("mac")) {
                cmd.add("-XstartOnFirstThread");
            }
            cmd.add("--enable-native-access=ALL-UNNAMED");
            cmd.add("-D" + SKIP_PROP + "=true");
            cmd.add("-DjvmIsRestarted=true");
            cmd.add("-jar");
            cmd.add(jarPath.toAbsolutePath().toString());

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.inheritIO();
            pb.start();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static String readCachedVersion(Path versionFile) {
        try {
            if (Files.exists(versionFile)) {
                return normalizeVersion(Files.readString(versionFile, StandardCharsets.UTF_8).trim());
            }
        } catch (Exception ignored) {}
        return "0.0.0";
    }

    private static String normalizeVersion(String v) {
        if (v == null) return "0.0.0";
        v = v.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        return v;
    }

    static int compareVersions(String a, String b) {
        String[] pa = normalizeVersion(a).split("\\.");
        String[] pb = normalizeVersion(b).split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int na = (i < pa.length) ? parseIntSafe(pa[i]) : 0;
            int nb = (i < pb.length) ? parseIntSafe(pb[i]) : 0;
            if (na != nb) return Integer.compare(na, nb);
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String extractJsonString(String json, String key) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]+)\"");
        Matcher m = p.matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static String extractAssetUrl(String json, String assetName) {
        Pattern p = Pattern.compile("\"browser_download_url\"\\s*:\\s*\"([^\"]*" + Pattern.quote(assetName) + ")\"");
        Matcher m = p.matcher(json);
        return m.find() ? m.group(1) : null;
    }
}

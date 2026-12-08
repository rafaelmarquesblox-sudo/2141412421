package com.thehollow;

import org.bukkit.Bukkit;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Extracts the bundled Resource Pack (containing all slim entity textures,
 * 8-legged deepslate spider model, custom items, paintings, fonts, and 7 OGG sounds)
 * directly from inside the plugin JAR into plugins/TheHollow/pack/ on every startup.
 */
public class EmbeddedPackManager {
    private final TheHollowPlugin plugin;
    private File extractedPackFile;
    private String sha1Hex = "";

    public EmbeddedPackManager(TheHollowPlugin plugin) {
        this.plugin = plugin;
    }

    public File getExtractedPackFile() {
        return extractedPackFile;
    }

    public String getSha1Hex() {
        return sha1Hex;
    }

    public void deployEmbeddedPack() {
        try (InputStream in = plugin.getResource("embedded_resourcepack.zip")) {
            if (in == null) return;
            File packDir = new File(plugin.getDataFolder(), "pack");
            if (!packDir.exists()) packDir.mkdirs();

            extractedPackFile = new File(packDir, "TheHollow_Pack.zip");
            try (FileOutputStream out = new FileOutputStream(extractedPackFile)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) != -1) {
                    out.write(buf, 0, len);
                }
            }

            byte[] bytes = Files.readAllBytes(extractedPackFile.toPath());
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
            }
            this.sha1Hex = sb.toString();

            // Send pack to any online player if resource-pack-url is configured in config.yml
            String url = plugin.getConfig().getString("resource-pack.url", "").trim();
            if (!url.isEmpty()) {
                String cfgSha = plugin.getConfig().getString("resource-pack.sha1", "").trim();
                String finalSha = cfgSha.isEmpty() ? this.sha1Hex : cfgSha;
                byte[] shaBytes = hexToBytes(finalSha);
                for (var p : Bukkit.getOnlinePlayers()) {
                    try {
                        p.setResourcePack(url, shaBytes);
                    } catch (Exception ignored) {
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private byte[] hexToBytes(String hex) {
        if (hex == null || hex.length() % 2 != 0) return new byte[20];
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < hex.length(); i += 2) {
            out[i / 2] = (byte) Integer.parseInt(hex.substring(i, i + 2), 16);
        }
        return out;
    }
}

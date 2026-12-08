package com.arquivo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Random;

/**
 * Advanced AI Chat & Proximity Voice Mimicry Engine:
 * - Generates natural Portuguese chat messages via Gemini API imitating another real player
 * - Simulates Proximity Voice Chat radio bursts with the 7 real OGG voice/laugh/chase cues
 */
public class VoiceAndChatMimicEngine {
    private final TheHollowPlugin plugin;
    private final PlayerRosterTracker roster;
    private final Random random = new Random();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .build();

    public VoiceAndChatMimicEngine(TheHollowPlugin plugin, PlayerRosterTracker roster) {
        this.plugin = plugin;
        this.roster = roster;
    }

    public boolean triggerVoiceAndChatMimic(Player victim, int realDay) {
        if (victim == null || !victim.isOnline()) return false;
        String stolenNick = roster.getOtherPlayerName(victim.getName());
        Location loc = victim.getLocation();

        // 1. Proximity Voice Chat burst (plays real voice OGG + animated waveform HUD)
        String[] voiceSounds = {
                "arquivo:inferno.death_threat",
                "arquivo:anomaly.whisper_voice",
                "arquivo:inferno.evil_laugh"
        };
        String chosenSound = voiceSounds[random.nextInt(voiceSounds.length)];
        Location voiceOrigin = loc.clone().add(loc.getDirection().setY(0).normalize().multiply(-2.2));
        victim.playSound(voiceOrigin, chosenSound, SoundCategory.VOICE, 1.0f, 1.0f);
        victim.sendActionBar(TextUtil.plain("§f" + stolenNick + " §a▂▅▇█▇▅▂ §7(0.8m atras de voce)"));

        // 2. Real Gemini API Chat Imitation (async so server never lags)
        String fallbackMsg = List.of(
                "mano vem aqui rapido, achei um negocio estranho na caverna",
                "ei " + victim.getName() + " para de andar atras de mim sem falar nada",
                "voce ouviu essa voz no voice chat agora??"
        ).get(random.nextInt(3));

        String prompt = "Finja ser um jogador brasileiro de Minecraft chamado '" + stolenNick + "' falando no chat do servidor survival "
                + "com seu amigo '" + victim.getName() + "' (Dia Real " + realDay + ", coordenadas X=" + loc.getBlockX() + " Y=" + loc.getBlockY() + " Z=" + loc.getBlockZ() + "). "
                + "Escreva APENAS UMA mensagem curta e natural de chat (maximo 85 caracteres, sem aspas, sem emojis, girias normais de Minecraft como 'mano', 'vem ca', 'olha isso') "
                + "para atrair o amigo ou assusta-lo sutilmente como se estivesse ali perto.";

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String aiLine = queryGeminiShortChat(prompt, fallbackMsg);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!victim.isOnline()) return;
                victim.sendMessage(TextUtil.plain("§7<" + stolenNick + "> §f" + aiLine));
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (victim.isOnline()) {
                        victim.sendActionBar(TextUtil.plain("§7..." + stolenNick + " esta longe demais para usar o voice chat..."));
                    }
                }, 55L);
            }, 25L);
        });

        return true;
    }

    private String queryGeminiShortChat(String prompt, String fallback) {
        if (!plugin.getConfig().getBoolean("hollow-brain-ai.llm.enabled", false)) {
            return fallback;
        }
        try {
            String apiKey = plugin.getConfig().getString("hollow-brain-ai.llm.gemini-api-key", "").trim();
            if (apiKey.isEmpty()) return fallback;
            String model = plugin.getConfig().getString("hollow-brain-ai.llm.gemini-model", "gemini-2.5-flash");
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey;

            JsonObject textPart = new JsonObject();
            textPart.addProperty("text", prompt);
            JsonArray parts = new JsonArray();
            parts.add(textPart);
            JsonObject contentObj = new JsonObject();
            contentObj.add("parts", parts);
            JsonArray contents = new JsonArray();
            contents.add(contentObj);
            JsonObject rootReq = new JsonObject();
            rootReq.add("contents", contents);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(rootReq.toString(), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() == 200) {
                JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
                JsonArray candidates = root.getAsJsonArray("candidates");
                if (candidates != null && !candidates.isEmpty()) {
                    JsonObject content = candidates.get(0).getAsJsonObject().getAsJsonObject("content");
                    if (content != null && content.has("parts")) {
                        StringBuilder sb = new StringBuilder();
                        for (JsonElement el : content.getAsJsonArray("parts")) {
                            JsonObject pObj = el.getAsJsonObject();
                            if (pObj.has("text")) sb.append(pObj.get("text").getAsString());
                        }
                        String clean = sb.toString().replace("\n", " ").replace("\"", "").trim();
                        if (!clean.isEmpty()) {
                            return clean.length() > 110 ? clean.substring(0, 110) : clean;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}

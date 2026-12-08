package com.arquivo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * AI Narrative Engine for encrypted analog-horror books (Gemini API via Gson + 50% illustrated page).
 */
public class LoreBookEngine {
    private final TheHollowPlugin plugin;
    private final RealTimeClock clock;
    private final PlayerRosterTracker roster;
    private final RelicGalleryEngine relicGallery;
    private final CipherAndMorseEngine cipherEngine = new CipherAndMorseEngine();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(7))
            .build();

    public LoreBookEngine(TheHollowPlugin plugin, RealTimeClock clock,
                          PlayerRosterTracker roster, RelicGalleryEngine relicGallery) {
        this.plugin = plugin;
        this.clock = clock;
        this.roster = roster;
        this.relicGallery = relicGallery;
    }


    public void generateMilestoneBookForChest(Player player, PlayerData data, int bookNumber, int realDay, org.bukkit.inventory.Inventory chestInv) {
        String otherPlayer = roster.getOtherPlayerName(player.getName());
        String allPlayers = roster.getFormattedPlayerList(5);
        String realTimestamp = clock.formatBrNow();
        String playtimeStr = RealTimeClock.formatPlaytime(data.getPlaytimeSeconds());

        String fallback = buildContextualFallback(bookNumber, player.getName(), otherPlayer, realDay, realTimestamp, playtimeStr, data);
        String prompt = "Voce e o arquivista de um misterio analogico serio e sombrio dentro de um servidor survival de Minecraft. "
                + "Escreva o conteudo do Livro #" + bookNumber + " de 5 encontrado escondido dentro do bau do jogador em portugues (entre 340 e 500 caracteres, SEM emojis, SEM markdown). "
                + "Inclua um pequeno trecho de dialogo interceptado entre " + player.getName() + " e " + otherPlayer + ". "
                + "Jogadores conhecidos: " + allPlayers + "; Dia Real: " + realDay + " (" + realTimestamp + "); "
                + "Tempo jogado: " + playtimeStr + "; Base: " + data.getLastBaseCoords() + "; Resumo anterior: " + data.getLastBookSummary() + ". "
                + "Cite que o ritual de contencao esta sempre incompleto e nunca revela o 4o passo.";

        int attachRelicId = relicGallery.shouldAttachImageToMilestoneBook() ? relicGallery.pickRelicIdForPlayer(data) : -1;

        generateBookAsync("REGISTRO_00" + bookNumber + "_HOLLOW", prompt, fallback, attachRelicId, player.getName(), otherPlayer, realDay, book -> {
            if (attachRelicId >= 1) data.markRelicDiscovered(attachRelicId);
            if (book.getItemMeta() instanceof BookMeta bm) {
                bm.addPages(Component.text(cipherEngine.buildIncompleteRitualFragment(player.getName(), otherPlayer, realDay)));
                book.setItemMeta(bm);
            }
            if (chestInv != null && chestInv.firstEmpty() != -1) {
                chestInv.addItem(book);
            } else if (player.isOnline()) {
                player.getInventory().addItem(book);
            }
            if (player.isOnline()) {
                player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.95f, 0.72f);
            }
        });
    }

    public void generateAndGiveMilestoneBook(Player player, PlayerData data, int bookNumber, int realDay) {
        String otherPlayer = roster.getOtherPlayerName(player.getName());
        String allPlayers = roster.getFormattedPlayerList(5);
        String realTimestamp = clock.formatBrNow();
        String playtimeStr = RealTimeClock.formatPlaytime(data.getPlaytimeSeconds());

        String fallback = buildContextualFallback(bookNumber, player.getName(), otherPlayer, realDay, realTimestamp, playtimeStr, data);

        String prompt = "Voce e o arquivista de um misterio analogico serio e sombrio dentro de um servidor survival de Minecraft. "
                + "Escreva o conteudo do Livro #" + bookNumber + " de 5 em portugues (entre 340 e 500 caracteres, SEM emojis, SEM markdown). "
                + "Inclua um pequeno trecho de dialogo interceptado entre os jogadores reais do servidor (" + player.getName() + " e " + otherPlayer + "). "
                + "Dados reais do servidor: "
                + "Leitor: " + player.getName() + "; "
                + "Outro jogador: " + otherPlayer + "; "
                + "Todos os jogadores conhecidos: " + allPlayers + "; "
                + "Dia Real: " + realDay + " (" + realTimestamp + "); "
                + "Tempo jogado: " + playtimeStr + "; "
                + "Base mapeada: " + data.getLastBaseCoords() + "; "
                + "Resumo anterior: " + data.getLastBookSummary() + ". "
                + "Mantenha tom de terror psicologico sutil, fotografias perdidas, piramides de arenito e observacao silenciosa.";

        int attachRelicId = relicGallery.shouldAttachImageToMilestoneBook() ? relicGallery.pickRelicIdForPlayer(data) : -1;

        generateBookAsync("REGISTRO_00" + bookNumber + "_HOLLOW", prompt, fallback, attachRelicId, player.getName(), otherPlayer, realDay, book -> {
            if (!player.isOnline()) return;
            if (attachRelicId >= 1) data.markRelicDiscovered(attachRelicId);
            player.getInventory().addItem(book);
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.95f, 0.72f);
        });
    }

    public void generatePyramidLoreBookAsync(String discoverer, String otherPlayer, int realDay, String brDate, int x, int z, Consumer<ItemStack> callback) {
        String fallback = "ARQUIVO DA PIRAMIDE // DIA REAL " + realDay + "\n"
                + "Data: " + brDate + " | Setor (" + x + ", " + z + ")\n\n"
                + "[TRANSCRICAO INTERCEPTADA]\n"
                + otherPlayer + ": Voce deixou aquela fotografia perto da minha base?\n"
                + discoverer + ": Eu nem desci nessa caverna hoje...\n\n"
                + "O Totem, a Camera Analogica e o Gravador aqui selados pertencem a quem abrir o sarcofago.";

        String prompt = "Escreva o texto de um diario antigo encontrado dentro do sarcofago de uma piramide secreta no Minecraft "
                + "(portugues, 320 a 460 caracteres, tom serio de terror analogico e arqueologia proibida, sem emojis). "
                + "Inclua duas linhas de dialogo entre " + discoverer + " e " + otherPlayer + ", cite o Dia Real " + realDay + " (" + brDate + ") "
                + "e as coordenadas X=" + x + ", Z=" + z + ".";

        int attachRelicId = relicGallery.shouldAttachImageToMilestoneBook() ? (1 + (Math.abs(x + z) % 9)) : -1;
        generateBookAsync("CODICE_DA_PIRAMIDE", prompt, fallback, attachRelicId, discoverer, otherPlayer, realDay, callback);
    }

    private void generateBookAsync(String title, String prompt, String fallback, int attachRelicId,
                                   String discoverer, String otherPlayer, int realDay, Consumer<ItemStack> callback) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String rawText = queryGemini(prompt, fallback);
            List<String> pages = paginateText(rawText, 225);

            Bukkit.getScheduler().runTask(plugin, () -> {
                ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
                BookMeta meta = (BookMeta) book.getItemMeta();
                if (meta != null) {
                    meta.title(Component.text(title));
                    meta.author(Component.text("Observador"));
                    meta.setCustomModelData(attachRelicId >= 1 ? CustomItemFactory.CMD_ILLUSTRATED_CODEX : CustomItemFactory.CMD_ENCRYPTED_BOOK);
                    for (String page : pages) {
                        meta.addPages(Component.text(page));
                    }
                    if (attachRelicId >= 1) {
                        meta.addPages(relicGallery.buildInlineImageBookPage(attachRelicId, discoverer, otherPlayer, realDay));
                    }
                    book.setItemMeta(meta);
                }
                callback.accept(book);
            });
        });
    }

    private String buildContextualFallback(int bookNumber, String player, String other, int realDay, String ts, String played, PlayerData data) {
        return switch (bookNumber) {
            case 1 -> "REGISTRO 001 // " + ts + "\n"
                    + "Tempo conectado: " + played + "\n\n"
                    + "[AUDIO_01]\n"
                    + other + ": Voce ouviu passos atras da parede?\n"
                    + player + ": Achei que fosse voce minerando perto de " + data.getLastBaseCoords() + ".\n\n"
                    + "Nenhuma outra entidade estava conectada nesse setor.";
            case 2 -> "REGISTRO 002 // DIA REAL " + realDay + "\n"
                    + "(" + ts + ")\n\n"
                    + "[AUDIO_02]\n"
                    + player + ": Tem uma piramide de arenito que nao estava aqui ontem.\n"
                    + other + ": Procure a Chave de Arenito na parede oeste antes de descer.\n\n"
                    + "O sarcofago subterraneo permanece trancado.";
            case 3 -> "REGISTRO 003 // DIA REAL " + realDay + "\n"
                    + "(" + ts + ")\n\n"
                    + "Foram registrados " + data.getCavesVisited() + " acessos subterraneos na conta de " + player + ".\n\n"
                    + other + ": Minhas tochas apagaram sozinhas.\n"
                    + "Use uma Lanterna Estatica na mao secundaria ou um Amuleto de Calma.";
            case 4 -> "REGISTRO 004 // DIA REAL " + realDay + "\n"
                    + "(" + ts + ")\n\n"
                    + "[FOTOGRAFIA_CAPTURADA]\n"
                    + "A imagem de " + data.getLastBaseCoords() + " foi arquivada sem autorizacao.\n\n"
                    + other + ": Quem tirou foto da nossa base?\n"
                    + "Use o Gravador de Campo para rastrear os fragmentos perdidos.";
            default -> "REGISTRO 005 // ULTIMOS DIAS\n"
                    + "(" + ts + ")\n\n"
                    + "Sincronizacao completa apos " + played + " de observacao continua.\n\n"
                    + other + ": " + player + ", voce ainda esta ai?\n"
                    + "O arquivo foi selado permanentemente.";
        };
    }

    public static List<String> paginateText(String text, int maxCharsPerPage) {
        List<String> pages = new ArrayList<>();
        if (text == null || text.isBlank()) {
            pages.add("...");
            return pages;
        }
        String normalized = text.replace("\r\n", "\n").trim();
        String[] words = normalized.split(" ");
        StringBuilder current = new StringBuilder();

        for (String word : words) {
            if (current.length() + word.length() + 1 > maxCharsPerPage && current.length() > 0) {
                pages.add(current.toString().trim());
                current.setLength(0);
            }
            if (current.length() > 0) current.append(" ");
            current.append(word);
        }
        if (current.length() > 0) {
            pages.add(current.toString().trim());
        }
        return pages;
    }

    private String queryGemini(String prompt, String fallback) {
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
                    JsonObject cand0 = candidates.get(0).getAsJsonObject();
                    JsonObject content = cand0.getAsJsonObject("content");
                    if (content != null && content.has("parts")) {
                        JsonArray respParts = content.getAsJsonArray("parts");
                        StringBuilder sb = new StringBuilder();
                        for (JsonElement el : respParts) {
                            JsonObject pObj = el.getAsJsonObject();
                            if (pObj.has("text")) sb.append(pObj.get("text").getAsString());
                        }
                        String parsed = sb.toString().trim();
                        if (!parsed.isEmpty()) return parsed;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}

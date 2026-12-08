package com.arquivo;

import org.bukkit.entity.Player;

/**
 * Progressive survival missions that guide players through the mystery without
 * ever giving away the full truth.
 */
public class MissionEngine {
    public void sendMissionsToPlayer(Player player, PlayerData data, int realDay) {
        boolean m1 = data.getUnlockedBooksCount() >= 1;
        boolean m2 = data.getPhotosCapturedForPlayer() >= 1;
        boolean m3 = data.getDiscoveredRelicsCount() >= 1;
        boolean m4 = data.getPyramidsSpawnedForPlayer() >= 1 || realDay >= 3;
        boolean m5 = data.getDiscoveredRelicsCount() >= 5;

        player.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
        player.sendMessage(TextUtil.plain("§4§lMISSOES DO ARQUIVO §8- §f" + player.getName()));
        player.sendMessage(TextUtil.plain((m1 ? "§a[OK] " : "§c[ ] ") + "§71. Encontrar o 1o Registro escondido em um bau (2h jogadas)"));
        player.sendMessage(TextUtil.plain((m2 ? "§a[OK] " : "§c[ ] ") + "§72. Revelar uma Fotografia do proprio mundo (Camera ou anomalia)"));
        player.sendMessage(TextUtil.plain((m3 ? "§a[OK] " : "§c[ ] ") + "§73. Descobrir 1 das 9 Imagens Raras (estantes/baus/livros)"));
        player.sendMessage(TextUtil.plain((m4 ? "§a[OK] " : "§c[ ] ") + "§74. Sobreviver ate o Dia Real 3 e investigar a Piramide Monumental"));
        player.sendMessage(TextUtil.plain((m5 ? "§a[OK] " : "§c[ ] ") + "§75. Forjar o Selo de Contencao [INCOMPLETO] e enfrentar o Observador"));
        player.sendMessage(TextUtil.plain("§8Dica: use §f/hollow crafts §8para ver as receitas de sobrevivencia."));
        player.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
    }
}

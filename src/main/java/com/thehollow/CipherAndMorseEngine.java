package com.arquivo;

import java.util.Map;
import java.util.Random;

/**
 * Generates real Morse code, Caesar ciphers, and permanently incomplete containment
 * fragments so players can decode real clues while the final truth stays unsolvable.
 */
public class CipherAndMorseEngine {
    private static final Map<Character, String> MORSE = Map.ofEntries(
            Map.entry('A', ".-"), Map.entry('B', "-..."), Map.entry('C', "-.-."),
            Map.entry('D', "-.."), Map.entry('E', "."), Map.entry('F', "..-."),
            Map.entry('G', "--."), Map.entry('H', "...."), Map.entry('I', ".."),
            Map.entry('J', ".---"), Map.entry('K', "-.-"), Map.entry('L', ".-.."),
            Map.entry('M', "--"), Map.entry('N', "-."), Map.entry('O', "---"),
            Map.entry('P', ".--."), Map.entry('Q', "--.-"), Map.entry('R', ".-."),
            Map.entry('S', "..."), Map.entry('T', "-"), Map.entry('U', "..-"),
            Map.entry('V', "...-"), Map.entry('W', ".--"), Map.entry('X', "-..-"),
            Map.entry('Y', "-.--"), Map.entry('Z', "--.."),
            Map.entry('0', "-----"), Map.entry('1', ".----"), Map.entry('2', "..---"),
            Map.entry('3', "...--"), Map.entry('4', "....-"), Map.entry('5', "....."),
            Map.entry('6', "-...."), Map.entry('7', "--..."), Map.entry('8', "---.."),
            Map.entry('9', "----."), Map.entry(' ', "/")
    );

    private static final String[] SECRET_PHRASES = {
            "NAO OLHE PARA TRAS",
            "ELE COPIA SEUS PASSOS",
            "O QUARTO SELO NAO EXISTE",
            "ABRA O BAU EM SILENCIO",
            "ELE JA ESTAVA AQUI"
    };

    private final Random random = new Random();

    public String toMorse(String plain) {
        StringBuilder sb = new StringBuilder();
        for (char c : plain.toUpperCase().toCharArray()) {
            String code = MORSE.get(c);
            if (code != null) {
                if (sb.length() > 0) sb.append(" ");
                sb.append(code);
            }
        }
        return sb.toString();
    }

    public String caesar(String plain, int shift) {
        StringBuilder sb = new StringBuilder();
        for (char c : plain.toUpperCase().toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                sb.append((char) ('A' + (c - 'A' + shift + 26) % 26));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public String randomMorseTransmission() {
        String phrase = SECRET_PHRASES[random.nextInt(SECRET_PHRASES.length)];
        return toMorse(phrase);
    }

    public String buildIncompleteRitualFragment(String playerName, String otherPlayer, int realDay) {
        String phrase = SECRET_PHRASES[random.nextInt(SECRET_PHRASES.length)];
        String morse = toMorse(phrase);
        String shifted = caesar("CONTENCAO FALHOU " + otherPlayer, 3);
        return "PROTOCOLO DE CONTENCAO // D" + realDay + "\n"
                + "Alvo: [INDETERMINADO]\n\n"
                + "Passo 1: Forjar Lamina de Estatica\n"
                + "Passo 2: Ativar Selo Incompleto\n"
                + "Passo 3: " + shifted + "\n"
                + "Passo 4: [DADO CORROMPIDO - IMPOSSIVEL DECIFRAR]\n\n"
                + "MORSE: " + morse + "\n"
                + "Obs: " + playerName + ", ele nao morre. Apenas recua.";
    }
}

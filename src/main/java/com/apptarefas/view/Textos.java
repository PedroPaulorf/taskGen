package com.apptarefas.view;

import com.apptarefas.model.Lembrete;

import java.util.regex.Pattern;

/**
 * Textos como aparecem na tela: sem emojis. Títulos antigos e textos vindos dos services
 * (motivos, técnica, streak) podem ter emoji; ele sai só na exibição, o dado não muda.
 */
final class Textos {

    private static final Pattern EMOJI = Pattern.compile(
            "[\\x{1F000}-\\x{1FAFF}\\x{2300}-\\x{23FF}\\x{2600}-\\x{27BF}\\x{2B00}-\\x{2BFF}\\x{25B6}\\x{FE0F}\\x{200D}\\x{20E3}]+\\s*");

    private Textos() {
    }

    static String limpo(String t) {
        if (t == null) return "";
        String s = EMOJI.matcher(t).replaceAll("").strip();
        return s.isEmpty() ? t : s; // um título só de emoji não pode virar uma linha vazia
    }

    static String titulo(Lembrete l) {
        return limpo(l.getTitulo());
    }
}

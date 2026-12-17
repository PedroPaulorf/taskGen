package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.service.TimerService;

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

    /** Rótulo embaixo do tempo: "Foco · ciclo 2 de 4", "Foco · meta de 9 min", "Pausa curta"... */
    static String fase(TimerService.Fase fase, String info) {
        String t = limpo(info)
                .replaceAll("ciclo (\\d+)/(\\d+)", "ciclo $1 de $2")
                .replaceAll("Streak: (\\d+ dias?)\\s+•\\s+Meta: (\\d+ min)", "meta de $2\nSequência: $1")
                .replace("cumprida! meta", "cumprida!\nNova meta")
                .replace("Pausa longa! ", "Pausa longa · ");
        String nome = fase == TimerService.Fase.PAUSA ? "Pausa" : "Foco";
        if (t.startsWith(nome) || t.startsWith("Meta")) return t;
        return nome + (t.startsWith("Você") || t.startsWith("Foque") ? "\n" : " · ") + t;
    }
}

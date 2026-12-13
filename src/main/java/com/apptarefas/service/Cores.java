package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.TipoTarefa;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Paleta de cores das tarefas e a regra de contraste do texto. */
public final class Cores {

    public record Opcao(String nome, String hex) {}

    /** 8 cores escolhidas para ficarem harmoniosas no tema escuro. */
    public static final List<Opcao> PALETA = List.of(
            new Opcao("Roxo", "#8B5CF6"),
            new Opcao("Azul", "#3B82F6"),
            new Opcao("Ciano", "#22B8CF"),
            new Opcao("Verde", "#34C77B"),
            new Opcao("Amarelo", "#F5C542"),
            new Opcao("Laranja", "#FF8A3D"),
            new Opcao("Rosa", "#F062A8"),
            new Opcao("Cinza", "#6B7690"));

    public static final String TEXTO_CLARO = "#FFFFFF";
    public static final String TEXTO_ESCURO = "#1A1C24";

    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");
    /** Acima dessa luminância o fundo é claro demais para texto branco. */
    private static final double LIMITE_CLARO = 0.35;

    private Cores() {
    }

    /** "#abcdef" → "#ABCDEF"; qualquer coisa inválida (ou null) → null (= padrão do tipo). */
    public static String normalizar(String hex) {
        if (hex == null || !HEX.matcher(hex.trim()).matches()) return null;
        return hex.trim().toUpperCase(Locale.ROOT);
    }

    /** Cor que a tarefa mostra: a escolhida ou, sem escolha, a do tipo. */
    public static String corDe(Lembrete l) {
        String escolhida = normalizar(l.getCor());
        return escolhida != null ? escolhida : l.getTipo().getCor();
    }

    public static String corPadrao(TipoTarefa tipo) {
        return tipo.getCor();
    }

    /** Fundo claro (amarelo, verde, ciano...) pede texto escuro. */
    public static boolean pedeTextoEscuro(String hex) {
        String h = normalizar(hex);
        if (h == null) return false;
        return luminancia(h) > LIMITE_CLARO;
    }

    public static String corDoTexto(String fundo) {
        return pedeTextoEscuro(fundo) ? TEXTO_ESCURO : TEXTO_CLARO;
    }

    /** Luminância relativa (WCAG), de 0 (preto) a 1 (branco). */
    /** "#7C5CFF", 0.2 → "rgba(124, 92, 255, 0.2)" (para o fundo suave dos blocos). Hex inválido vira cinza. */
    public static String comOpacidade(String hex, double alfa) {
        String h = normalizar(hex);
        if (h == null) h = "#6B7690";
        int r = Integer.parseInt(h.substring(1, 3), 16);
        int g = Integer.parseInt(h.substring(3, 5), 16);
        int b = Integer.parseInt(h.substring(5, 7), 16);
        double a = Math.max(0, Math.min(1, alfa));
        return "rgba(" + r + ", " + g + ", " + b + ", " + (a == Math.rint(a) ? String.valueOf((int) a) : String.valueOf(a)) + ")";
    }

    static double luminancia(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        return 0.2126 * canal((rgb >> 16) & 0xFF) + 0.7152 * canal((rgb >> 8) & 0xFF) + 0.0722 * canal(rgb & 0xFF);
    }

    private static double canal(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}

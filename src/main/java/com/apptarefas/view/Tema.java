package com.apptarefas.view;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import com.apptarefas.model.Lembrete;
import com.apptarefas.service.Cores;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.text.Font;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Aparência do app: tema claro/escuro (trocado em tempo real), fontes embutidas e os tons
 * pastel das tarefas. As cores de cada tema ficam no styles.css (.tema-claro / .tema-escuro).
 */
public final class Tema {

    private static final String CSS = Tema.class.getResource("/com/apptarefas/styles.css").toExternalForm();
    private static final List<String> FONTES = List.of("Poppins-Regular", "Poppins-Medium", "Poppins-SemiBold",
            "PoppinsTabular-Regular", "PoppinsTabular-SemiBold");

    private static final String LARANJA = "#E8A06A", AZUL = "#6FA8DC", VERDE = "#7DBE6E", LILAS = "#B48AD0";

    /** As 4 cores oferecidas; o hex é o que fica salvo na tarefa, a tela mostra {@link #pastel}. */
    static final List<Cores.Opcao> OPCOES = List.of(
            new Cores.Opcao("Laranja", "#FF8A3D"),
            new Cores.Opcao("Azul", "#3B82F6"),
            new Cores.Opcao("Verde", "#34C77B"),
            new Cores.Opcao("Lilás", "#8B5CF6"));

    /** Raízes das janelas abertas (fracas: um modal fechado some sozinho da lista). */
    private static final Set<Parent> raizes = Collections.newSetFromMap(new WeakHashMap<>());
    private static boolean escuro;

    private Tema() {
    }

    /** Registra a Poppins embutida. Chamar uma vez, antes de montar a interface. */
    public static void carregarFontes() {
        for (String f : FONTES) {
            try (InputStream in = Tema.class.getResourceAsStream("/fonts/" + f + ".ttf")) {
                if (in == null || Font.loadFont(in, 14) == null) System.err.println("Fonte não carregada: " + f);
            } catch (IOException e) {
                System.err.println("Fonte não carregada: " + f + " (" + e.getMessage() + ")");
            }
        }
    }

    /** Aplica o tema no app inteiro, inclusive nas janelas já abertas. */
    public static void definir(boolean temaEscuro) {
        escuro = temaEscuro;
        String base = (escuro ? new PrimerDark() : new PrimerLight()).getUserAgentStylesheet();
        if (!base.equals(Application.getUserAgentStylesheet())) Application.setUserAgentStylesheet(base);
        raizes.forEach(Tema::marcar);
    }

    /** Para diálogos do JavaFX, que criam a própria cena: veste o DialogPane. */
    public static void vestir(Parent raiz) {
        if (!raiz.getStylesheets().contains(CSS)) raiz.getStylesheets().add(CSS);
        raizes.add(raiz);
        marcar(raiz);
    }

    /** Janela com cena própria: o CSS na cena vale também para menus e dicas abertos a partir dela. */
    public static void vestir(Scene cena) {
        cena.getStylesheets().add(CSS);
        raizes.add(cena.getRoot());
        marcar(cena.getRoot());
    }

    private static void marcar(Parent raiz) {
        String classe = escuro ? "tema-escuro" : "tema-claro";
        if (raiz.getStyleClass().contains(classe)) return;
        raiz.getStyleClass().removeAll("tema-claro", "tema-escuro");
        raiz.getStyleClass().add(classe);
    }

    /** Cor da tarefa como aparece na tela. */
    static String corDe(Lembrete l) {
        return pastel(Cores.corDe(l));
    }

    /** Tom pastel das cores antigas (tipos e paleta de 8), sem mexer no que está salvo. */
    static String pastel(String hex) {
        return switch (hex) {
            case "#FF5C7A", "#FF8A3D", "#F5C542" -> LARANJA;            // prova, laranja, amarelo
            case "#7C5CFF", "#3B82F6", "#22B8CF", "#6B7690" -> AZUL;    // estudo, azul, ciano, cinza
            case "#5B6B8C", "#34C77B" -> VERDE;                         // trabalho/outro, verde
            case "#F5A524", "#8B5CF6", "#F062A8" -> LILAS;              // apresentação, roxo, rosa
            default -> hex;
        };
    }
}

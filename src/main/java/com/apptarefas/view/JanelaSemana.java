package com.apptarefas.view;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;

/**
 * Calendário semanal numa janela flutuante sobre o app (fundo desfocado e escurecido).
 * Só hospeda a {@link CalendarioTab}; fecha no X, com Esc ou clicando fora.
 */
public class JanelaSemana {

    private static final Duration FADE = Duration.millis(120);
    private static final double DESFOQUE = 6;

    private final StackPane raiz;
    private final Node fundo;
    private final CalendarioTab semana;
    private final GaussianBlur desfoque = new GaussianBlur(0);
    private final Button fechar = new Button(null, new FontIcon(Feather.X));
    private final StackPane camada;
    private Timeline anim;
    private boolean aberta;

    private final EventHandler<KeyEvent> esc = e -> {
        if (e.getCode() != KeyCode.ESCAPE) return;
        e.consume();
        fechar();
    };
    /** O Tab não pode levar o foco para os botões desfocados de trás. */
    private final ChangeListener<Node> prenderFoco = (o, antes, agora) -> {
        for (Node n = agora; n != null; n = n.getParent()) {
            if (n == getFundo()) {
                javafx.application.Platform.runLater(this::focar);
                return;
            }
        }
    };

    /**
     * @param raiz  onde a janela aparece (raiz da cena; os avisos continuam por cima)
     * @param fundo conteúdo que fica desfocado enquanto ela está aberta
     */
    public JanelaSemana(StackPane raiz, Node fundo, CalendarioTab semana) {
        this.raiz = raiz;
        this.fundo = fundo;
        this.semana = semana;

        fechar.getStyleClass().addAll("flat", "botao-icone", "janela-fechar");
        fechar.setTooltip(new Tooltip("Fechar (Esc)"));
        fechar.setAccessibleText("Fechar o calendário");
        fechar.setOnAction(e -> fechar());
        Node cabecalho = semana.getCabecalhoSemana();
        HBox.setHgrow(cabecalho, Priority.ALWAYS);
        HBox topo = new HBox(16, cabecalho, fechar);
        topo.getStyleClass().add("janela-topo");

        VBox.setVgrow(semana.getContent(), Priority.ALWAYS);
        VBox janela = new VBox(topo, semana.getContent());
        janela.getStyleClass().add("janela-semana");
        janela.setMinSize(0, 0);

        Region escuro = new Region();
        escuro.getStyleClass().add("janela-escuro");
        escuro.setOnMouseClicked(e -> fechar());
        camada = new StackPane(escuro, janela) {
            /** Margem de 80×48 numa tela de 1440×900, diminuindo até 16 na janela mínima. */
            @Override
            protected void layoutChildren() {
                double w = getWidth(), h = getHeight();
                double mx = Math.max(16, Math.min(80, (w - 960) / 6));
                double my = Math.max(16, Math.min(48, (h - 640) * 0.185));
                escuro.resizeRelocate(0, 0, w, h);
                janela.resizeRelocate(snapPositionX(mx), snapPositionY(my),
                        snapSizeX(w - 2 * mx), snapSizeY(h - 2 * my));
            }
        };
        camada.setMinSize(0, 0);
    }

    private Node getFundo() {
        return fundo;
    }

    /** Abre na semana desse dia. */
    public void abrir(LocalDate dia) {
        semana.mostrarSemanaDe(dia);
        if (aberta) return;
        aberta = true;
        if (!raiz.getChildren().contains(camada)) {
            camada.setOpacity(0);
            raiz.getChildren().add(raiz.getChildren().indexOf(fundo) + 1, camada);
        }
        camada.setMouseTransparent(false);
        fundo.setEffect(desfoque);
        Scene cena = raiz.getScene();
        cena.addEventHandler(KeyEvent.KEY_PRESSED, esc);
        cena.focusOwnerProperty().addListener(prenderFoco);
        focar();
        animar(1, DESFOQUE, null);
    }

    public void fechar() {
        if (!aberta || semana.arrastando()) return;
        aberta = false;
        camada.setMouseTransparent(true);
        Scene cena = raiz.getScene();
        cena.removeEventHandler(KeyEvent.KEY_PRESSED, esc);
        cena.focusOwnerProperty().removeListener(prenderFoco);
        animar(0, 0, () -> {
            raiz.getChildren().remove(camada);
            fundo.setEffect(null);
        });
    }

    private void focar() {
        if (aberta) fechar.requestFocus();
    }

    private void animar(double opacidade, double raio, Runnable fim) {
        if (anim != null) anim.stop();
        anim = new Timeline(new KeyFrame(FADE,
                new KeyValue(camada.opacityProperty(), opacidade),
                new KeyValue(desfoque.radiusProperty(), raio)));
        if (fim != null) anim.setOnFinished(e -> fim.run());
        anim.play();
    }
}

package com.apptarefas.view;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Aviso flutuante no canto inferior direito da janela (some sozinho; pausa enquanto o mouse está em cima). */
public class Toast {

    private static final Duration FADE = Duration.millis(120);

    private final StackPane host;
    private final VBox caixa = new VBox(8);
    private final PauseTransition espera = new PauseTransition();
    private Runnable aoSumir;
    private Timeline saida;

    public Toast(StackPane host) {
        this.host = host;
        caixa.getStyleClass().add("toast");
        caixa.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE);
        StackPane.setAlignment(caixa, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(caixa, new Insets(0, 24, 24, 24));
        espera.setOnFinished(e -> esconder());
        caixa.hoverProperty().addListener((o, a, hover) -> {
            if (hover) espera.pause(); else if (caixa.getParent() != null) espera.playFrom(espera.getCurrentTime());
        });
    }

    /** @param aoSumir chamado quando o aviso some (por tempo ou por {@link #esconder()}) */
    public void mostrar(Duration duracao, Runnable aoSumir, Node... linhas) {
        if (this.aoSumir != null) this.aoSumir.run();
        this.aoSumir = aoSumir;
        if (saida != null) saida.stop(); // senão o aviso anterior, ao terminar de sumir, levaria este junto
        caixa.getChildren().setAll(linhas);
        if (caixa.getParent() == null) host.getChildren().add(caixa);
        caixa.setOpacity(0);
        new Timeline(new KeyFrame(FADE, new KeyValue(caixa.opacityProperty(), 1))).play();
        espera.stop();
        espera.setDuration(duracao);
        espera.playFromStart();
    }

    public boolean visivel() {
        return caixa.getParent() != null;
    }

    public void esconder() {
        espera.stop();
        Runnable fim = aoSumir;
        aoSumir = null;
        if (fim != null) fim.run();
        if (caixa.getParent() == null) return;
        saida = new Timeline(new KeyFrame(FADE, new KeyValue(caixa.opacityProperty(), 0)));
        saida.setOnFinished(e -> host.getChildren().remove(caixa));
        saida.play();
    }
}

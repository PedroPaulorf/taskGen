package com.apptarefas.view;

import javafx.animation.Interpolator;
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

/** Aviso flutuante no rodapé da janela (some sozinho; pausa enquanto o mouse está em cima). */
public class Toast {

    private static final Interpolator SUAVE = Interpolator.SPLINE(0.2, 0, 0, 1);

    private final StackPane host;
    private final VBox caixa = new VBox(10);
    private final PauseTransition espera = new PauseTransition();
    private Runnable aoSumir;

    public Toast(StackPane host) {
        this.host = host;
        caixa.getStyleClass().add("toast");
        caixa.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE);
        StackPane.setAlignment(caixa, Pos.BOTTOM_CENTER);
        StackPane.setMargin(caixa, new Insets(0, 0, 34, 0));
        espera.setOnFinished(e -> esconder());
        caixa.hoverProperty().addListener((o, a, hover) -> {
            if (hover) espera.pause(); else if (caixa.getParent() != null) espera.playFrom(espera.getCurrentTime());
        });
    }

    /** @param aoSumir chamado quando o aviso some (por tempo ou por {@link #esconder()}) */
    public void mostrar(Duration duracao, Runnable aoSumir, Node... linhas) {
        if (this.aoSumir != null) this.aoSumir.run();
        this.aoSumir = aoSumir;
        caixa.getChildren().setAll(linhas);
        if (caixa.getParent() == null) host.getChildren().add(caixa);
        caixa.setOpacity(0);
        caixa.setTranslateY(16);
        new Timeline(new KeyFrame(Duration.millis(220),
                new KeyValue(caixa.opacityProperty(), 1, SUAVE),
                new KeyValue(caixa.translateYProperty(), 0, SUAVE))).play();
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
        Timeline t = new Timeline(new KeyFrame(Duration.millis(160),
                new KeyValue(caixa.opacityProperty(), 0, SUAVE),
                new KeyValue(caixa.translateYProperty(), 12, SUAVE)));
        t.setOnFinished(e -> host.getChildren().remove(caixa));
        t.play();
    }
}

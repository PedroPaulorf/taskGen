package com.apptarefas.view;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

/** Janela modal sem moldura, no visual do app, que entra com fade + scale (igual ao Criador rápido). */
abstract class ModalBase {

    private static final Interpolator SUAVE = Interpolator.SPLINE(0.2, 0, 0, 1);

    protected final Stage stage = new Stage(StageStyle.TRANSPARENT);
    protected final VBox caixa = new VBox(14);
    private boolean fechando;

    protected ModalBase(Window dono, double largura) {
        caixa.getStyleClass().add("criador");
        caixa.setPrefWidth(largura);
        caixa.setMaxWidth(largura);

        StackPane raiz = new StackPane(caixa);
        raiz.setPadding(new Insets(28)); // espaço para a sombra
        raiz.setStyle("-fx-background-color: transparent;");
        Scene cena = new Scene(raiz);
        cena.setFill(Color.TRANSPARENT);
        cena.getStylesheets().add(ModalBase.class.getResource("/com/apptarefas/styles.css").toExternalForm());

        stage.setScene(cena);
        stage.initModality(Modality.WINDOW_MODAL);
        if (dono != null) stage.initOwner(dono);
        stage.setOnShown(e -> {
            centralizar(dono);
            animarEntrada();
            aoAbrir();
        });
    }

    /** Chamado quando a janela aparece (ex.: dar foco no primeiro item). */
    protected void aoAbrir() {
    }

    protected void centralizar(Window dono) {
        if (dono == null) return;
        stage.setX(dono.getX() + (dono.getWidth() - stage.getWidth()) / 2);
        stage.setY(dono.getY() + (dono.getHeight() - stage.getHeight()) / 2);
    }

    private void animarEntrada() {
        caixa.setOpacity(0);
        caixa.setScaleX(0.94);
        caixa.setScaleY(0.94);
        new Timeline(new KeyFrame(Duration.millis(200),
                new KeyValue(caixa.opacityProperty(), 1, SUAVE),
                new KeyValue(caixa.scaleXProperty(), 1, SUAVE),
                new KeyValue(caixa.scaleYProperty(), 1, SUAVE))).play();
    }

    protected void fechar() {
        if (fechando) return;
        fechando = true;
        Timeline t = new Timeline(new KeyFrame(Duration.millis(130),
                new KeyValue(caixa.opacityProperty(), 0, SUAVE),
                new KeyValue(caixa.scaleXProperty(), 0.96, SUAVE),
                new KeyValue(caixa.scaleYProperty(), 0.96, SUAVE)));
        t.setOnFinished(e -> stage.close());
        t.play();
    }
}

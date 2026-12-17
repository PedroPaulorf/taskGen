package com.apptarefas.view;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

/** Janela modal sem moldura, no visual do app, que entra com um fade rápido (igual ao Criador rápido). */
abstract class ModalBase {

    private static final Duration FADE = Duration.millis(120);

    protected final Stage stage = new Stage(StageStyle.TRANSPARENT);
    protected final VBox caixa = new VBox(16);
    private boolean fechando;

    protected ModalBase(Window dono, double largura) {
        caixa.getStyleClass().add("criador");
        caixa.setPrefWidth(largura);
        caixa.setMaxWidth(largura);

        StackPane raiz = new StackPane(caixa);
        raiz.setStyle("-fx-background-color: transparent;");
        Scene cena = new Scene(raiz);
        cena.setFill(Color.TRANSPARENT);
        Tema.vestir(cena);

        stage.setScene(cena);
        stage.initModality(Modality.WINDOW_MODAL);
        if (dono != null) stage.initOwner(dono);
        stage.setOnShown(e -> {
            centralizar(dono);
            aparecer(caixa);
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

    private static void aparecer(Node no) {
        no.setOpacity(0);
        new Timeline(new KeyFrame(FADE, new KeyValue(no.opacityProperty(), 1))).play();
    }

    protected void fechar() {
        if (fechando) return;
        fechando = true;
        Timeline t = new Timeline(new KeyFrame(FADE, new KeyValue(caixa.opacityProperty(), 0)));
        t.setOnFinished(e -> stage.close());
        t.play();
    }

    /** Deixa um diálogo do JavaFX (editar, confirmar) igual aos outros modais. Chamar antes de mostrar. */
    static void vestir(Dialog<?> dialogo) {
        dialogo.initStyle(StageStyle.TRANSPARENT);
        DialogPane painel = dialogo.getDialogPane();
        painel.getStyleClass().add("modal-dialogo");
        painel.getScene().setFill(Color.TRANSPARENT);
        Tema.vestir(painel);
        // mesma ordem dos outros modais: Cancelar antes, o principal por último (Excluir à esquerda)
        if (painel.lookup(".button-bar") instanceof ButtonBar barra) barra.setButtonOrder("L+CNYO");
        dialogo.showingProperty().addListener((o, a, mostrando) -> {
            if (mostrando) aparecer(painel);
        });
    }

    static Label titulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("criador-titulo");
        l.setWrapText(true);
        return l;
    }
}

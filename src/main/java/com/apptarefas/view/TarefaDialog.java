package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import com.apptarefas.service.Cores;
import javafx.util.StringConverter;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Janela para criar ou editar uma tarefa. */
public class TarefaDialog extends Dialog<TarefaDialog.Acao> {

    public enum Acao { SALVAR, EXCLUIR }

    private final TextField titulo = new TextField();
    private final ComboBox<Prioridade> prioridade = new ComboBox<>();
    private final CheckBox feito = new CheckBox("Concluída");
    private final ComboBox<Tecnica> tecnica = new ComboBox<>();
    private final SeletorCor cor;

    public TarefaDialog(Window dono, String cabecalho, Lembrete existente, String quando) {
        if (dono != null) initOwner(dono);
        setTitle(cabecalho);
        setHeaderText(null);

        titulo.setPromptText("Adicionar título");
        titulo.getStyleClass().add("dialog-titulo");
        prioridade.getItems().setAll(Prioridade.values());
        prioridade.setValue(existente != null ? existente.getPrioridade() : Prioridade.MEDIA);
        if (existente != null) {
            titulo.setText(existente.getTitulo());
            feito.setSelected(existente.isFeito());
        }

        Label lQuando = new Label("🕑  " + quando);
        lQuando.getStyleClass().add("dialog-quando");
        HBox linhaPrioridade = new HBox(10, new Label("Prioridade"), prioridade);
        linhaPrioridade.setAlignment(Pos.CENTER_LEFT);

        tecnica.getItems().add(null);
        tecnica.getItems().addAll(Tecnica.values());
        tecnica.setValue(existente != null ? existente.getTecnica() : null);
        tecnica.setConverter(new StringConverter<>() {
            @Override public String toString(Tecnica t) { return t == null ? "Nenhuma" : t.getEmoji() + " " + t.getNome(); }
            @Override public Tecnica fromString(String s) { return null; }
        });
        HBox linhaTecnica = new HBox(10, new Label("Técnica"), tecnica);
        linhaTecnica.setAlignment(Pos.CENTER_LEFT);

        TipoTarefa tipo = existente != null ? existente.getTipo() : TipoTarefa.OUTRO;
        cor = new SeletorCor(existente != null ? existente.getCor() : null, Cores.corPadrao(tipo));
        Label rotuloCor = new Label("Cor");
        rotuloCor.setMinWidth(Label.USE_PREF_SIZE);
        HBox linhaCor = new HBox(10, rotuloCor, cor);
        linhaCor.setAlignment(Pos.CENTER_LEFT);

        VBox conteudo = new VBox(14, titulo, lQuando, linhaPrioridade, linhaTecnica, linhaCor);
        if (existente != null) conteudo.getChildren().add(feito);
        conteudo.setPrefWidth(460);
        getDialogPane().setContent(conteudo);
        getDialogPane().getStylesheets().add(
                TarefaDialog.class.getResource("/com/apptarefas/styles.css").toExternalForm());

        ButtonType salvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType excluir = new ButtonType("Excluir", ButtonBar.ButtonData.LEFT);
        getDialogPane().getButtonTypes().addAll(salvar, cancelar);
        if (existente != null) {
            getDialogPane().getButtonTypes().add(excluir);
            getDialogPane().lookupButton(excluir).getStyleClass().add("danger");
        }
        getDialogPane().lookupButton(salvar).getStyleClass().add("accent");
        getDialogPane().lookupButton(salvar).disableProperty().bind(
                Bindings.createBooleanBinding(() -> titulo.getText().isBlank(), titulo.textProperty()));

        setResultConverter(bt -> bt == salvar ? Acao.SALVAR : bt == excluir ? Acao.EXCLUIR : null);
        setOnShown(e -> Platform.runLater(titulo::requestFocus));
    }

    public String getTitulo() { return titulo.getText().trim(); }
    public Prioridade getPrioridade() { return prioridade.getValue(); }
    public boolean isFeito() { return feito.isSelected(); }
    public Tecnica getTecnica() { return tecnica.getValue(); }
    /** Hex escolhido ou null (= padrão do tipo). */
    public String getCor() { return cor.getValor(); }
}

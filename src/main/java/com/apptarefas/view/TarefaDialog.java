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
import javafx.scene.control.Button;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** Janela para criar ou editar uma tarefa. */
public class TarefaDialog extends Dialog<TarefaDialog.Acao> {

    public enum Acao { SALVAR, EXCLUIR }

    private static final Locale PT = Locale.of("pt", "BR");
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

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
            titulo.setText(Textos.titulo(existente));
            feito.setSelected(existente.isFeito());
        }

        Label lQuando = new Label(quando, Icones.de(Feather.CLOCK));
        lQuando.getStyleClass().add("dialog-quando");
        HBox linhaPrioridade = new HBox(8, rotulo("Prioridade"), prioridade);
        linhaPrioridade.setAlignment(Pos.CENTER_LEFT);

        tecnica.getItems().add(null);
        tecnica.getItems().addAll(Tecnica.values());
        tecnica.setValue(existente != null ? existente.getTecnica() : null);
        tecnica.setConverter(new StringConverter<>() {
            @Override public String toString(Tecnica t) { return t == null ? "Nenhuma" : t.getNome(); }
            @Override public Tecnica fromString(String s) { return null; }
        });
        HBox linhaTecnica = new HBox(8, rotulo("Técnica"), tecnica);
        linhaTecnica.setAlignment(Pos.CENTER_LEFT);

        TipoTarefa tipo = existente != null ? existente.getTipo() : TipoTarefa.OUTRO;
        cor = new SeletorCor(existente != null ? existente.getCor() : null, Cores.corPadrao(tipo));
        HBox linhaCor = new HBox(8, rotulo("Cor"), cor);
        linhaCor.setAlignment(Pos.CENTER_LEFT);

        VBox conteudo = new VBox(16, ModalBase.titulo(cabecalho), titulo, lQuando, linhaPrioridade, linhaTecnica, linhaCor);
        if (existente != null) conteudo.getChildren().add(feito);
        conteudo.setPrefWidth(460);
        getDialogPane().setContent(conteudo);
        ModalBase.vestir(this);

        ButtonType salvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType excluir = new ButtonType("Excluir", ButtonBar.ButtonData.LEFT);
        getDialogPane().getButtonTypes().addAll(salvar, cancelar);
        if (existente != null) {
            getDialogPane().getButtonTypes().add(excluir);
            getDialogPane().lookupButton(excluir).getStyleClass().addAll("secundario", "botao-excluir");
        }
        getDialogPane().lookupButton(cancelar).getStyleClass().add("secundario");
        getDialogPane().lookupButton(salvar).getStyleClass().add("accent");
        getDialogPane().lookupButton(salvar).disableProperty().bind(
                Bindings.createBooleanBinding(() -> titulo.getText().isBlank(), titulo.textProperty()));

        setResultConverter(bt -> bt == salvar ? Acao.SALVAR : bt == excluir ? Acao.EXCLUIR : null);
        setOnShown(e -> Platform.runLater(titulo::requestFocus));
    }

    /** Nome do campo numa coluna de largura fixa: os campos ficam alinhados. */
    private static Label rotulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("dialog-rotulo");
        return l;
    }

    /**
     * Evento com preparação: mostra a lista das sessões vinculadas e o botão "+ Adicionar preparação".
     *
     * @param vinculadas sessões atuais (lidas de novo depois de adicionar)
     * @param adicionar  cria mais uma sessão; devolve uma mensagem de erro ou null se deu certo
     */
    public void mostrarPreparacoes(Supplier<List<Lembrete>> vinculadas, Supplier<String> adicionar) {
        Label rotulo = new Label("Preparação");
        rotulo.getStyleClass().add("pergunta-titulo");
        VBox lista = new VBox(4);
        Label aviso = new Label();
        aviso.getStyleClass().add("texto-alerta");
        aviso.setManaged(false);
        Runnable preencher = () -> {
            lista.getChildren().clear();
            List<Lembrete> preps = vinculadas.get();
            if (preps.isEmpty()) {
                Label vazio = new Label("Nenhuma sessão de preparação ainda");
                vazio.getStyleClass().add("prep-item");
                lista.getChildren().add(vazio);
            }
            for (Lembrete p : preps) {
                String quando = p.isAgendado()
                        ? p.getDia().getDayOfWeek().getDisplayName(TextStyle.SHORT, PT).replace(".", "") + " "
                          + p.getDia().getDayOfMonth() + " · " + p.getInicio().format(HH_MM)
                        : "sem horário";
                Label item = new Label(quando + " — " + p.getDuracao() + " min",
                        Icones.de(p.isFeito() ? Feather.CHECK_CIRCLE : Feather.CIRCLE));
                item.getStyleClass().add("prep-item");
                if (p.isFeito()) item.getStyleClass().add("feito");
                lista.getChildren().add(item);
            }
        };
        preencher.run();
        Button mais = new Button("+ Adicionar preparação");
        mais.getStyleClass().addAll("flat", "dialog-acao");
        mais.setOnAction(e -> {
            String erro = adicionar.get();
            aviso.setText(erro == null ? "" : erro);
            aviso.setManaged(erro != null);
            preencher.run();
            getDialogPane().getScene().getWindow().sizeToScene();
        });
        VBox secao = new VBox(8, rotulo, lista, mais, aviso);
        secao.getStyleClass().add("dialog-prep");
        ((VBox) getDialogPane().getContent()).getChildren().add(secao);
    }

    public String getTitulo() { return titulo.getText().trim(); }
    public Prioridade getPrioridade() { return prioridade.getValue(); }
    public boolean isFeito() { return feito.isSelected(); }
    public Tecnica getTecnica() { return tecnica.getValue(); }
    /** Hex escolhido ou null (= padrão do tipo). */
    public String getCor() { return cor.getValor(); }
}

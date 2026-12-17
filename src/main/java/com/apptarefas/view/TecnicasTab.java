package com.apptarefas.view;

import com.apptarefas.model.Tecnica;
import com.apptarefas.service.SessaoService;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.ObservableIntegerValue;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.time.LocalDate;
import java.util.function.Consumer;

/** As três técnicas em lista, à esquerda, e os detalhes da selecionada à direita. */
public class TecnicasTab extends Tab {

    private final SessaoService sessoes;
    private final ObservableIntegerValue streak;
    private final ToggleGroup grupo = new ToggleGroup();
    private final Label nome = new Label();
    private final Label descricao = new Label();
    private final Label ideal = new Label();
    private final Label ritmo = new Label();
    private final Label hoje = new Label();
    private final Label sequencia = new Label();
    private final HBox linhaSequencia = linha("Sequência", sequencia);
    private final Button usar = new Button();

    /** @param aoUsar chamado no botão "Usar" (abre o modal "Escolher tarefa") */
    public TecnicasTab(ObjectProperty<Tecnica> atual, ObservableIntegerValue streakKaizen, SessaoService sessoes,
                       Consumer<Tecnica> aoUsar) {
        super("Técnicas");
        this.sessoes = sessoes;
        this.streak = streakKaizen;
        setClosable(false);

        Label titulo = new Label("Técnicas de estudo");
        titulo.getStyleClass().add("titulo-pagina");
        Label subtitulo = new Label("Escolha como vai focar. Cada técnica muda o comportamento do timer.");
        subtitulo.getStyleClass().add("resumo-pagina");
        VBox topo = new VBox(4, titulo, subtitulo);
        topo.setMinHeight(Region.USE_PREF_SIZE);

        // ---- lista ----
        VBox lista = new VBox();
        for (Tecnica t : Tecnica.values()) lista.getChildren().add(criarLinha(t));
        lista.setMinWidth(290);
        lista.setPrefWidth(420);
        lista.setMaxWidth(420);

        // ---- detalhes ----
        Label rotulo = new Label("TÉCNICA");
        rotulo.getStyleClass().add("rotulo-secao");
        nome.getStyleClass().add("tecnica-nome");
        descricao.setWrapText(true);
        descricao.setMinHeight(Region.USE_PREF_SIZE);
        descricao.getStyleClass().add("tecnica-descricao");
        VBox linhas = new VBox(linha("Ideal para", ideal), linha("Ritmo", ritmo), linha("Hoje", hoje), linhaSequencia);
        linhas.getStyleClass().add("tecnica-linhas");
        usar.getStyleClass().addAll("accent", "botao-timer");
        usar.setMinWidth(Region.USE_PREF_SIZE);
        usar.setOnAction(e -> aoUsar.accept(selecionada()));
        VBox detalhes = new VBox(rotulo, nome, descricao, linhas, usar);
        detalhes.getStyleClass().add("tecnica-texto");
        VBox.setMargin(descricao, new Insets(16, 0, 32, 0));
        VBox.setMargin(usar, new Insets(32, 0, 8, 0));
        ScrollPane rolagem = new ScrollPane(detalhes);
        rolagem.setFitToWidth(true);
        rolagem.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rolagem.getStyleClass().add("lateral-scroll");
        VBox.setVgrow(rolagem, Priority.ALWAYS);
        VBox direita = new VBox(rolagem);
        direita.getStyleClass().add("tecnica-detalhes");
        direita.setMinWidth(320);
        direita.setPrefWidth(320);
        HBox.setHgrow(direita, Priority.ALWAYS);

        HBox corpo = new HBox(lista, direita);
        corpo.getStyleClass().add("tecnicas-corpo");
        VBox.setVgrow(corpo, Priority.ALWAYS);
        VBox root = new VBox(24, topo, corpo);
        root.getStyleClass().add("pagina");
        root.widthProperty().addListener((o, a, w) -> {
            root.getStyleClass().remove("estreita");
            if (w.doubleValue() < 880) root.getStyleClass().add("estreita");
        });
        setContent(root);

        grupo.selectedToggleProperty().addListener((o, antes, agora) -> {
            if (agora == null) antes.setSelected(true); // sempre uma selecionada
            else mostrarDetalhes();
        });
        // começa na técnica em uso no timer e acompanha quando ela muda
        Runnable acompanhar = () -> grupo.getToggles().stream()
                .filter(b -> b.getUserData() == atual.get()).forEach(b -> b.setSelected(true));
        atual.addListener(o -> acompanhar.run());
        acompanhar.run();
        sessoes.aoMudar(this::mostrarDetalhes);
        streak.addListener(o -> mostrarDetalhes());
        root.sceneProperty().addListener((o, a, cena) -> {
            if (cena != null) mostrarDetalhes(); // o dia pode ter virado
        });
    }

    private Tecnica selecionada() {
        return (Tecnica) grupo.getSelectedToggle().getUserData();
    }

    private ToggleButton criarLinha(Tecnica t) {
        Label titulo = new Label(t.getNome());
        titulo.getStyleClass().add("linha-titulo");
        Label resumo = new Label(t.getResumo());
        resumo.getStyleClass().add("linha-detalhe");
        VBox textos = new VBox(4, titulo, resumo);
        textos.setAlignment(Pos.CENTER_LEFT);
        textos.setMinWidth(0);
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label contagem = new Label();
        contagem.getStyleClass().add("linha-detalhe");
        contagem.setMinWidth(Region.USE_PREF_SIZE);
        HBox conteudo = new HBox(8, textos, espaco, contagem);
        conteudo.setAlignment(Pos.CENTER_LEFT);
        Runnable contar = () -> contagem.setText(sessoesHoje(t));
        sessoes.aoMudar(contar);
        conteudo.sceneProperty().addListener(o -> contar.run());
        contar.run();

        ToggleButton b = new ToggleButton(null, conteudo);
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.getStyleClass().add("tecnica-linha");
        b.setAccessibleText(t.getNome() + ", " + t.getResumo());
        b.setUserData(t);
        b.setToggleGroup(grupo);
        b.setMinWidth(0);
        b.setPrefWidth(420);
        b.setMaxWidth(Double.MAX_VALUE);
        conteudo.setMinWidth(0);
        conteudo.prefWidthProperty().bind(b.widthProperty().subtract(34)); // margens e borda da linha
        return b;
    }

    private void mostrarDetalhes() {
        Tecnica t = selecionada();
        nome.setText(t.getNome());
        descricao.setText(t.getDescricao());
        ideal.setText(t.getIdealPara());
        ritmo.setText(t.getRitmo());
        hoje.setText(sessoesHoje(t));
        sequencia.setText(streak.get() + (streak.get() == 1 ? " dia" : " dias"));
        linhaSequencia.setVisible(t == Tecnica.KAIZEN);
        linhaSequencia.setManaged(t == Tecnica.KAIZEN);
        usar.setText("Usar " + t.getNome());
    }

    private String sessoesHoje(Tecnica t) {
        int n = sessoes.sessoesDoDia(t, LocalDate.now());
        return n + (n == 1 ? " sessão" : " sessões");
    }

    private static HBox linha(String rotulo, Label valor) {
        Label r = new Label(rotulo);
        r.getStyleClass().add("coluna-rotulo");
        r.setMinWidth(Region.USE_PREF_SIZE);
        valor.getStyleClass().add("coluna-valor");
        valor.setWrapText(true);
        valor.setTextAlignment(TextAlignment.RIGHT);
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox linha = new HBox(16, r, espaco, valor);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().add("tecnica-dado");
        return linha;
    }
}

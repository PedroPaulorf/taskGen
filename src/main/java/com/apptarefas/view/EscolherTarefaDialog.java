package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Sugestao;
import com.apptarefas.model.Tecnica;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.MateriaService;
import com.apptarefas.service.SugestaoService;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Modal "no que você vai focar?": mostra as 3 tarefas mais indicadas para a técnica
 * (com o motivo), as demais com busca, e a opção de foco livre.
 */
public class EscolherTarefaDialog extends ModalBase {

    /** O que o usuário escolheu. {@code tarefa == null} = "Sem tarefa, só focar". */
    public record Escolha(Lembrete tarefa) {
    }

    private static final Object SEM_TAREFA = new Object();
    private static final int QTD_SUGERIDAS = 3;

    private final Tecnica tecnica;
    private final LembreteService lembretes;
    private final MateriaService materias;
    private final SugestaoService sugestoes = new SugestaoService();

    private final VBox corpo = new VBox(12);
    private final ToggleGroup grupo = new ToggleGroup();
    private final List<ToggleButton> linhasVisiveis = new ArrayList<>();
    private final Button comecar = new Button("Começar", new FontIcon(Feather.PLAY));
    private boolean outrasAbertas;
    private String busca = "";
    private Escolha resultado;

    public EscolherTarefaDialog(Window dono, Tecnica tecnica, LembreteService lembretes, MateriaService materias) {
        super(dono, 480);
        this.tecnica = tecnica;
        this.lembretes = lembretes;
        this.materias = materias;

        Label titulo = new Label(tecnica.getEmoji() + " " + tecnica.getNome() + " — no que você vai focar?");
        titulo.getStyleClass().add("criador-titulo");
        titulo.setWrapText(true);
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label atalho = new Label("Esc para cancelar");
        atalho.getStyleClass().add("criador-atalho");
        atalho.setMinWidth(Region.USE_PREF_SIZE);
        HBox cabecalho = new HBox(10, titulo, espaco, atalho);
        cabecalho.setAlignment(Pos.TOP_LEFT);

        Button cancelar = new Button("Cancelar");
        cancelar.getStyleClass().add("secundario");
        cancelar.setCancelButton(true);
        cancelar.setOnAction(e -> fechar());
        comecar.getStyleClass().add("accent");
        comecar.setDefaultButton(true);
        comecar.setOnAction(e -> confirmar());
        Region espaco2 = new Region();
        HBox.setHgrow(espaco2, Priority.ALWAYS);
        HBox botoes = new HBox(10, espaco2, cancelar, comecar);
        botoes.setAlignment(Pos.CENTER_RIGHT);

        caixa.getChildren().addAll(cabecalho, corpo, botoes);

        // sempre há uma opção marcada
        grupo.selectedToggleProperty().addListener((o, antiga, nova) -> {
            if (nova == null && antiga != null) antiga.setSelected(true);
        });
        // ↑/↓ navegam entre as opções visíveis
        stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.DOWN || e.getCode() == KeyCode.UP) {
                mover(e.getCode() == KeyCode.DOWN ? 1 : -1);
                e.consume();
            }
        });

        construir(null);
    }

    /** Abre e espera. Vazio = cancelou. */
    public Optional<Escolha> mostrar() {
        stage.showAndWait();
        return Optional.ofNullable(resultado);
    }

    @Override
    protected void aoAbrir() {
        comecar.requestFocus();
    }

    // =====================================================================

    private void construir(Lembrete selecionar) {
        corpo.getChildren().clear();
        grupo.getToggles().clear();
        linhasVisiveis.clear();

        List<Sugestao> todas = sugestoes.sugerir(tecnica, lembretes.todas(), LocalDateTime.now());
        if (todas.isEmpty()) {
            Label vazio = new Label("Nenhuma tarefa pendente 🎉 — que tal criar uma?");
            vazio.getStyleClass().add("escolha-vazio");
            vazio.setWrapText(true);
            Button nova = new Button("Nova tarefa", new FontIcon(Feather.PLUS));
            nova.getStyleClass().addAll("accent", "botao-pequeno");
            nova.setOnAction(e -> criarTarefa());
            VBox estado = new VBox(12, vazio, nova);
            estado.setAlignment(Pos.CENTER);
            estado.getStyleClass().add("escolha-estado-vazio");
            corpo.getChildren().add(estado);
        } else {
            corpo.getChildren().add(secao("✨ Sugeridas"));
            VBox sugeridas = new VBox(6);
            for (Sugestao s : todas.subList(0, Math.min(QTD_SUGERIDAS, todas.size()))) {
                sugeridas.getChildren().add(linha(s.tarefa(), s.motivo()));
            }
            corpo.getChildren().add(sugeridas);

            List<Sugestao> outras = todas.subList(Math.min(QTD_SUGERIDAS, todas.size()), todas.size());
            if (outras.stream().anyMatch(s -> s.tarefa() == selecionar)) outrasAbertas = true;
            if (!outras.isEmpty()) corpo.getChildren().add(secaoOutras(outras));
        }

        ToggleButton livre = linha(null, null);
        corpo.getChildren().add(livre);

        Toggle alvo = grupo.getToggles().stream()
                .filter(t -> selecionar != null && t.getUserData() == selecionar)
                .findFirst()
                .orElse(linhasVisiveis.isEmpty() ? null : linhasVisiveis.get(0));
        if (alvo != null) alvo.setSelected(true);
        if (stage.isShowing()) Platform.runLater(stage::sizeToScene);
    }

    private VBox secaoOutras(List<Sugestao> outras) {
        Button alternar = new Button("Outras tarefas (" + outras.size() + ")",
                new FontIcon(outrasAbertas ? Feather.CHEVRON_DOWN : Feather.CHEVRON_RIGHT));
        alternar.getStyleClass().addAll("flat", "escolha-outras");
        alternar.setFocusTraversable(false);
        VBox caixaOutras = new VBox(8);
        caixaOutras.getChildren().add(alternar);
        if (!outrasAbertas) {
            alternar.setOnAction(e -> {
                outrasAbertas = true;
                construir(selecionada());
            });
            return caixaOutras;
        }
        alternar.setOnAction(e -> {
            outrasAbertas = false;
            construir(selecionada());
        });

        TextField campoBusca = new TextField(busca);
        campoBusca.setPromptText("Buscar tarefa…");
        campoBusca.getStyleClass().add("campo-titulo");
        VBox lista = new VBox(6);
        Runnable filtrar = () -> {
            String q = campoBusca.getText().trim().toLowerCase(Locale.ROOT);
            busca = campoBusca.getText();
            for (javafx.scene.Node n : lista.getChildren()) {
                Lembrete t = (Lembrete) n.getUserData();
                boolean mostra = q.isEmpty() || t.getTitulo().toLowerCase(Locale.ROOT).contains(q)
                        || (t.getMateria() != null && t.getMateria().toLowerCase(Locale.ROOT).contains(q));
                n.setVisible(mostra);
                n.setManaged(mostra);
            }
            reordenarVisiveis();
        };
        for (Sugestao s : outras) lista.getChildren().add(linha(s.tarefa(), null));
        campoBusca.textProperty().addListener(o -> filtrar.run());
        filtrar.run();

        ScrollPane rolagem = new ScrollPane(lista);
        rolagem.setFitToWidth(true);
        rolagem.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rolagem.setPrefViewportHeight(Math.min(200, outras.size() * 52));
        rolagem.getStyleClass().add("lateral-scroll");
        caixaOutras.getChildren().addAll(campoBusca, rolagem);
        Platform.runLater(campoBusca::requestFocus);
        return caixaOutras;
    }

    /** Uma opção selecionável. {@code tarefa == null} = foco livre. */
    private ToggleButton linha(Lembrete tarefa, String motivo) {
        HBox conteudo = new HBox(10);
        conteudo.setAlignment(Pos.CENTER_LEFT);
        if (tarefa == null) {
            Label icone = new Label("⚡");
            Label texto = new Label("Sem tarefa, só focar");
            texto.getStyleClass().add("escolha-titulo");
            conteudo.getChildren().addAll(icone, texto);
        } else {
            Label emoji = new Label(tarefa.getTipo().getEmoji());
            emoji.setMinWidth(Region.USE_PREF_SIZE);
            Label titulo = new Label(semEmojiInicial(tarefa.getTitulo()));
            titulo.getStyleClass().add("escolha-titulo");
            titulo.setTextOverrun(OverrunStyle.ELLIPSIS);
            titulo.setMinWidth(0);
            VBox textos = new VBox(2, titulo);
            if (motivo != null) {
                Label m = new Label(motivo);
                m.getStyleClass().add("escolha-motivo");
                textos.getChildren().add(m);
            }
            textos.setMinWidth(0);
            HBox.setHgrow(textos, Priority.ALWAYS);
            Label duracao = new Label(formatarDuracao(tarefa.getDuracao()));
            duracao.getStyleClass().add("escolha-duracao");
            duracao.setMinWidth(Region.USE_PREF_SIZE);
            Region ponto = new Region();
            ponto.getStyleClass().addAll("ponto", "prio-" + tarefa.getPrioridade().name().toLowerCase(Locale.ROOT));
            conteudo.getChildren().addAll(emoji, textos, duracao, ponto);
        }
        ToggleButton b = new ToggleButton();
        b.setGraphic(conteudo);
        b.setMaxWidth(Double.MAX_VALUE);
        b.getStyleClass().add("escolha-linha");
        b.setUserData(tarefa != null ? tarefa : SEM_TAREFA);
        b.setToggleGroup(grupo);
        b.setFocusTraversable(false);
        b.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) confirmar();
        });
        linhasVisiveis.add(b);
        return b;
    }

    private static javafx.scene.control.Label secao(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("pergunta-titulo");
        return l;
    }

    /** Mantém a ordem da navegação por setas igual à ordem na tela (sugeridas, outras visíveis, livre). */
    private void reordenarVisiveis() {
        linhasVisiveis.clear();
        for (Toggle t : grupo.getToggles()) {
            ToggleButton b = (ToggleButton) t;
            if (b.isVisible() && b.getParent() != null) linhasVisiveis.add(b);
        }
        // a opção "foco livre" é sempre a última
        linhasVisiveis.sort((a, b2) -> Boolean.compare(a.getUserData() == SEM_TAREFA, b2.getUserData() == SEM_TAREFA));
    }

    private void mover(int passo) {
        reordenarVisiveis();
        if (linhasVisiveis.isEmpty()) return;
        int i = linhasVisiveis.indexOf((ToggleButton) grupo.getSelectedToggle());
        int novo = Math.max(0, Math.min(linhasVisiveis.size() - 1, i + passo));
        linhasVisiveis.get(novo).setSelected(true);
    }

    private Lembrete selecionada() {
        Toggle t = grupo.getSelectedToggle();
        return t != null && t.getUserData() instanceof Lembrete l ? l : null;
    }

    private void criarTarefa() {
        Optional<CriadorRapido.Criacao> nova = new CriadorRapido(stage, lembretes, materias, null).mostrar();
        nova.ifPresent(c -> {
            lembretes.adicionarComPreparacoes(c.tarefa(), c.preparacoes());
            construir(c.tarefa());
        });
    }

    private void confirmar() {
        Toggle t = grupo.getSelectedToggle();
        if (t == null) return;
        resultado = new Escolha(t.getUserData() instanceof Lembrete l ? l : null);
        fechar();
    }

    static String formatarDuracao(int min) {
        if (min < 60) return min + " min";
        return (min / 60) + "h" + (min % 60 == 0 ? "" : String.format("%02d", min % 60));
    }

    static String semEmojiInicial(String t) {
        int i = 0;
        while (i < t.length() && !Character.isLetterOrDigit(t.codePointAt(i))) i += Character.charCount(t.codePointAt(i));
        return i < t.length() ? t.substring(i) : t;
    }
}

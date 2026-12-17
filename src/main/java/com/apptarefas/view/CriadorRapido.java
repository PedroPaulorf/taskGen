package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.MateriaService;
import com.apptarefas.service.PreparacaoService;
import com.apptarefas.service.SchedulerService;
import com.apptarefas.service.SchedulerService.Pedido;
import com.apptarefas.service.SchedulerService.Sugestao;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ScrollPane;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Janela modal pequena para criar uma tarefa só com cliques (chips).
 * Sugere automaticamente um horário livre usando o {@link SchedulerService}.
 */
public class CriadorRapido {

    private static final Locale PT = Locale.of("pt", "BR");
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final Interpolator SUAVE = Interpolator.SPLINE(0.2, 0, 0, 1);
    private static final int[] DURACOES = {25, 50, 90, 120};
    private static final String[] ROTULOS_DURACAO = {"25 min", "50 min", "1h30", "2h"};

    private final LembreteService lembretes;
    private final MateriaService materias;
    private final SchedulerService scheduler = new SchedulerService();
    private final LocalDateTime horarioFixo;

    private final Stage stage = new Stage(StageStyle.TRANSPARENT);
    private final VBox caixa = new VBox(16);
    private final ToggleGroup gTipo = new ToggleGroup();
    private final ToggleGroup gMateria = new ToggleGroup();
    private final ToggleGroup gPrioridade = new ToggleGroup();
    private final ToggleGroup gDuracao = new ToggleGroup();
    private final FlowPane chipsMateria = new FlowPane(8, 8);
    private final Button botaoNovaMateria = new Button("+ nova");
    private final TextField campoNovaMateria = new TextField();
    private final TextField campoTitulo = new TextField();
    private final Label tecnicaLabel = new Label();
    private final Label sugestaoLabel = new Label();
    private final Button agendar = new Button("✨ Agendar");
    private final ToggleGroup gSessoes = new ToggleGroup();
    private final ToggleGroup gDurPrep = new ToggleGroup();
    private final ToggleGroup gDiasAntes = new ToggleGroup();
    private final CheckBox prepLigada = new CheckBox("criar sessões de estudo antes");
    private final Label previaPrep = new Label();
    private final VBox secaoPrep = new VBox(8);
    private final PreparacaoService preparacao = new PreparacaoService();
    private List<Lembrete> previa = List.of();
    private final SeletorCor seletorCor = new SeletorCor(null, TipoTarefa.ESTUDO.getCor());

    private final VBox pMateria;
    private Sugestao sugestao;
    private Criacao resultado;

    /**
     * O que o Criador devolve: a tarefa e, se for prova/apresentação/trabalho com preparação ligada,
     * as sessões de estudo planejadas.
     *
     * @param pedidas quantas sessões a pessoa pediu (a diferença para o tamanho da lista não coube)
     */
    public record Criacao(Lembrete tarefa, List<Lembrete> preparacoes, int pedidas) {
        public int naoCouberam() { return Math.max(0, pedidas - preparacoes.size()); }
    }
    private boolean fechando;

    /**
     * @param horarioFixo se não for null, usa esse horário em vez de procurar um livre
     *                    (ex.: quando o usuário clica num espaço vazio do calendário).
     */
    public CriadorRapido(Window dono, LembreteService lembretes, MateriaService materias, LocalDateTime horarioFixo) {
        this.lembretes = lembretes;
        this.materias = materias;
        this.horarioFixo = horarioFixo;

        // ---- cabeçalho ----
        Label titulo = new Label("Nova tarefa rápida");
        titulo.getStyleClass().add("criador-titulo");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label atalho = new Label("Esc para cancelar");
        atalho.getStyleClass().add("criador-atalho");
        HBox cabecalho = new HBox(titulo, espaco, atalho);
        cabecalho.setAlignment(Pos.CENTER_LEFT);

        // ---- perguntas ----
        FlowPane chipsTipo = new FlowPane(8, 8);
        for (TipoTarefa t : TipoTarefa.values()) {
            chipsTipo.getChildren().add(chip(t.getEmoji() + " " + t.getNome(), t, gTipo));
        }
        FlowPane chipsPrioridade = new FlowPane(8, 8);
        for (Prioridade p : Prioridade.values()) {
            ToggleButton c = chip(p.getNome(), p, gPrioridade);
            c.getStyleClass().add("prio-" + p.name().toLowerCase());
            chipsPrioridade.getChildren().add(c);
        }
        FlowPane chipsDuracao = new FlowPane(8, 8);
        for (int i = 0; i < DURACOES.length; i++) {
            chipsDuracao.getChildren().add(chip(ROTULOS_DURACAO[i], DURACOES[i], gDuracao));
        }

        botaoNovaMateria.getStyleClass().addAll("chip-opcao", "chip-novo");
        botaoNovaMateria.setFocusTraversable(false);
        botaoNovaMateria.setOnAction(e -> abrirNovaMateria());
        campoNovaMateria.setPromptText("Nome da matéria");
        campoNovaMateria.setPrefColumnCount(10);
        campoNovaMateria.getStyleClass().add("campo-materia");
        campoNovaMateria.setOnAction(e -> {
            confirmarNovaMateria();
            e.consume();
        });
        campoNovaMateria.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                fecharNovaMateria();
                e.consume();
            }
        });
        campoNovaMateria.focusedProperty().addListener((o, a, focado) -> {
            if (!focado && campoNovaMateria.getText().isBlank()) fecharNovaMateria();
        });
        reconstruirMaterias(null);

        VBox pTipo = pergunta("1. Tipo", chipsTipo, gTipo, true);
        pMateria = pergunta("2. Matéria", chipsMateria, gMateria, false);
        VBox pPrioridade = pergunta("3. Prioridade", chipsPrioridade, gPrioridade, true);
        VBox pDuracao = pergunta("4. Duração", chipsDuracao, gDuracao, true);

        Label lTitulo = new Label("5. Título (opcional)");
        lTitulo.getStyleClass().add("pergunta-titulo");
        campoTitulo.getStyleClass().add("campo-titulo");
        VBox pTitulo = new VBox(8, lTitulo, campoTitulo);

        Label lCor = new Label("6. Cor");
        lCor.getStyleClass().add("pergunta-titulo");
        VBox pCor = new VBox(8, lCor, seletorCor);

        // ---- preparação (prova, apresentação, trabalho) ----
        Label tituloPrep = new Label("📚 Preparação");
        tituloPrep.getStyleClass().add("pergunta-titulo");
        prepLigada.setSelected(true);
        prepLigada.setFocusTraversable(false);
        HBox cabPrep = new HBox(8, tituloPrep, prepLigada);
        cabPrep.setAlignment(Pos.CENTER_LEFT);
        FlowPane chipsSessoes = new FlowPane(8, 8);
        for (int n = 1; n <= 3; n++) chipsSessoes.getChildren().add(chip(n + (n == 1 ? " sessão" : " sessões"), n, gSessoes));
        FlowPane chipsDurPrep = new FlowPane(8, 8);
        int[] dursPrep = {25, 50, 90};
        String[] rotPrep = {"25 min", "50 min", "1h30"};
        for (int i = 0; i < dursPrep.length; i++) chipsDurPrep.getChildren().add(chip(rotPrep[i], dursPrep[i], gDurPrep));
        FlowPane chipsDias = new FlowPane(8, 8);
        for (int d = 1; d <= 3; d++) chipsDias.getChildren().add(chip(d + (d == 1 ? " dia antes" : " dias antes"), d, gDiasAntes));
        VBox opcoesPrep = new VBox(8,
                pergunta("Quantas sessões", chipsSessoes, gSessoes, true),
                pergunta("Duração de cada", chipsDurPrep, gDurPrep, true),
                pergunta("Começar", chipsDias, gDiasAntes, true));
        opcoesPrep.getChildren().forEach(n -> n.getStyleClass().add("pergunta-prep"));
        previaPrep.getStyleClass().add("criador-previa");
        previaPrep.setWrapText(true);
        previaPrep.setMaxWidth(Double.MAX_VALUE);
        opcoesPrep.getChildren().add(previaPrep);
        opcoesPrep.visibleProperty().bind(prepLigada.selectedProperty());
        opcoesPrep.managedProperty().bind(prepLigada.selectedProperty());
        secaoPrep.getChildren().addAll(cabPrep, opcoesPrep);
        secaoPrep.getStyleClass().add("criador-prep");
        prepLigada.selectedProperty().addListener(o -> atualizar());

        // ---- resumo ----
        tecnicaLabel.getStyleClass().add("criador-tecnica");
        sugestaoLabel.getStyleClass().add("criador-sugestao");
        sugestaoLabel.setMaxWidth(Double.MAX_VALUE);
        sugestaoLabel.setWrapText(true);
        VBox resumo = new VBox(8, sugestaoLabel, tecnicaLabel);
        resumo.getStyleClass().add("criador-resumo");

        // ---- botões ----
        Button cancelar = new Button("Cancelar");
        cancelar.getStyleClass().add("secundario");
        cancelar.setCancelButton(true);
        cancelar.setOnAction(e -> fechar());
        agendar.getStyleClass().add("accent");
        agendar.setDefaultButton(true);
        agendar.setOnAction(e -> confirmar());
        Region espaco2 = new Region();
        HBox.setHgrow(espaco2, Priority.ALWAYS);
        HBox botoes = new HBox(8, espaco2, cancelar, agendar);
        botoes.setAlignment(Pos.CENTER_RIGHT);

        // o meio rola quando não cabe na tela (ex.: com a seção de Preparação aberta);
        // cabeçalho e botões ficam sempre visíveis
        VBox perguntas = new VBox(16, pTipo, pMateria, pPrioridade, pDuracao, pTitulo, pCor, secaoPrep, resumo);
        perguntas.setPadding(new Insets(2)); // o contorno de foco não é cortado pela rolagem
        ScrollPane rolagem = new ScrollPane(perguntas);
        rolagem.setFitToWidth(true);
        rolagem.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rolagem.getStyleClass().add("criador-rolagem");
        rolagem.setMaxHeight(alturaMaximaDoMeio(dono));
        VBox.setVgrow(rolagem, Priority.ALWAYS);
        caixa.getChildren().addAll(cabecalho, rolagem, botoes);
        caixa.getStyleClass().add("criador");
        caixa.setPrefWidth(440);
        caixa.setMaxWidth(440);

        // valores iniciais
        selecionar(gTipo, TipoTarefa.ESTUDO);
        selecionar(gPrioridade, Prioridade.MEDIA);
        selecionar(gDuracao, 50);
        selecionar(gSessoes, 2);
        selecionar(gDurPrep, 50);
        selecionar(gDiasAntes, 2);
        for (ToggleGroup g : List.of(gTipo, gMateria, gPrioridade, gDuracao, gSessoes, gDurPrep, gDiasAntes)) {
            g.selectedToggleProperty().addListener(o -> atualizar());
        }
        atualizar();

        // ---- janela ----
        StackPane raiz = new StackPane(caixa);
        raiz.setPadding(new Insets(32)); // espaço para a sombra
        raiz.setStyle("-fx-background-color: transparent;");
        Scene cena = new Scene(raiz);
        cena.setFill(Color.TRANSPARENT);
        Tema.vestir(cena);

        stage.setScene(cena);
        stage.initModality(Modality.WINDOW_MODAL);
        if (dono != null) stage.initOwner(dono);
        stage.setOnShown(e -> {
            if (dono != null) {
                stage.setX(dono.getX() + (dono.getWidth() - stage.getWidth()) / 2);
                stage.setY(dono.getY() + (dono.getHeight() - stage.getHeight()) / 2);
                manterNaTela();
            }
            animarEntrada();
            pTipo.requestFocus();
        });
    }

    /** Abre a janela e espera. Devolve a tarefa criada (ainda não salva) ou vazio se cancelou. */
    public Optional<Criacao> mostrar() {
        stage.showAndWait();
        return Optional.ofNullable(resultado);
    }

    // =====================================================================

    private ToggleButton chip(String texto, Object valor, ToggleGroup grupo) {
        ToggleButton c = new ToggleButton(texto);
        c.setUserData(valor);
        c.setToggleGroup(grupo);
        c.setFocusTraversable(false); // Tab anda entre perguntas, não entre chips
        c.getStyleClass().add("chip-opcao");
        return c;
    }

    /** Uma pergunta é um bloco focável: Tab entra nele, setas e 1–4 escolhem o chip. */
    private VBox pergunta(String titulo, FlowPane chips, ToggleGroup grupo, boolean obrigatoria) {
        Label t = new Label(titulo);
        t.getStyleClass().add("pergunta-titulo");
        VBox box = new VBox(8, t, chips);
        box.getStyleClass().add("pergunta");
        box.setFocusTraversable(true);
        box.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (!campoNovaMateria.isFocused()) box.requestFocus();
        });
        box.setOnKeyPressed(e -> navegar(e, grupo, obrigatoria));

        if (obrigatoria) { // não deixa ficar sem nada marcado
            grupo.selectedToggleProperty().addListener((o, antigo, novo) -> {
                if (novo == null && antigo != null) antigo.setSelected(true);
            });
        }
        return box;
    }

    private void navegar(KeyEvent e, ToggleGroup grupo, boolean obrigatoria) {
        List<Toggle> opcoes = grupo.getToggles();
        if (grupo == gMateria && (e.getCode() == KeyCode.PLUS || e.getCode() == KeyCode.ADD
                || e.getCode() == KeyCode.N)) {
            abrirNovaMateria();
            e.consume();
            return;
        }
        if (opcoes.isEmpty()) return;
        int atual = opcoes.indexOf(grupo.getSelectedToggle());
        int novo = -1;
        switch (e.getCode()) {
            case LEFT, UP -> novo = atual <= 0 ? opcoes.size() - 1 : atual - 1;
            case RIGHT, DOWN -> novo = atual < 0 || atual >= opcoes.size() - 1 ? 0 : atual + 1;
            case DIGIT1, NUMPAD1 -> novo = 0;
            case DIGIT2, NUMPAD2 -> novo = 1;
            case DIGIT3, NUMPAD3 -> novo = 2;
            case DIGIT4, NUMPAD4 -> novo = 3;
            case DIGIT5, NUMPAD5 -> novo = 4;
            default -> { return; }
        }
        if (novo >= 0 && novo < opcoes.size()) {
            Toggle escolhido = opcoes.get(novo);
            // na matéria (opcional), apertar o número do chip já marcado desmarca
            if (!obrigatoria && escolhido.isSelected() && e.getCode().isDigitKey()) {
                escolhido.setSelected(false);
            } else {
                escolhido.setSelected(true);
            }
        }
        e.consume();
    }

    // ---- matérias ----

    private void reconstruirMaterias(String selecionar) {
        String atual = selecionar != null ? selecionar : (String) valor(gMateria);
        gMateria.getToggles().clear();
        chipsMateria.getChildren().clear();
        for (String m : materias.listar()) {
            ToggleButton c = chip(m, m, gMateria);
            if (m.equals(atual)) c.setSelected(true);
            chipsMateria.getChildren().add(c);
        }
        chipsMateria.getChildren().addAll(botaoNovaMateria, campoNovaMateria);
        fecharNovaMateria();
    }

    private void abrirNovaMateria() {
        botaoNovaMateria.setVisible(false);
        botaoNovaMateria.setManaged(false);
        campoNovaMateria.setVisible(true);
        campoNovaMateria.setManaged(true);
        campoNovaMateria.clear();
        Platform.runLater(campoNovaMateria::requestFocus);
    }

    private void fecharNovaMateria() {
        campoNovaMateria.setVisible(false);
        campoNovaMateria.setManaged(false);
        botaoNovaMateria.setVisible(true);
        botaoNovaMateria.setManaged(true);
    }

    private void confirmarNovaMateria() {
        String nome = campoNovaMateria.getText().trim();
        if (nome.isEmpty()) {
            fecharNovaMateria();
            return;
        }
        String salvo = materias.adicionar(nome);
        reconstruirMaterias(salvo);
        atualizar();
        pMateria.requestFocus();
    }

    // ---- resumo / sugestão ----

    private void atualizar() {
        TipoTarefa tipo = (TipoTarefa) valor(gTipo);
        String materia = (String) valor(gMateria);
        Prioridade prioridade = (Prioridade) valor(gPrioridade);
        Integer dur = (Integer) valor(gDuracao);
        if (tipo == null || prioridade == null || dur == null) return;

        campoTitulo.setPromptText(gerarTitulo(tipo, materia));
        seletorCor.definirCorPadrao(tipo.getCor());

        Tecnica tecnica = SchedulerService.tecnicaPara(tipo, dur);
        tecnicaLabel.setText("⏱ Técnica: " + SchedulerService.descreverTecnica(tecnica, dur));
        tecnicaLabel.setVisible(tecnica != null);
        tecnicaLabel.setManaged(tecnica != null);

        if (horarioFixo != null) {
            sugestao = new Sugestao(horarioFixo, horarioFixo.plusMinutes(dur), null);
        } else {
            sugestao = scheduler.sugerir(new Pedido(tipo, materia, prioridade, dur),
                    lembretes.agendados(), LocalDateTime.now()).orElse(null);
        }

        String texto;
        if (sugestao == null) {
            texto = "Sem horário livre nos próximos dias";
        } else {
            texto = "📅 " + (horarioFixo != null ? "Horário: " : "Sugestão: ") + formatar(sugestao);
            if (sugestao.prova() != null) texto += "\n   antes da prova de " + sugestao.prova().getMateria();
        }
        if (!texto.equals(sugestaoLabel.getText())) {
            sugestaoLabel.setText(texto);
            FadeTransition f = new FadeTransition(Duration.millis(180), sugestaoLabel);
            f.setFromValue(0.3);
            f.setToValue(1);
            f.play();
        }
        agendar.setDisable(sugestao == null);
        atualizarPreparacao(tipo, materia, prioridade, dur);
    }

    private boolean prepAtiva(TipoTarefa tipo) {
        return tipo.geraPreparacao() && prepLigada.isSelected();
    }

    /** Mostra a seção só para prova/apresentação/trabalho e calcula a prévia das sessões. */
    private void atualizarPreparacao(TipoTarefa tipo, String materia, Prioridade prioridade, int dur) {
        boolean mostrar = tipo.geraPreparacao();
        if (secaoPrep.isVisible() != mostrar) {
            secaoPrep.setVisible(mostrar);
            secaoPrep.setManaged(mostrar);
            Platform.runLater(() -> {
                stage.sizeToScene();
                manterNaTela();
            });
        }
        previa = List.of();
        if (!prepAtiva(tipo) || sugestao == null) {
            previaPrep.setText("");
            return;
        }
        int n = (Integer) valor(gSessoes);
        Lembrete evento = montarEvento(tipo, materia, prioridade, dur);
        previa = preparacao.planejar(evento, n, (Integer) valor(gDurPrep), (Integer) valor(gDiasAntes),
                lembretes.todas(), LocalDateTime.now());
        previaPrep.setText(textoPrevia(previa, n));
    }

    static String textoPrevia(List<Lembrete> sessoes, int pedidas) {
        if (sessoes.isEmpty()) return "⚠ Nenhum horário livre antes do evento para estudar.";
        String horarios = sessoes.stream().map(CriadorRapido::diaEHora).collect(Collectors.joining(", "));
        int ultima = horarios.lastIndexOf(", ");
        if (ultima >= 0) horarios = horarios.substring(0, ultima) + " e " + horarios.substring(ultima + 2);
        String texto = "Vou criar " + sessoes.size() + (sessoes.size() == 1 ? " sessão" : " sessões")
                + " de estudo: " + horarios;
        int fora = pedidas - sessoes.size();
        if (fora > 0) texto += "\n⚠ " + fora + (fora == 1 ? " não coube" : " não couberam") + " antes do evento.";
        return texto;
    }

    private static String diaEHora(Lembrete l) {
        String dia = l.getDia().getDayOfWeek().getDisplayName(TextStyle.SHORT, PT).replace(".", "");
        return Character.toUpperCase(dia.charAt(0)) + dia.substring(1) + " " + l.getInicio().format(HH_MM);
    }

    private Lembrete montarEvento(TipoTarefa tipo, String materia, Prioridade prioridade, int dur) {
        String titulo = campoTitulo.getText().isBlank() ? gerarTitulo(tipo, materia) : campoTitulo.getText().trim();
        Lembrete l = new Lembrete(titulo, prioridade);
        l.setTipo(tipo);
        l.setMateria(materia);
        l.setDuracao(dur);
        l.setTecnica(SchedulerService.tecnicaPara(tipo, dur));
        l.setCor(seletorCor.getValor());
        l.agendar(sugestao.inicio().toLocalDate(), sugestao.inicio().toLocalTime());
        return l;
    }

    private static String gerarTitulo(TipoTarefa tipo, String materia) {
        String base = tipo.getEmoji() + " " + tipo.getNome();
        return materia == null ? base : base + " · " + materia;
    }

    static String formatar(Sugestao s) {
        String dia = s.inicio().getDayOfWeek().getDisplayName(TextStyle.SHORT, PT).replace(".", "");
        dia = Character.toUpperCase(dia.charAt(0)) + dia.substring(1);
        return dia + " " + s.inicio().getDayOfMonth() + " · "
                + s.inicio().format(HH_MM) + "–" + s.fim().format(HH_MM);
    }

    private void confirmar() {
        if (sugestao == null) return;
        TipoTarefa tipo = (TipoTarefa) valor(gTipo);
        String materia = (String) valor(gMateria);
        int dur = (Integer) valor(gDuracao);
        Lembrete l = montarEvento(tipo, materia, (Prioridade) valor(gPrioridade), dur);
        List<Lembrete> preps = List.of();
        int pedidas = 0;
        if (prepAtiva(tipo)) { // replaneja com o título final (a prévia pode ter outro)
            pedidas = (Integer) valor(gSessoes);
            preps = preparacao.planejar(l, pedidas, (Integer) valor(gDurPrep), (Integer) valor(gDiasAntes),
                    lembretes.todas(), LocalDateTime.now());
        }
        resultado = new Criacao(l, preps, pedidas);
        fechar();
    }

    // ---- tamanho / posição ----

    /** Altura disponível para as perguntas: a tela menos sombra, cabeçalho e botões. */
    private static double alturaMaximaDoMeio(Window dono) {
        return Math.max(240, telaDe(dono).getHeight() - 2 * 28 - 150);
    }

    private static Rectangle2D telaDe(Window dono) {
        if (dono != null) {
            List<Screen> telas = Screen.getScreensForRectangle(dono.getX(), dono.getY(), dono.getWidth(), dono.getHeight());
            if (!telas.isEmpty()) return telas.get(0).getVisualBounds();
        }
        return Screen.getPrimary().getVisualBounds();
    }

    /** Não deixa a janela passar da borda de cima ou de baixo da tela. */
    private void manterNaTela() {
        Rectangle2D tela = telaDe(stage.getOwner());
        double y = Math.min(stage.getY(), tela.getMaxY() - stage.getHeight());
        stage.setY(Math.max(tela.getMinY(), y));
    }

    // ---- animações ----

    private void animarEntrada() {
        caixa.setOpacity(0);
        caixa.setScaleX(0.94);
        caixa.setScaleY(0.94);
        new Timeline(new KeyFrame(Duration.millis(200),
                new KeyValue(caixa.opacityProperty(), 1, SUAVE),
                new KeyValue(caixa.scaleXProperty(), 1, SUAVE),
                new KeyValue(caixa.scaleYProperty(), 1, SUAVE))).play();
    }

    private void fechar() {
        if (fechando) return;
        fechando = true;
        Timeline t = new Timeline(new KeyFrame(Duration.millis(130),
                new KeyValue(caixa.opacityProperty(), 0, SUAVE),
                new KeyValue(caixa.scaleXProperty(), 0.96, SUAVE),
                new KeyValue(caixa.scaleYProperty(), 0.96, SUAVE)));
        t.setOnFinished(e -> stage.close());
        t.play();
    }

    // ---- util ----

    private static Object valor(ToggleGroup g) {
        return g.getSelectedToggle() == null ? null : g.getSelectedToggle().getUserData();
    }

    private static void selecionar(ToggleGroup g, Object valor) {
        g.getToggles().stream().filter(t -> valor.equals(t.getUserData())).findFirst()
                .ifPresent(t -> t.setSelected(true));
    }
}

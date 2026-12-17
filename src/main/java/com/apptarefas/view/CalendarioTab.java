package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.TipoTarefa;
import javafx.scene.control.CheckBox;
import javafx.scene.control.OverrunStyle;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import com.apptarefas.service.Cores;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.MateriaService;
import com.apptarefas.service.ConfiguracaoService;
import com.apptarefas.service.SessaoService;
import javafx.scene.control.ButtonBase;
import javafx.scene.text.Text;
import java.util.function.Consumer;
import javafx.animation.AnimationTimer;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.PauseTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.WritableValue;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.paint.Color;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Calendário semanal: tarefas viram blocos posicionados por dia/horário.
 * Arraste da lista lateral para agendar, arraste blocos para mover, puxe a borda
 * de baixo para mudar a duração. O arraste é feito "na mão" com eventos de mouse
 * para que o bloco acompanhe o cursor de forma fluida.
 */
public class CalendarioTab extends Tab {

    /** Altura mínima de uma hora; com o horário enxuto a grade estica para preencher a tela. */
    private static final double HORA_PX_MIN = 48;
    private static final double ALTURA_RODAPE = 26;
    private static final double GUTTER = 56;
    private static final double ALTURA_CABECALHO = 60;
    /** Margem dos blocos dentro da coluna do dia. */
    private static final double MARGEM = 2;
    private static final int META_ESTUDO_DIA = 180; // minutos de estudo que enchem a barrinha do dia
    private static final int SNAP = 15;
    private static final int DIA_MIN = 24 * 60;
    private static final Locale PT = Locale.of("pt", "BR");
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final Interpolator SUAVE = Interpolator.SPLINE(0.2, 0, 0, 1);
    private static final PseudoClass ALVO = PseudoClass.getPseudoClass("alvo");

    private enum Zona { GRADE, LATERAL, FORA }

    private final LembreteService service;
    private final SessaoService sessoes;
    private final Toast toast;
    private final Consumer<Lembrete> aoComecar;
    /** Tarefas que já apareciam como feitas (para animar o risco só quando alguém conclui). */
    private final Set<String> feitosVistos = new HashSet<>();
    private boolean listaPronta;
    private final MateriaService materias;
    private LocalDate inicioSemana = inicioDaSemana(LocalDate.now());

    private final Pane grade = new Pane();
    private final Pane linhas = new Pane();
    private final Pane camadaBlocos = new Pane();
    private final Region fantasma = new Region();
    private final Region linhaAgora = new Region();
    private final Circle pontoAgora = new Circle(5);
    private final Pane cabecalho = new Pane();
    private final ScrollPane scroll = new ScrollPane(grade);
    private final VBox lateral = new VBox();
    private final VBox listaChips = new VBox();
    private final Pane overlay = new Pane();
    private final Label tituloSemana = new Label();
    private final HBox cabecalhoSemana = new HBox(4);
    private final Window dono;
    private Runnable aoAtualizar = () -> {};
    private final ConfiguracaoService config;
    private final Map<String, Bloco> blocos = new HashMap<>();

    // ---- estado do arraste ----
    private Lembrete arrastando;
    private Node origem;
    private boolean origemNoCalendario;
    private Bloco proxy;
    private Timeline proxyAnim;
    private final DoubleProperty mouseX = new SimpleDoubleProperty();
    private final DoubleProperty mouseY = new SimpleDoubleProperty();
    private final DoubleProperty offX = new SimpleDoubleProperty();
    private final DoubleProperty offY = new SimpleDoubleProperty();
    private double offXAlvo, offYAlvo, proxyAlvoW, proxyAlvoH;
    private double cenaX, cenaY;
    private Zona zona = Zona.FORA;
    private LocalDate alvoDia;
    private int alvoMin;
    private String soltoAgora;

    // ---- fantasma (prévia do encaixe) ----
    private boolean fantasmaAtivo;
    private Timeline fantasmaAnim;
    private double fantasmaX = -1, fantasmaY = -1, fantasmaH = -1;

    private boolean rolouInicio;

    // ---- janela visível da grade (Configurações → horário do calendário) ----
    private int inicioMin = 8 * 60;
    private int fimMin = 22 * 60;
    /** Janela aberta temporariamente para mostrar tarefas fora do horário (-1 = sem expansão). */
    private int expandidoInicio = -1, expandidoFim = -1;
    private double horaPx = HORA_PX_MIN;
    private final Pane rodape = new Pane();
    private final Button voltarHorario = new Button();

    private final AnimationTimer autoScroll = new AnimationTimer() {
        @Override
        public void handle(long agora) {
            rolarAutomatico();
        }
    };

    /**
     * @param aoComecar botão "Começar" de um evento de estudo: inicia o foco nele direto
     */
    public CalendarioTab(Window dono, LembreteService service, MateriaService materias, SessaoService sessoes,
                         ConfiguracaoService config, Toast toast, Consumer<Lembrete> aoComecar) {
        super("Agenda");
        this.dono = dono;
        this.toast = toast;
        this.service = service;
        this.sessoes = sessoes;
        this.aoComecar = aoComecar;
        this.materias = materias;
        this.config = config;
        setClosable(false);

        // cabeçalho da semana (fica no topo da JanelaSemana): título, navegação e dica
        tituloSemana.getStyleClass().add("janela-titulo");
        tituloSemana.setMinWidth(Region.USE_PREF_SIZE);
        Button anterior = botaoNav(Feather.CHEVRON_LEFT, "Semana anterior");
        anterior.setOnAction(e -> irPara(inicioSemana.minusWeeks(1), false));
        Button hoje = new Button("Hoje");
        hoje.getStyleClass().addAll("secundario", "nav");
        hoje.setOnAction(e -> irPara(inicioDaSemana(LocalDate.now()), true));
        Button proxima = botaoNav(Feather.CHEVRON_RIGHT, "Próxima semana");
        proxima.setOnAction(e -> irPara(inicioSemana.plusWeeks(1), false));
        voltarHorario.getStyleClass().addAll("flat", "nav-hoje", "voltar-horario");
        voltarHorario.setFocusTraversable(false);
        voltarHorario.setTooltip(new Tooltip("Voltar ao horário das Configurações"));
        voltarHorario.setOnAction(e -> recolherJanela());
        voltarHorario.setVisible(false);
        voltarHorario.setManaged(false);
        hoje.setMinWidth(Region.USE_PREF_SIZE);
        voltarHorario.setMinWidth(Region.USE_PREF_SIZE);
        Label dica = new Label("Arraste as tarefas para um horário. Solte na lista para tirar do calendário.");
        dica.getStyleClass().add("janela-dica");
        dica.setMinWidth(0);
        HBox.setMargin(anterior, new javafx.geometry.Insets(0, 0, 0, 12));
        HBox.setMargin(dica, new javafx.geometry.Insets(0, 0, 0, 12));
        cabecalhoSemana.setAlignment(Pos.CENTER_LEFT);
        cabecalhoSemana.setMinWidth(0);
        cabecalhoSemana.getChildren().addAll(tituloSemana, anterior, hoje, proxima, voltarHorario, dica);

        // grade
        grade.getStyleClass().add("grade");
        linhas.setMouseTransparent(true);
        camadaBlocos.setPickOnBounds(false);
        fantasma.getStyleClass().add("fantasma");
        fantasma.setMouseTransparent(true);
        fantasma.setVisible(false);
        linhaAgora.getStyleClass().add("linha-agora");
        linhaAgora.setMouseTransparent(true);
        pontoAgora.getStyleClass().add("ponto-agora");
        pontoAgora.setMouseTransparent(true);
        grade.getChildren().addAll(linhas, camadaBlocos, fantasma, linhaAgora, pontoAgora);
        // a largura muda durante o layout; redesenha logo depois para os novos nós serem dimensionados
        grade.widthProperty().addListener(o -> javafx.application.Platform.runLater(() -> {
            redesenhar();
            posicionar(false, Set.of());
        }));
        grade.setOnMouseClicked(this::cliqueNaGrade);

        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("grade-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        scroll.viewportBoundsProperty().addListener((o, a, vp) -> {
            if (a != null && Math.abs(a.getHeight() - vp.getHeight()) < 0.5) return;
            javafx.application.Platform.runLater(() -> {
                if (!aplicarJanela()) return;
                redesenhar();
                posicionar(false, Set.of());
                if (!rolouInicio && vp.getHeight() > 0) {
                    rolouInicio = true;
                    scroll.setVvalue(vvaluePara(yDe(agoraMin()) - 2 * horaPx));
                }
            });
        });

        cabecalho.getStyleClass().add("cabecalho-dias");
        cabecalho.setMinHeight(ALTURA_CABECALHO);
        cabecalho.setPrefHeight(ALTURA_CABECALHO);

        rodape.getStyleClass().add("rodape-dias");
        rodape.setMinHeight(0);
        rodape.setPrefHeight(0);
        rodape.setVisible(false);

        VBox calendario = new VBox(cabecalho, scroll, rodape);
        calendario.getStyleClass().add("calendario");
        HBox.setHgrow(calendario, Priority.ALWAYS);

        criarLateral();

        HBox conteudo = new HBox(lateral, calendario);

        overlay.setMouseTransparent(true);
        setContent(new StackPane(conteudo, overlay));

        Timeline relogio = new Timeline(new KeyFrame(Duration.seconds(30), e -> atualizarLinhaAgora()));
        relogio.setCycleCount(Animation.INDEFINITE);
        relogio.play();

        // mudanças nas Configurações (horário, fim de semana, meta, nome) refletem na hora
        config.aoMudar(() -> {
            expandidoInicio = expandidoFim = -1;
            blocos.clear();
            camadaBlocos.getChildren().clear();
            aplicarJanela();
            redesenhar();
            atualizar(false);
        });
        aplicarJanela();

        // mudanças feitas fora da Agenda (sessões de foco, conclusão, desfazer) aparecem na hora
        service.aoMudar(this::atualizarDeFora);
        sessoes.aoMudar(this::atualizarDeFora);

        atualizar(false);
    }

    /** Título da semana com a navegação: fica no topo da janela, fora do conteúdo. */
    Node getCabecalhoSemana() {
        return cabecalhoSemana;
    }

    /** Chamado sempre que as tarefas são redesenhadas (criar, editar, arrastar, concluir...). */
    void aoAtualizar(Runnable ouvinte) {
        aoAtualizar = ouvinte;
    }

    /** Mostra a semana desse dia; sendo hoje, rola até a hora de agora. */
    void mostrarSemanaDe(LocalDate dia) {
        irPara(inicioDaSemana(dia), dia.equals(LocalDate.now()));
    }

    boolean arrastando() {
        return arrastando != null;
    }

    private void atualizarDeFora() {
        if (arrastando != null) return; // o soltar já redesenha tudo
        atualizar(true);
    }

    // =====================================================================
    // Lateral (tarefas sem horário)
    // =====================================================================

    private void criarLateral() {
        Label titulo = new Label("SEM HORÁRIO");
        titulo.getStyleClass().add("rotulo-secao");
        titulo.setTooltip(new Tooltip("Botão direito numa tarefa: concluir, trocar a cor e mais."));

        ScrollPane sp = new ScrollPane(listaChips);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.getStyleClass().add("lateral-scroll");
        VBox.setVgrow(sp, Priority.ALWAYS);

        lateral.getChildren().addAll(titulo, sp);
        lateral.getStyleClass().add("lateral");
        lateral.setMinWidth(240);
        lateral.setPrefWidth(240);
        lateral.setMaxWidth(240);
    }

    private static Button botaoNav(Feather icone, String dica) {
        Button b = new Button(null, new FontIcon(icone));
        b.getStyleClass().addAll("secundario", "nav");
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setAccessibleText(dica);
        b.setTooltip(new Tooltip(dica));
        return b;
    }

    private HBox criarLinha(Lembrete l) {
        Region barra = new Region();
        barra.getStyleClass().add("linha-barra");
        barra.setStyle("-fx-background-color: " + Tema.corDe(l) + ";");
        Label titulo = new Label(Textos.titulo(l));
        titulo.setTextOverrun(OverrunStyle.ELLIPSIS);
        titulo.setTooltip(new Tooltip(titulo.getText()));
        titulo.getStyleClass().add("linha-titulo");
        Label duracao = new Label(l.getDuracao() + " min");
        duracao.getStyleClass().add("evento-hora");
        VBox textos = new VBox(titulo, duracao);
        textos.setAlignment(Pos.CENTER_LEFT);
        textos.setMinWidth(0);

        HBox chip = new HBox(12, barra, textos);
        chip.setAlignment(Pos.CENTER_LEFT);
        chip.getStyleClass().add("linha-arrastavel");
        if (l.isFeito()) {
            if (listaPronta && !feitosVistos.contains(l.getId())) {
                animarRisco(chip, titulo, () -> chip.getStyleClass().add("feito"));
            } else {
                chip.getStyleClass().add("feito");
            }
        }
        configurarArraste(chip, l, false);
        return chip;
    }

    /** Tarefas sem horário; as concluídas só ficam na lista no dia em que foram concluídas. */
    static List<Lembrete> semHorario(LembreteService service, LocalDate hoje) {
        return service.semHorario().stream()
                .filter(l -> !l.isFeito()
                        || l.getConcluidaEm() != null && l.getConcluidaEm().toLocalDate().equals(hoje))
                .toList();
    }

    private static String textoFaltam(LocalDate dia) {
        long dias = ChronoUnit.DAYS.between(LocalDate.now(), dia);
        if (dias <= 0) return "é hoje";
        return dias == 1 ? "falta 1 dia" : "faltam " + dias + " dias";
    }

    private static String formatarDuracao(int min) {
        if (min < 60) return min + "min";
        return (min / 60) + "h" + (min % 60 == 0 ? "" : String.format("%02d", min % 60));
    }

    // =====================================================================
    // Atualização / layout
    // =====================================================================

    private void atualizar(boolean animar) {
        // lista lateral
        listaChips.getChildren().clear();
        List<Lembrete> sem = semHorario(service, LocalDate.now());
        sem.forEach(l -> listaChips.getChildren().add(criarLinha(l)));
        if (sem.isEmpty()) {
            Label vazio = new Label("Nenhuma tarefa sem horário");
            vazio.getStyleClass().add("lista-vazia");
            vazio.setWrapText(true);
            vazio.setMaxWidth(Double.MAX_VALUE);
            listaChips.getChildren().add(vazio);
        }

        // blocos da semana (reaproveita os nós existentes para animar as mudanças)
        List<Lembrete> semana = service.daSemana(inicioSemana);
        Set<String> ids = semana.stream().map(Lembrete::getId).collect(Collectors.toSet());
        Iterator<Map.Entry<String, Bloco>> it = blocos.entrySet().iterator();
        while (it.hasNext()) {
            Bloco b = it.next().getValue();
            if (!ids.contains(b.l.getId())) {
                it.remove();
                animar(150, () -> camadaBlocos.getChildren().remove(b),
                        kv(b.opacityProperty(), 0), kv(b.scaleXProperty(), 0.9), kv(b.scaleYProperty(), 0.9));
            }
        }
        Set<String> novos = new HashSet<>();
        for (Lembrete l : semana) {
            Bloco b = blocos.get(l.getId());
            if (b == null) {
                b = new Bloco(l, true);
                configurarArraste(b, l, true);
                blocos.put(l.getId(), b);
                camadaBlocos.getChildren().add(b);
                novos.add(l.getId());
            }
            b.atualizarVisual();
        }
        posicionar(animar, novos);
        desenharCabecalho();
        feitosVistos.clear();
        service.todas().stream().filter(Lembrete::isFeito).forEach(l -> feitosVistos.add(l.getId()));
        listaPronta = true;
        aoAtualizar.run();
    }

    /** Calcula a posição de cada bloco (dividindo a largura quando há sobreposição). */
    private void posicionar(boolean animar, Set<String> novos) {
        double cw = colW();
        if (cw <= 0) return;

        Map<LocalDate, List<Lembrete>> porDia = blocos.values().stream()
                .map(b -> b.l)
                .collect(Collectors.groupingBy(Lembrete::getDia));

        for (var entrada : porDia.entrySet()) {
            int idx = colDe(entrada.getKey());
            if (idx < 0) { // sábado/domingo escondidos
                entrada.getValue().forEach(e -> blocos.get(e.getId()).setVisible(false));
                continue;
            }
            List<Lembrete> evs = new ArrayList<>(entrada.getValue());
            evs.sort(Comparator.comparingInt(Lembrete::getInicioMin)
                    .thenComparing(Comparator.comparingInt(Lembrete::getDuracao).reversed()));

            List<Lembrete> grupo = new ArrayList<>();
            List<Integer> fimColunas = new ArrayList<>();
            Map<Lembrete, Integer> colunaDe = new HashMap<>();
            int fimGrupo = -1;
            for (Lembrete e : evs) {
                int ini = e.getInicioMin();
                int fim = Math.min(ini + e.getDuracao(), DIA_MIN);
                if (!grupo.isEmpty() && ini >= fimGrupo) {
                    aplicarGrupo(idx, grupo, colunaDe, fimColunas.size(), animar, novos);
                    grupo.clear();
                    fimColunas.clear();
                    fimGrupo = -1;
                }
                int c = 0;
                while (c < fimColunas.size() && fimColunas.get(c) > ini) c++;
                if (c == fimColunas.size()) fimColunas.add(fim); else fimColunas.set(c, fim);
                colunaDe.put(e, c);
                grupo.add(e);
                fimGrupo = Math.max(fimGrupo, fim);
            }
            if (!grupo.isEmpty()) aplicarGrupo(idx, grupo, colunaDe, fimColunas.size(), animar, novos);
        }
        soltoAgora = null;
    }

    private void aplicarGrupo(int idx, List<Lembrete> grupo, Map<Lembrete, Integer> colunaDe,
                              int colunas, boolean animar, Set<String> novos) {
        double larguraUtil = colW() - 2 * MARGEM;
        double w = larguraUtil / colunas;
        for (Lembrete e : grupo) {
            Bloco b = blocos.get(e.getId());
            double x = xDoDia(idx) + MARGEM + colunaDe.get(e) * w;
            // só a parte que cai dentro da janela visível
            int ini = Math.max(e.getInicioMin(), inicioMin);
            int fim = Math.min(Math.min(e.getInicioMin() + e.getDuracao(), DIA_MIN), fimMin);
            b.setVisible(fim > ini);
            if (fim <= ini) continue;
            double y = yDe(ini) + 1;
            double h = Math.max((fim - ini) / 60.0 * horaPx - 2, 14);
            boolean novo = novos.contains(e.getId());
            boolean direto = !animar || novo || e.getId().equals(soltoAgora);
            moverBloco(b, x, y, w - (colunas > 1 ? MARGEM : 0), h, !direto);

            if (e.getId().equals(soltoAgora)) {
                b.setOpacity(1);
            } else if (novo && animar) {
                b.setOpacity(0);
                animar(120, null, kv(b.opacityProperty(), 1));
            }
        }
    }

    private void moverBloco(Bloco b, double x, double y, double w, double h, boolean animado) {
        if (b.anim != null) b.anim.stop();
        if (animado) {
            b.anim = animar(220, null,
                    kv(b.layoutXProperty(), x), kv(b.layoutYProperty(), y),
                    kv(b.prefWidthProperty(), w), kv(b.prefHeightProperty(), h));
        } else {
            b.setLayoutX(x);
            b.setLayoutY(y);
            b.setPrefSize(w, h);
        }
    }

    /** Desenha linhas de hora, rótulos, coluna de hoje e o cabeçalho com os dias. */
    private void redesenhar() {
        double cw = colW();
        if (cw <= 0) return;
        double largura = grade.getWidth();
        double altura = alturaGrade();
        int hojeIdx = colDe(LocalDate.now());

        linhas.getChildren().clear();
        if (hojeIdx >= 0) {
            Region destaque = new Region();
            destaque.getStyleClass().add("coluna-hoje");
            destaque.setLayoutX(xDoDia(hojeIdx));
            destaque.setPrefSize(cw, altura);
            linhas.getChildren().add(destaque);
        }
        for (int h = inicioMin / 60; h < fimMin / 60; h++) {
            double y = yDe(h * 60);
            if (h > inicioMin / 60) linhas.getChildren().add(traco("linha-hora", GUTTER, y, largura - GUTTER, 1));
            Label rotulo = new Label(String.format("%02d:00", h));
            rotulo.getStyleClass().add("rotulo-hora");
            rotulo.setLayoutY(h == inicioMin / 60 ? 0 : y - 9); // a primeira hora começa colada no cabeçalho
            rotulo.setPrefWidth(GUTTER - 12);
            rotulo.setAlignment(Pos.CENTER_RIGHT);
            linhas.getChildren().add(rotulo);
        }
        for (int i = 0; i < nDias(); i++) linhas.getChildren().add(traco("linha-dia", xDoDia(i), 0, 1, altura));
        desenharCabecalho();
        atualizarLinhaAgora();
    }

    /** Linha de 1px como Region: encaixa nos pixels da tela, então todas ficam com a mesma espessura. */
    private Region traco(String classe, double x, double y, double w, double h) {
        Region t = new Region();
        t.getStyleClass().add(classe);
        t.setLayoutX(linhas.snapPositionX(x));
        t.setLayoutY(linhas.snapPositionY(y));
        t.setPrefSize(w, h);
        return t;
    }

    /** Dia da semana + número (hoje em círculo) + barrinha com o estudo planejado do dia. */
    private void desenharCabecalho() {
        double cw = colW();
        if (cw <= 0) return;
        LocalDate hoje = LocalDate.now();
        Map<LocalDate, Integer> estudo = new HashMap<>(); // estudo planejado no calendário
        for (Lembrete l : service.daSemana(inicioSemana)) {
            if (l.getTipo() == TipoTarefa.ESTUDO) estudo.merge(l.getDia(), l.getDuracao(), Integer::sum);
        }

        // tarefas que ficam fora da janela visível, por coluna
        int[] antes = new int[nDias()], depois = new int[nDias()];
        int menorInicio = inicioMin, maiorFim = fimMin;
        for (Lembrete l : service.daSemana(inicioSemana)) {
            int c = colDe(l.getDia());
            if (c < 0) continue;
            int ini = l.getInicioMin(), fim = Math.min(ini + l.getDuracao(), DIA_MIN);
            if (ini < inicioMin) { antes[c]++; menorInicio = Math.min(menorInicio, ini); }
            if (fim > fimMin) { depois[c]++; maiorFim = Math.max(maiorFim, fim); }
        }
        boolean temAntes = java.util.Arrays.stream(antes).anyMatch(n -> n > 0);
        boolean temDepois = java.util.Arrays.stream(depois).anyMatch(n -> n > 0);
        double alturaCab = ALTURA_CABECALHO + (temAntes ? 18 : 0);
        cabecalho.setMinHeight(alturaCab);
        cabecalho.setPrefHeight(alturaCab);
        rodape.setVisible(temDepois);
        rodape.setMinHeight(temDepois ? ALTURA_RODAPE : 0);
        rodape.setPrefHeight(temDepois ? ALTURA_RODAPE : 0);
        rodape.getChildren().clear();
        int expandirPara = menorInicio, expandirAte = maiorFim;

        cabecalho.getChildren().clear();
        for (int i = 0; i < nDias(); i++) {
            LocalDate d = diaDaCol(i);
            Label nome = new Label(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, PT)
                    .replace(".", "").toUpperCase(PT));
            nome.getStyleClass().add("dia-nome");
            Label numero = new Label(String.valueOf(d.getDayOfMonth()));
            numero.getStyleClass().add("dia-numero");
            if (d.equals(hoje)) {
                nome.getStyleClass().add("hoje");
                numero.getStyleClass().add("hoje");
            }

            double largura = Math.max(16, Math.min(56, cw - 24));
            int planejado = estudo.getOrDefault(d, 0);
            int focado = sessoes.minutosDoDia(d);
            double escala = Math.max(META_ESTUDO_DIA, Math.max(planejado, focado));
            Region planejadoBarra = new Region();
            planejadoBarra.getStyleClass().add("barra-planejada");
            planejadoBarra.setMaxWidth(Region.USE_PREF_SIZE);
            planejadoBarra.setPrefWidth(largura * planejado / escala);
            Region preenchido = new Region();
            preenchido.getStyleClass().add("barra-preenchida");
            preenchido.setMaxWidth(Region.USE_PREF_SIZE);
            preenchido.setPrefWidth(largura * focado / escala);
            StackPane trilha = new StackPane(planejadoBarra, preenchido);
            trilha.getStyleClass().addAll("barra-trilha", "barra-fina");
            trilha.setAlignment(Pos.CENTER_LEFT);
            trilha.setPrefWidth(largura);
            trilha.setMaxWidth(largura);
            if (planejado > 0 || focado > 0) {
                Tooltip.install(trilha, new Tooltip("Estudo planejado: " + formatarDuracao(planejado)
                        + "\nFoco registrado: " + formatarDuracao(focado)));
            }

            HBox dia = new HBox(8, nome, numero);
            dia.setAlignment(Pos.CENTER);
            VBox coluna = new VBox(4, dia, trilha);
            coluna.setAlignment(Pos.CENTER);
            coluna.setLayoutX(xDoDia(i));
            coluna.setLayoutY(12);
            coluna.setPrefWidth(cw);
            cabecalho.getChildren().addAll(traco("separador-dia", xDoDia(i), 18, 1, 16), coluna);

            if (antes[i] > 0) {
                Label m = marcador(Feather.ARROW_UP, antes[i] + " antes das " + hhmm(inicioMin),
                        antes[i] + (antes[i] == 1 ? " tarefa começa" : " tarefas começam") + " antes das "
                                + hhmm(inicioMin) + ".\nClique para mostrar.",
                        () -> expandirJanela(expandirPara, fimMin));
                m.setLayoutX(xDoDia(i));
                m.setLayoutY(ALTURA_CABECALHO - 4);
                m.setPrefWidth(cw);
                cabecalho.getChildren().add(m);
            }
            if (depois[i] > 0) {
                Label m = marcador(Feather.ARROW_DOWN, depois[i] + " após as " + hhmm(fimMin),
                        depois[i] + (depois[i] == 1 ? " tarefa passa" : " tarefas passam") + " das "
                                + hhmm(fimMin) + ".\nClique para mostrar.",
                        () -> expandirJanela(inicioMin, expandirAte));
                m.setLayoutX(xDoDia(i));
                m.setLayoutY(4);
                m.setPrefWidth(cw);
                rodape.getChildren().add(m);
            }
        }
        tituloSemana.setText(formatarTitulo());
    }

    private void atualizarLinhaAgora() {
        int idx = colDe(LocalDate.now());
        double agora = LocalTime.now().toSecondOfDay() / 60.0;
        boolean visivel = idx >= 0 && colW() > 0 && agora >= inicioMin && agora <= fimMin;
        linhaAgora.setVisible(visivel);
        pontoAgora.setVisible(visivel);
        if (!visivel) return;
        double y = (agora - inicioMin) / 60.0 * horaPx;
        linhaAgora.setLayoutX(xDoDia(idx));
        linhaAgora.setLayoutY(y - 1);
        linhaAgora.setPrefSize(colW(), 2);
        pontoAgora.setCenterX(xDoDia(idx));
        pontoAgora.setCenterY(y);
        linhaAgora.toFront();
        pontoAgora.toFront();
    }

    // =====================================================================
    // Navegação
    // =====================================================================

    private void irPara(LocalDate novaSemana, boolean rolarParaAgora) {
        irPara(novaSemana, rolarParaAgora, null);
    }

    /** Troca de semana; {@code depois} roda quando a nova semana já está montada. */
    private void irPara(LocalDate novaSemana, boolean rolarParaAgora, Runnable depois) {
        if (rolarParaAgora) rolarParaAgora();
        if (novaSemana.equals(inicioSemana)) {
            if (depois != null) depois.run();
            return;
        }

        inicioSemana = novaSemana;
        if (expandidoInicio >= 0) {
            expandidoInicio = expandidoFim = -1;
            aplicarJanela();
        }
        blocos.clear();
        camadaBlocos.getChildren().clear();
        redesenhar();
        atualizar(false);
        if (depois != null) depois.run();
    }

    private void rolarParaAgora() {
        double y = yDe(agoraMin()) - 2 * horaPx;
        animar(350, null, kv(scroll.vvalueProperty(), vvaluePara(y)));
    }

    // =====================================================================
    // Arrastar e soltar (feito com eventos de mouse para ficar fluido)
    // =====================================================================

    private void configurarArraste(Node no, Lembrete l, boolean noCalendario) {
        double[] press = new double[2];
        boolean[] arrastou = {false};

        no.setOnMousePressed(e -> {
            if (noCheckBox(e, no)) return;
            if (e.getButton() != MouseButton.PRIMARY || arrastando != null) return;
            press[0] = e.getSceneX();
            press[1] = e.getSceneY();
            arrastou[0] = false;
            e.consume();
        });
        no.setOnMouseDragged(e -> {
            if (noCheckBox(e, no)) return;
            if (e.getButton() != MouseButton.PRIMARY) return;
            if (!arrastou[0]) {
                if (arrastando != null) return;
                if (Math.hypot(e.getSceneX() - press[0], e.getSceneY() - press[1]) < 5) return;
                arrastou[0] = true;
                iniciarArraste(no, l, noCalendario, press[0], press[1]);
            }
            moverArraste(e.getSceneX(), e.getSceneY());
            e.consume();
        });
        no.setOnMouseReleased(e -> {
            if (noCheckBox(e, no)) return;
            if (e.getButton() == MouseButton.PRIMARY) {
                if (arrastou[0]) soltarArraste(); else editar(l);
                arrastou[0] = false;
            }
            e.consume();
        });
        no.setOnMouseClicked(Event::consume);
        no.setOnContextMenuRequested(e -> {
            if (arrastando != null) return;
            menuDaTarefa(l).show(no, e.getScreenX(), e.getScreenY());
            e.consume();
        });
    }

    /** Botão direito: Concluir / Reabrir, Cor, Editar, Excluir. */
    ContextMenu menuDaTarefa(Lembrete l) {
        MenuItem concluir = new MenuItem(l.isFeito() ? "Reabrir" : "Concluir",
                Icones.de(l.isFeito() ? Feather.CORNER_UP_LEFT : Feather.CHECK));
        concluir.setOnAction(e -> service.marcarFeito(l, !l.isFeito(), LocalDateTime.now()));

        Menu cor = new Menu("Cor");
        String atual = Cores.normalizar(l.getCor());
        MenuItem padrao = new MenuItem((atual == null ? "● " : "    ") + "Padrão do tipo", bolinha(l.getTipo().getCor()));
        padrao.setOnAction(e -> service.definirCor(l, null));
        cor.getItems().addAll(padrao, new SeparatorMenuItem());
        for (Cores.Opcao o : Tema.OPCOES) {
            MenuItem item = new MenuItem((atual != null && Tema.pastel(o.hex()).equals(Tema.pastel(atual)) ? "● " : "    ") + o.nome(), bolinha(o.hex()));
            item.setOnAction(e -> service.definirCor(l, o.hex()));
            cor.getItems().add(item);
        }

        MenuItem editar = new MenuItem("Editar…");
        editar.setOnAction(e -> editar(l));
        MenuItem excluir = new MenuItem("Excluir");
        excluir.getStyleClass().add("menu-perigo");
        excluir.setOnAction(e -> excluir(l));

        ContextMenu menu = new ContextMenu(concluir, cor, new SeparatorMenuItem(), editar, excluir);
        menu.getStyleClass().add("menu-tarefa");
        return menu;
    }

    private static Circle bolinha(String hex) {
        Circle c = new Circle(6, Color.web(Tema.pastel(hex)));
        return c;
    }

    private void excluir(Lembrete l) {
        int pendentes = service.preparacoesPendentes(l).size();
        if (pendentes == 0) {
            service.remover(l);
        } else {
            ButtonType junto = new ButtonType("Excluir tudo", ButtonBar.ButtonData.YES);
            ButtonType so = new ButtonType("Só o evento", ButtonBar.ButtonData.NO);
            ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
            Alert a = new Alert(Alert.AlertType.CONFIRMATION, null, junto, so, cancelar);
            a.initOwner(janela());
            a.setTitle("Excluir");
            a.setHeaderText(null);
            a.setGraphic(null);
            Label pergunta = new Label("Excluir também " + (pendentes == 1 ? "a sessão de preparação não concluída?"
                    : "as " + pendentes + " sessões de preparação não concluídas?"));
            pergunta.setWrapText(true);
            VBox texto = new VBox(8, ModalBase.titulo("Excluir “" + Textos.titulo(l) + "”"), pergunta);
            texto.setPrefWidth(420);
            a.getDialogPane().setContent(texto);
            Button botaoSo = (Button) a.getDialogPane().lookupButton(so);
            botaoSo.getStyleClass().add("secundario");
            botaoSo.setCancelButton(false); // o tipo NO também responde ao Esc: o Esc excluiria o evento
            a.getDialogPane().lookupButton(cancelar).getStyleClass().add("secundario");
            ModalBase.vestir(a);
            Optional<ButtonType> r = a.showAndWait();
            if (r.isEmpty() || (r.get() != junto && r.get() != so)) return;
            service.removerEvento(l, r.get() == junto);
        }
        atualizar(true);
    }

    /** O evento principal mudou de horário: oferece levar junto as sessões de preparação. */
    private void perguntarReagendar(Lembrete evento, LocalDateTime inicioAntigo) {
        int n = service.preparacoesPendentes(evento).size();
        if (n == 0) return;
        Label msg = new Label(n == 1 ? "Reagendar a sessão de preparação também?"
                : "Reagendar as " + n + " sessões de preparação também?");
        msg.getStyleClass().add("toast-texto");
        Button sim = new Button("Sim");
        sim.getStyleClass().addAll("accent", "botao-pequeno");
        Button nao = new Button("Não");
        nao.getStyleClass().addAll("flat", "toast-acao");
        nao.setOnAction(e -> toast.esconder());
        sim.setOnAction(e -> {
            toast.esconder();
            int fora = service.reagendarPreparacoes(evento, inicioAntigo, LocalDateTime.now());
            Label ok = new Label(fora == 0 ? "Preparação reagendada"
                    : "Reagendada — " + fora + (fora == 1 ? " sessão não coube" : " sessões não couberam")
                    + " (estão na lista)");
            ok.getStyleClass().add("toast-texto");
            toast.mostrar(Duration.seconds(4), null, ok);
        });
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox linha = new HBox(8, msg, espaco, nao, sim);
        linha.setAlignment(Pos.CENTER_LEFT);
        toast.mostrar(Duration.seconds(10), null, linha);
    }

    /** O clique foi no checkbox da lista? Então deixa o checkbox tratar. */
    private static boolean noCheckBox(MouseEvent e, Node dono) {
        Node n = e.getPickResult().getIntersectedNode();
        while (n != null && n != dono) {
            if (n instanceof CheckBox || n instanceof ButtonBase) return true;
            n = n.getParent();
        }
        return false;
    }

    private void iniciarArraste(Node no, Lembrete l, boolean noCalendario, double px, double py) {
        arrastando = l;
        origem = no;
        origemNoCalendario = noCalendario;

        Bounds b = no.localToScene(no.getBoundsInLocal());
        proxy = new Bloco(l, false);
        proxy.getStyleClass().add("proxy");
        proxy.setPrefSize(b.getWidth(), b.getHeight());
        proxyAlvoW = b.getWidth();
        proxyAlvoH = b.getHeight();
        offX.set(px - b.getMinX());
        offY.set(py - b.getMinY());
        offXAlvo = offX.get();
        offYAlvo = offY.get();
        Point2D m = overlay.sceneToLocal(px, py);
        mouseX.set(m.getX());
        mouseY.set(m.getY());
        proxy.layoutXProperty().bind(mouseX.subtract(offX));
        proxy.layoutYProperty().bind(mouseY.subtract(offY));
        overlay.getChildren().add(proxy);

        animar(140, null, kv(proxy.scaleXProperty(), 1.03), kv(proxy.scaleYProperty(), 1.03));
        animar(140, null, kv(no.opacityProperty(), 0.3));
        zona = Zona.FORA;
        autoScroll.start();
    }

    private void moverArraste(double sx, double sy) {
        cenaX = sx;
        cenaY = sy;
        Point2D m = overlay.sceneToLocal(sx, sy);
        mouseX.set(m.getX());
        mouseY.set(m.getY());
        atualizarAlvo();
    }

    /** Descobre sobre o que o mouse está (grade, lateral ou fora) e atualiza a prévia. */
    private void atualizarAlvo() {
        if (arrastando == null) return;
        Bounds vp = scroll.localToScene(scroll.getBoundsInLocal());
        Bounds lat = lateral.localToScene(lateral.getBoundsInLocal());

        if (vp.contains(cenaX, cenaY) && colW() > 0) {
            zona = Zona.GRADE;
            lateral.pseudoClassStateChanged(ALVO, false);
            int dur = arrastando.getDuracao();
            morfarProxy(colW() - 2 * MARGEM, Math.min(dur, fimMin - inicioMin) / 60.0 * horaPx - 2);

            Point2D g = grade.sceneToLocal(cenaX, cenaY);
            int dia = limitar((int) Math.floor((g.getX() - GUTTER) / colW()), 0, nDias() - 1);
            double topo = g.getY() - offYAlvo;
            int min = limitar(arredondar(minDeY(topo)), inicioMin, Math.max(inicioMin, (fimMin - dur) / SNAP * SNAP));
            alvoDia = diaDaCol(dia);
            alvoMin = min;
            proxy.mostrarHorario(LocalTime.of(min / 60, min % 60), dur);
            mostrarFantasma(dia, min, dur);
        } else if (lat.contains(cenaX, cenaY)) {
            zona = Zona.LATERAL;
            esconderFantasma();
            lateral.pseudoClassStateChanged(ALVO, origemNoCalendario);
            morfarProxy(Math.max(listaChips.getWidth(), 180), 40);
            proxy.esconderHorario();
        } else {
            zona = Zona.FORA;
            esconderFantasma();
            lateral.pseudoClassStateChanged(ALVO, false);
        }
    }

    /** Anima o tamanho do bloco arrastado (ex.: o card da lista "vira" um bloco do calendário). */
    private void morfarProxy(double w, double h) {
        if (Math.abs(w - proxyAlvoW) < 1 && Math.abs(h - proxyAlvoH) < 1) return;
        proxyAlvoW = w;
        proxyAlvoH = h;
        offXAlvo = limitarD(offX.get(), 6, w - 12);
        offYAlvo = limitarD(offY.get(), 6, Math.max(h - 8, 6));
        if (proxyAnim != null) proxyAnim.stop();
        proxyAnim = animar(170, null,
                kv(proxy.prefWidthProperty(), w), kv(proxy.prefHeightProperty(), h),
                kv(offX, offXAlvo), kv(offY, offYAlvo));
    }

    private void soltarArraste() {
        autoScroll.stop();
        lateral.pseudoClassStateChanged(ALVO, false);
        if (proxyAnim != null) proxyAnim.stop();

        Lembrete l = arrastando;
        Bloco p = proxy;
        Node orig = origem;
        boolean doCalendario = origemNoCalendario;
        arrastando = null;
        proxy = null;
        if (l == null || p == null) return;
        p.layoutXProperty().unbind();
        p.layoutYProperty().unbind();

        switch (zona) {
            case GRADE -> {
                LocalDate dia = alvoDia;
                int min = alvoMin;
                int idx = colDe(dia);
                Point2D destino = overlay.sceneToLocal(grade.localToScene(xDoDia(idx) + MARGEM, yDe(min) + 1));
                double h = Math.max(Math.min(l.getDuracao(), fimMin - min) / 60.0 * horaPx - 2, 14);
                LocalDateTime antes = l.isAgendado() ? l.getInicioDataHora() : null;
                animar(180, () -> {
                    l.agendar(dia, LocalTime.of(min / 60, min % 60));
                    service.salvar();
                    overlay.getChildren().remove(p);
                    esconderFantasmaAgora();
                    soltoAgora = l.getId();
                    atualizar(true);
                    if (antes != null && !antes.equals(l.getInicioDataHora())) perguntarReagendar(l, antes);
                },
                        kv(p.layoutXProperty(), destino.getX()), kv(p.layoutYProperty(), destino.getY()),
                        kv(p.prefWidthProperty(), colW() - 2 * MARGEM), kv(p.prefHeightProperty(), h),
                        kv(p.scaleXProperty(), 1), kv(p.scaleYProperty(), 1));
            }
            case LATERAL -> {
                if (doCalendario) {
                    animar(180, () -> {
                        overlay.getChildren().remove(p);
                        l.desagendar();
                        service.salvar();
                        atualizar(true);
                    }, kv(p.opacityProperty(), 0), kv(p.scaleXProperty(), 0.85), kv(p.scaleYProperty(), 0.85));
                } else {
                    voltar(p, orig);
                }
            }
            default -> voltar(p, orig);
        }
    }

    /** Soltou num lugar inválido: o bloco volta deslizando para onde estava. */
    private void voltar(Bloco p, Node orig) {
        esconderFantasma();
        Bounds b = orig.localToScene(orig.getBoundsInLocal());
        Point2D d = overlay.sceneToLocal(b.getMinX(), b.getMinY());
        animar(220, () -> {
            overlay.getChildren().remove(p);
            animar(120, null, kv(orig.opacityProperty(), 1));
        },
                kv(p.layoutXProperty(), d.getX()), kv(p.layoutYProperty(), d.getY()),
                kv(p.prefWidthProperty(), b.getWidth()), kv(p.prefHeightProperty(), b.getHeight()),
                kv(p.scaleXProperty(), 1), kv(p.scaleYProperty(), 1));
    }

    /** Rola a grade sozinha quando o mouse chega perto da borda durante o arraste. */
    private void rolarAutomatico() {
        if (arrastando == null) return;
        Bounds vp = scroll.localToScene(scroll.getBoundsInLocal());
        if (cenaX < vp.getMinX() || cenaX > vp.getMaxX()) return;
        double margem = 48;
        double velocidade = 0;
        if (cenaY >= vp.getMinY() && cenaY < vp.getMinY() + margem) {
            velocidade = -(vp.getMinY() + margem - cenaY) / margem * 14;
        } else if (cenaY <= vp.getMaxY() && cenaY > vp.getMaxY() - margem) {
            velocidade = (cenaY - (vp.getMaxY() - margem)) / margem * 14;
        }
        if (velocidade == 0) return;
        double max = grade.getHeight() - scroll.getViewportBounds().getHeight();
        if (max <= 0) return;
        scroll.setVvalue(limitarD(scroll.getVvalue() + velocidade / max, 0, 1));
        atualizarAlvo();
    }

    // ---- fantasma ----

    private void mostrarFantasma(int dia, int min, int dur) {
        double x = xDoDia(dia) + MARGEM;
        double y = yDe(min) + 1;
        double w = colW() - 2 * MARGEM;
        double h = Math.max(Math.min(dur, fimMin - min) / 60.0 * horaPx - 2, 14);
        if (!fantasmaAtivo) {
            fantasmaAtivo = true;
            if (fantasmaAnim != null) fantasmaAnim.stop();
            fantasma.setLayoutX(x);
            fantasma.setLayoutY(y);
            fantasma.setPrefSize(w, h);
            fantasma.setVisible(true);
            fantasma.setOpacity(0);
            fantasmaAnim = animar(140, null, kv(fantasma.opacityProperty(), 1));
        } else if (x != fantasmaX || y != fantasmaY || h != fantasmaH) {
            if (fantasmaAnim != null) fantasmaAnim.stop();
            fantasmaAnim = animar(110, null,
                    kv(fantasma.layoutXProperty(), x), kv(fantasma.layoutYProperty(), y),
                    kv(fantasma.prefWidthProperty(), w), kv(fantasma.prefHeightProperty(), h),
                    kv(fantasma.opacityProperty(), 1));
        }
        fantasmaX = x;
        fantasmaY = y;
        fantasmaH = h;
    }

    private void esconderFantasma() {
        if (!fantasmaAtivo) return;
        fantasmaAtivo = false;
        fantasmaX = fantasmaY = fantasmaH = -1;
        if (fantasmaAnim != null) fantasmaAnim.stop();
        fantasmaAnim = animar(120, () -> fantasma.setVisible(false), kv(fantasma.opacityProperty(), 0));
    }

    private void esconderFantasmaAgora() {
        fantasmaAtivo = false;
        fantasmaX = fantasmaY = fantasmaH = -1;
        if (fantasmaAnim != null) fantasmaAnim.stop();
        fantasma.setVisible(false);
    }

    // =====================================================================
    // Criar / editar
    // =====================================================================

    private void cliqueNaGrade(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY || !e.isStillSincePress()) return;
        if (e.getX() < GUTTER || colW() <= 0) return;
        int dia = limitar((int) Math.floor((e.getX() - GUTTER) / colW()), 0, nDias() - 1);
        int min = limitar((int) Math.floor(minDeY(e.getY()) / 30) * 30, inicioMin, Math.max(inicioMin, fimMin - 60));
        mostrarFantasma(dia, min, 60);

        LocalDate d = diaDaCol(dia);
        LocalTime t = LocalTime.of(min / 60, min % 60);
        abrirCriador(d.atTime(t));
    }

    /** Abre o Criador rápido com horário automático (botão "+ Nova tarefa" e Ctrl+N). */
    public void abrirCriadorRapido() {
        abrirCriador(null);
    }

    private void abrirCriador(LocalDateTime horarioFixo) {
        Optional<CriadorRapido.Criacao> criado = new CriadorRapido(janela(), service, materias, horarioFixo).mostrar();
        esconderFantasma();
        criado.ifPresent(c -> {
            Lembrete l = c.tarefa();
            if (c.pedidas() == 0) service.adicionar(l);
            else service.adicionarComPreparacoes(l, c.preparacoes());
            if (getContent().getScene() != null) focarEvento(l); // na lista não há grade para rolar
            if (c.pedidas() > 0) {
                Label msg = new Label(c.preparacoes().isEmpty() ? "Nenhuma sessão de preparação coube antes do evento"
                        : c.preparacoes().size() + (c.preparacoes().size() == 1 ? " sessão" : " sessões")
                        + " de preparação criada" + (c.preparacoes().size() == 1 ? "" : "s")
                        + (c.naoCouberam() > 0 ? " — " + c.naoCouberam() + " não coube" + (c.naoCouberam() == 1 ? "" : "ram") : ""));
                msg.getStyleClass().add("toast-texto");
                toast.mostrar(Duration.seconds(4), null, msg);
            }
        });
    }

    /** Vai até a semana do evento, rola até o horário e destaca o bloco. */
    private void focarEvento(Lembrete l) {
        // evento fora do horário visível: abre a janela até ele (temporário)
        int fimEv = Math.min(l.getInicioMin() + l.getDuracao(), DIA_MIN);
        if (l.getInicioMin() < inicioMin || fimEv > fimMin) {
            expandirJanela(Math.min(inicioMin, l.getInicioMin()), Math.max(fimMin, fimEv));
        }
        double y = yDe(l.getInicioMin()) - 1.5 * horaPx;
        animar(350, null, kv(scroll.vvalueProperty(), vvaluePara(y)));
        LocalDate semana = inicioDaSemana(l.getDia());
        if (semana.equals(inicioSemana)) {
            atualizar(true);
            destacar(l.getId());
        } else {
            irPara(semana, false, () -> destacar(l.getId()));
        }
    }

    private void destacar(String id) {
        Bloco b = blocos.get(id);
        if (b == null) return;
        b.toFront();
        b.getStyleClass().add("destaque");
        PauseTransition fim = new PauseTransition(Duration.millis(1600));
        fim.setOnFinished(e -> b.getStyleClass().remove("destaque"));
        fim.play();
    }

    void editar(Lembrete l) {
        String quando = l.isAgendado()
                ? descreverQuando(l.getDia(), l.getInicio(), l.getDuracao())
                : "Sem horário — arraste para o calendário";
        TarefaDialog dlg = new TarefaDialog(janela(), "Editar tarefa", l, quando);
        if (l.getTipo().geraPreparacao()) {
            dlg.mostrarPreparacoes(() -> service.preparacoesDe(l), () -> {
                Optional<Lembrete> nova = service.adicionarPreparacao(l, LocalDateTime.now());
                return nova.isPresent() ? null : "Sem horário livre antes do evento";
            });
        }
        Optional<TarefaDialog.Acao> r = dlg.showAndWait();
        if (r.isEmpty()) return;
        if (r.get() == TarefaDialog.Acao.EXCLUIR) {
            excluir(l);
            return;
        } else {
            l.setTitulo(dlg.getTitulo());
            l.setPrioridade(dlg.getPrioridade());
            l.setTecnica(dlg.getTecnica());
            l.setCor(Cores.normalizar(dlg.getCor()));
            service.salvar();
            service.marcarFeito(l, dlg.isFeito(), LocalDateTime.now());
        }
        atualizar(true);
    }

    // =====================================================================
    // Bloco (evento no calendário)
    // =====================================================================

    private class Bloco extends VBox {
        final Lembrete l;
        final Label titulo = new Label();
        final Label icone = new Label();
        final Label hora = new Label();
        final Label faltam = new Label();
        final Label prep = new Label();
        final Hyperlink link = new Hyperlink();
        final Tooltip dicaVinculo = new Tooltip();
        final Button play = new Button(null, new FontIcon(Feather.PLAY));
        final Region alca = new Region();
        private final HBox linhaHora;
        private final Region respiro = new Region();
        private final BooleanProperty podeComecar = new SimpleBooleanProperty();
        private boolean feitoMostrado;
        private final boolean interativo;
        Timeline anim;
        private double iniY, iniH;
        private int durTemp;
        private String horaInicio = "", horario = "";

        Bloco(Lembrete l, boolean interativo) {
            super(1);
            this.l = l;
            this.interativo = interativo;
            getStyleClass().add("evento");
            setMinSize(0, 0);
            titulo.getStyleClass().add("evento-titulo");
            titulo.setTextOverrun(OverrunStyle.ELLIPSIS);
            titulo.setMaxWidth(Double.MAX_VALUE);
            titulo.setMinWidth(0);
            HBox.setHgrow(titulo, Priority.ALWAYS);
            icone.getStyleClass().add("evento-icone");
            icone.setMinWidth(Region.USE_PREF_SIZE);
            play.getStyleClass().add("evento-play");
            play.setFocusTraversable(false);
            play.setTooltip(new Tooltip("Começar foco nesta tarefa"));
            play.setOnAction(e -> aoComecar.accept(l));
            // fora do layout e só com o mouse em cima: não tira espaço do título
            play.setManaged(false);
            play.visibleProperty().bind(podeComecar.and(hoverProperty()));
            HBox topo = new HBox(titulo);
            topo.setAlignment(Pos.CENTER_LEFT);
            topo.setMinHeight(0);
            Region meio = new Region();
            HBox.setHgrow(meio, Priority.ALWAYS);
            linhaHora = new HBox(4, hora, meio, icone);
            linhaHora.setAlignment(Pos.CENTER_LEFT);
            hora.setMinWidth(Region.USE_PREF_SIZE);
            hora.getStyleClass().add("evento-hora");
            faltam.getStyleClass().add("evento-faltam");
            respiro.setMinHeight(0);
            VBox.setVgrow(respiro, Priority.ALWAYS);
            prep.getStyleClass().add("evento-prep");
            link.getStyleClass().add("evento-link");
            link.setFocusTraversable(false);
            link.setTextOverrun(OverrunStyle.ELLIPSIS);
            link.setMaxWidth(Double.MAX_VALUE);
            link.setOnAction(e -> service.eventoDe(l).filter(Lembrete::isAgendado).ifPresent(CalendarioTab.this::focarEvento));
            getChildren().addAll(topo, linhaHora, prep, link, respiro, faltam, play);
            heightProperty().addListener(o -> ajustarHora());
            widthProperty().addListener(o -> ajustarHora());
            // coluna estreita: só cabe o horário
            icone.visibleProperty().bind(widthProperty().greaterThanOrEqualTo(130));
            icone.managedProperty().bind(icone.visibleProperty());

            if (interativo) {
                Rectangle clip = new Rectangle();
                clip.widthProperty().bind(widthProperty());
                clip.heightProperty().bind(heightProperty());
                clip.setArcWidth(12);
                clip.setArcHeight(12);
                setClip(clip);
                configurarAlca();
            }
            feitoMostrado = l.isFeito();
            atualizarVisual();
        }

        /** Alça na borda de baixo para mudar a duração. */
        private void configurarAlca() {
            alca.getStyleClass().add("alca");
            alca.setManaged(false);
            getChildren().add(alca);
            alca.setOnMousePressed(e -> {
                if (e.getButton() != MouseButton.PRIMARY) return;
                if (anim != null) anim.stop();
                iniY = e.getSceneY();
                iniH = getHeight();
                durTemp = l.getDuracao();
                toFront();
                getStyleClass().add("redimensionando");
                e.consume();
            });
            alca.setOnMouseDragged(e -> {
                if (e.getButton() != MouseButton.PRIMARY) return;
                int inicio = l.getInicioMin();
                int topoMin = Math.max(inicio, inicioMin); // início visível (pode estar cortado)
                double maxH = Math.max(fimMin - topoMin, SNAP) / 60.0 * horaPx - 2;
                double h = limitarD(iniH + e.getSceneY() - iniY, horaPx / 4 - 2, maxH);
                setPrefHeight(h);
                int fimNovo = topoMin + arredondar((h + 2) / horaPx * 60);
                durTemp = limitar(fimNovo - inicio, SNAP, DIA_MIN - inicio);
                mostrarHorario(l.getInicio(), durTemp);
                e.consume();
            });
            alca.setOnMouseReleased(e -> {
                if (e.getButton() != MouseButton.PRIMARY) return;
                getStyleClass().remove("redimensionando");
                l.setDuracao(durTemp);
                service.salvar();
                atualizar(true);
                e.consume();
            });
            alca.setOnMouseClicked(Event::consume);
        }

        @Override
        protected void layoutChildren() {
            super.layoutChildren();
            if (alca.getParent() == this) alca.resizeRelocate(0, getHeight() - 5, getWidth(), 5);
            double w = play.prefWidth(-1), h = Math.min(20, getHeight() - 2);
            play.resizeRelocate(getWidth() - w - 2, 1, w, h);
        }

        void atualizarVisual() {
            titulo.setText(Textos.titulo(l));
            titulo.setGraphic(l.isFeito() ? Icones.de(Feather.CHECK) : null);
            podeComecar.set(interativo && l.getTipo() == TipoTarefa.ESTUDO && !l.isFeito());
            getStyleClass().removeIf(c -> c.startsWith("tipo-"));
            getStyleClass().add(switch (l.getTipo()) {
                case PROVA -> "tipo-prova";
                case ESTUDO -> "tipo-estudo";
                default -> "tipo-lembrete";
            });
            // estilo Google Agenda / Notion: barra de 3px na cor cheia + fundo com 20% da cor
            String cor = Tema.corDe(l);
            setStyle("-fx-background-color: " + cor + ", -fundo, " + Cores.comOpacidade(cor, 0.2) + ";"
                    + "-fx-background-insets: 0, 0 0 0 3, 0 0 0 3;"
                    + "-fx-background-radius: 6, 0 6 6 0, 0 6 6 0;");
            icone.setGraphic(l.getTecnica() != null ? Icones.de(l.getTecnica()) : null);
            prep.setText("");
            if (l.getTipo().geraPreparacao()) {
                LembreteService.ProgressoPreparo pp = service.progressoPreparo(l);
                if (pp.preparado()) prep.setText("Preparado");
                else if (pp.total() > 0) prep.setText(pp.feitas() + "/" + pp.total()
                        + (pp.total() == 1 ? " preparação" : " preparações"));
            }
            link.setText(service.eventoDe(l).map(e -> "Prepara: " + Textos.titulo(e)).orElse(""));
            String dica = (prep.getText() + "\n" + link.getText()).strip();
            dicaVinculo.setText((Textos.titulo(l) + "\n" + (l.isAgendado() ? l.getInicio().format(HH_MM) + "–"
                    + l.getInicio().plusMinutes(l.getDuracao()).format(HH_MM) : "") + "\n" + dica).strip()); // podem estar cortados no bloco
            Tooltip.install(this, dicaVinculo);
            faltam.setText((l.getTipo() == TipoTarefa.PROVA || l.getTipo() == TipoTarefa.APRESENTACAO) && l.isAgendado() && !l.getDia().isBefore(LocalDate.now())
                    ? textoFaltam(l.getDia()) : "");
            if (!l.isFeito()) {
                getStyleClass().remove("feito");
            } else if (!feitoMostrado && getScene() != null) {
                animarRisco(this, titulo, () -> {
                    if (l.isFeito() && !getStyleClass().contains("feito")) getStyleClass().add("feito");
                });
            } else if (!getStyleClass().contains("feito")) {
                getStyleClass().add("feito");
            }
            feitoMostrado = l.isFeito();
            if (l.isAgendado()) mostrarHorario(l.getInicio(), l.getDuracao()); else esconderHorario();
        }

        void mostrarHorario(LocalTime inicio, int dur) {
            horaInicio = inicio.format(HH_MM);
            horario = horaInicio + "–" + inicio.plusMinutes(dur).format(HH_MM);
            ajustarHora();
        }

        void esconderHorario() {
            horaInicio = horario = "";
            ajustarHora();
        }

        private void ajustarHora() {
            // bloco estreito (tarefas sobrepostas): só o início, em vez de um horário cortado
            hora.setText(getWidth() >= 98 ? horario : horaInicio);
            boolean mostra = !horario.isEmpty() && getHeight() >= 36 && getWidth() >= 52;
            linhaHora.setVisible(mostra);
            linhaHora.setManaged(mostra);
            boolean curto = getHeight() < 36;
            respiro.setManaged(!curto); // bloco curto: o título fica no meio do bloco
            getStyleClass().remove("curto");
            if (curto) getStyleClass().add("curto");
            boolean mostraPrep = !prep.getText().isEmpty() && getHeight() >= 60;
            prep.setVisible(mostraPrep);
            prep.setManaged(mostraPrep);
            boolean mostraLink = interativo && !link.getText().isEmpty() && getHeight() >= 60;
            link.setVisible(mostraLink);
            link.setManaged(mostraLink);
            boolean mostraFaltam = !faltam.getText().isEmpty() && getHeight() >= 72;
            faltam.setVisible(mostraFaltam);
            faltam.setManaged(mostraFaltam);
        }
    }

    // =====================================================================
    // Utilitários
    // =====================================================================

    private double colW() {
        return Math.max(0, (grade.getWidth() - GUTTER) / nDias());
    }

    /** 5 colunas (seg–sex) quando o fim de semana está escondido, senão 7 (dom–sáb). */
    private int nDias() {
        return config.esconderFimDeSemana() ? 5 : 7;
    }

    /** Coluna do dia na semana mostrada, ou -1 se ele não aparece. */
    private int colDe(LocalDate d) {
        int c = (int) ChronoUnit.DAYS.between(inicioSemana, d) - (config.esconderFimDeSemana() ? 1 : 0);
        return c >= 0 && c < nDias() ? c : -1;
    }

    private LocalDate diaDaCol(int c) {
        return inicioSemana.plusDays(c + (config.esconderFimDeSemana() ? 1 : 0));
    }

    /** Minuto do dia → y na grade (a grade começa em {@code inicioMin}). */
    private double yDe(double minuto) {
        return (minuto - inicioMin) / 60.0 * horaPx;
    }

    private double minDeY(double y) {
        return y / horaPx * 60 + inicioMin;
    }

    private double alturaGrade() {
        return (fimMin - inicioMin) / 60.0 * horaPx;
    }

    private static int agoraMin() {
        return LocalTime.now().toSecondOfDay() / 60;
    }

    private static String hhmm(int min) {
        return min >= DIA_MIN ? "24:00" : String.format("%02d:%02d", min / 60, min % 60);
    }

    /**
     * Recalcula a janela visível (Configurações + expansão temporária) e a altura de cada hora,
     * esticando a grade para preencher a área disponível.
     *
     * @return true se algo mudou
     */
    private boolean aplicarJanela() {
        int ini = config.horaInicio() * 60, fim = config.horaFim() * 60;
        if (expandidoInicio >= 0) {
            ini = Math.min(ini, expandidoInicio);
            fim = Math.max(fim, expandidoFim);
        }
        double vp = scroll.getViewportBounds() == null ? 0 : scroll.getViewportBounds().getHeight();
        double px = Math.max(HORA_PX_MIN, Math.floor(vp / ((fim - ini) / 60.0) * 100) / 100);
        boolean mudou = ini != inicioMin || fim != fimMin || Math.abs(px - horaPx) > 0.01;
        inicioMin = ini;
        fimMin = fim;
        horaPx = px;
        grade.setMinHeight(alturaGrade());
        grade.setPrefHeight(alturaGrade());
        boolean expandido = expandidoInicio >= 0;
        voltarHorario.setText("Mostrando " + hhmm(inicioMin) + "–" + hhmm(fimMin) + "  ·  voltar");
        voltarHorario.setVisible(expandido);
        voltarHorario.setManaged(expandido);
        return mudou;
    }

    /** Abre a grade temporariamente (até trocar de semana ou clicar em "voltar"). */
    private void expandirJanela(int ini, int fim) {
        expandidoInicio = Math.max(0, ini / 60 * 60);
        expandidoFim = Math.min(DIA_MIN, (fim + 59) / 60 * 60);
        aplicarJanela();
        redesenhar();
        posicionar(false, Set.of());
    }

    private void recolherJanela() {
        expandidoInicio = expandidoFim = -1;
        aplicarJanela();
        redesenhar();
        posicionar(false, Set.of());
    }

    private static Label marcador(Feather seta, String texto, String dica, Runnable aoClicar) {
        Label m = new Label(texto, Icones.de(seta));
        m.getStyleClass().add("marcador-fora");
        m.setAlignment(Pos.CENTER);
        m.setTextOverrun(OverrunStyle.ELLIPSIS);
        m.setTooltip(new Tooltip(dica));
        m.setOnMouseClicked(e -> aoClicar.run());
        return m;
    }

    private double xDoDia(int i) {
        return GUTTER + i * colW();
    }

    private double vvaluePara(double y) {
        double max = grade.getHeight() - scroll.getViewportBounds().getHeight();
        return max <= 0 ? 0 : limitarD(y / max, 0, 1);
    }

    /** Uma linha atravessa o título da esquerda para a direita; no fim, aplica o estilo "feito". */
    private void animarRisco(Pane dono, Label titulo, Runnable aoFim) {
        Line risco = new Line();
        risco.getStyleClass().add("risco");
        risco.setManaged(false);
        risco.setMouseTransparent(true);
        risco.setVisible(false);
        dono.getChildren().add(risco);
        javafx.application.Platform.runLater(() -> {
            if (titulo.getScene() == null) {
                dono.getChildren().remove(risco);
                aoFim.run();
                return;
            }
            Bounds b = dono.sceneToLocal(titulo.localToScene(titulo.getBoundsInLocal()));
            Text medida = new Text(titulo.getText());
            medida.setFont(titulo.getFont());
            double largura = Math.min(medida.getLayoutBounds().getWidth(), b.getWidth());
            double y = b.getMinY() + b.getHeight() / 2;
            risco.setStartX(b.getMinX());
            risco.setEndX(b.getMinX());
            risco.setStartY(y);
            risco.setEndY(y);
            risco.setVisible(true);
            animar(380, () -> {
                dono.getChildren().remove(risco);
                aoFim.run();
            }, kv(risco.endXProperty(), b.getMinX() + largura));
        });
    }

    private Window janela() {
        return dono;
    }

    /** "13 – 19 de dezembro" ou "27 de dezembro – 2 de janeiro" (só os dias que aparecem). */
    private String formatarTitulo() {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d 'de' MMMM", PT);
        LocalDate ini = diaDaCol(0), fim = diaDaCol(nDias() - 1);
        return (ini.getMonth() == fim.getMonth() ? String.valueOf(ini.getDayOfMonth()) : ini.format(f))
                + " – " + fim.format(f);
    }

    private static String descreverQuando(LocalDate d, LocalTime t, int dur) {
        String dia = d.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PT));
        return capitalizar(dia) + "  •  " + t.format(HH_MM) + " – " + t.plusMinutes(dur).format(HH_MM);
    }

    private static String capitalizar(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static LocalDate inicioDaSemana(LocalDate d) {
        return d.minusDays(d.getDayOfWeek().getValue() % 7); // semana começa no domingo
    }

    private static int arredondar(double minutos) {
        return (int) Math.round(minutos / SNAP) * SNAP;
    }

    private static int limitar(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double limitarD(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static KeyValue kv(WritableValue<Number> alvo, double valor) {
        return new KeyValue(alvo, valor, SUAVE);
    }

    private static Timeline animar(double ms, Runnable fim, KeyValue... valores) {
        Timeline t = new Timeline(new KeyFrame(Duration.millis(ms), valores));
        if (fim != null) t.setOnFinished(e -> fim.run());
        t.play();
        return t;
    }
}

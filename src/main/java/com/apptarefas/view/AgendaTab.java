package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.TipoTarefa;
import com.apptarefas.service.ConfiguracaoService;
import com.apptarefas.service.EstatisticasService;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.SessaoService;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.value.ObservableIntegerValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Tela inicial: as tarefas do dia em linhas, o que está sem horário e os próximos prazos; à direita,
 * o mês, o progresso e as matérias. "Semana" mostra a grade ({@link CalendarioTab}), que também
 * cuida de criar, editar e do menu de cada tarefa.
 */
public class AgendaTab {

    /** Abaixo disso (janela de ~1100px menos a barra lateral) a coluna da direita some. */
    private static final double LARGURA_COM_COLUNA = 880;
    /** Abaixo disso os espaços laterais diminuem para sobrar lugar para os títulos. */
    private static final double LARGURA_FOLGADA = 1160;
    private static final Locale PT = Locale.of("pt", "BR");
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] DIAS = {"D", "S", "T", "Q", "Q", "S", "S"};

    private final LembreteService lembretes;
    private final SessaoService sessoes;
    private final ObservableIntegerValue streakKaizen;
    private final ConfiguracaoService config;
    private final CalendarioTab semana;
    private final Consumer<Lembrete> aoComecar;
    private final EstatisticasService est = new EstatisticasService();

    private final VBox raiz = new VBox(32);
    private final StackPane cabecalho = new StackPane();
    private final StackPane corpo = new StackPane();
    private final ToggleButton visaoLista = new ToggleButton("Lista");
    private final ToggleButton visaoSemana = new ToggleButton("Semana");

    private final Label data = new Label();
    private final Label resumo = new Label();
    private final VBox textos = new VBox(4, data, resumo);
    private final VBox secoes = new VBox(40);
    private final HBox lista = new HBox();

    private final Label mesTitulo = new Label();
    private final GridPane mesGrade = new GridPane();
    private final Label foco = valor();
    private final Region focoBarra = new Region();
    private final StackPane focoTrilha = new StackPane(focoBarra);
    private final Label kaizen = valor();
    private final Label concluidas = valor();
    private final VBox legenda = new VBox(8);
    private final VBox blocoLegenda = new VBox(legenda);
    private YearMonth mes = YearMonth.now();
    private LocalDate hoje = LocalDate.now();

    /**
     * @param semana    visão da semana (grade), de onde vêm também criar, editar e o menu da tarefa
     * @param aoComecar botão de play de uma tarefa de estudo: inicia o foco nela direto
     */
    public AgendaTab(LembreteService lembretes, SessaoService sessoes, ObservableIntegerValue streakKaizen,
                     ConfiguracaoService config, CalendarioTab semana, Consumer<Lembrete> aoComecar) {
        this.lembretes = lembretes;
        this.sessoes = sessoes;
        this.streakKaizen = streakKaizen;
        this.config = config;
        this.semana = semana;
        this.aoComecar = aoComecar;

        data.getStyleClass().add("titulo-pagina");
        resumo.getStyleClass().add("resumo-pagina");
        resumo.setWrapText(true);
        textos.setMinWidth(0);
        secoes.getStyleClass().add("secoes");

        cabecalho.setAlignment(Pos.CENTER_LEFT);
        cabecalho.setMinWidth(0);
        HBox.setHgrow(cabecalho, Priority.ALWAYS);
        Button nova = new Button("Nova tarefa", new FontIcon(Feather.PLUS));
        nova.getStyleClass().addAll("accent", "botao-topo");
        nova.setTooltip(new Tooltip("Criador rápido (Ctrl+N)"));
        nova.setMinWidth(Region.USE_PREF_SIZE);
        nova.setOnAction(e -> semana.abrirCriadorRapido());
        HBox topo = new HBox(12, cabecalho, seletorDeVisao(), nova);
        topo.setAlignment(Pos.CENTER_LEFT);
        topo.setMinHeight(Region.USE_PREF_SIZE); // o resumo pode ocupar duas linhas

        VBox.setVgrow(corpo, Priority.ALWAYS);
        raiz.getStyleClass().add("pagina");
        raiz.getChildren().addAll(topo, corpo);
        montarLista();

        semana.aoAtualizar(this::atualizar);
        atualizar();
        mostrarVisao(visaoLista);

        // virou o dia com o app aberto: refaz "hoje", "amanhã" e o mês
        Timeline relogio = new Timeline(new KeyFrame(Duration.seconds(30), e -> {
            if (!hoje.equals(LocalDate.now())) atualizar();
        }));
        relogio.setCycleCount(Animation.INDEFINITE);
        relogio.play();
    }

    public Node getContent() {
        return raiz;
    }

    // =====================================================================
    // Montagem
    // =====================================================================

    private Node seletorDeVisao() {
        ToggleGroup grupo = new ToggleGroup();
        for (ToggleButton b : List.of(visaoLista, visaoSemana)) {
            b.getStyleClass().add("visao");
            b.setToggleGroup(grupo);
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setOnAction(e -> mostrarVisao(b));
        }
        visaoLista.getStyleClass().add("primeira");
        visaoSemana.getStyleClass().add("ultima");
        HBox h = new HBox(visaoLista, visaoSemana);
        h.getStyleClass().add("visoes");
        h.setMaxHeight(Region.USE_PREF_SIZE);
        h.setMinWidth(Region.USE_PREF_SIZE);
        return h;
    }

    private void mostrarVisao(ToggleButton visao) {
        visao.setSelected(true); // sempre uma marcada
        boolean grade = visao == visaoSemana;
        cabecalho.getChildren().setAll(grade ? semana.getCabecalhoSemana() : textos);
        corpo.getChildren().setAll(grade ? semana.getContent() : lista);
    }

    private void montarLista() {
        ScrollPane principal = rolagem(secoes);
        HBox.setHgrow(principal, Priority.ALWAYS);

        VBox coluna = new VBox(miniCalendario(), separado(progresso()), blocoLegenda);
        blocoLegenda.getStyleClass().add("coluna-bloco");
        legenda.setFillWidth(true);
        ScrollPane direita = rolagem(coluna);
        direita.setMinWidth(300);
        direita.setPrefWidth(300);
        direita.setMaxWidth(300);
        HBox moldura = new HBox(direita);
        moldura.getStyleClass().add("coluna-direita");

        lista.getChildren().addAll(principal, moldura);
        raiz.widthProperty().addListener((o, a, w) -> {
            boolean cabe = w.doubleValue() >= LARGURA_COM_COLUNA;
            moldura.setVisible(cabe);
            moldura.setManaged(cabe);
            raiz.getStyleClass().removeAll("estreita", "compacta");
            if (!cabe) raiz.getStyleClass().add("estreita");
            else if (w.doubleValue() < LARGURA_FOLGADA) raiz.getStyleClass().add("compacta");
        });
    }

    private static ScrollPane rolagem(Region conteudo) {
        ScrollPane s = new ScrollPane(conteudo);
        s.setFitToWidth(true);
        s.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        s.getStyleClass().add("lateral-scroll");
        return s;
    }

    private Node miniCalendario() {
        mesTitulo.getStyleClass().add("mes-titulo");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Button expandir = botaoIcone(Feather.MAXIMIZE_2, "Ver a semana");
        expandir.setOnAction(e -> mostrarVisao(visaoSemana));
        Button anterior = botaoIcone(Feather.CHEVRON_LEFT, "Mês anterior");
        anterior.setOnAction(e -> irParaMes(mes.minusMonths(1)));
        Button proximo = botaoIcone(Feather.CHEVRON_RIGHT, "Próximo mês");
        proximo.setOnAction(e -> irParaMes(mes.plusMonths(1)));
        HBox topo = new HBox(4, mesTitulo, espaco, expandir, anterior, proximo);
        topo.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < 7; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(100 / 7.0);
            mesGrade.getColumnConstraints().add(c);
        }
        VBox v = new VBox(16, topo, mesGrade);
        v.getStyleClass().add("coluna-primeiro");
        return v;
    }

    private static Button botaoIcone(Feather icone, String dica) {
        Button b = new Button(null, new FontIcon(icone));
        b.getStyleClass().addAll("flat", "botao-icone");
        b.setTooltip(new Tooltip(dica));
        b.setAccessibleText(dica);
        return b;
    }

    private void irParaMes(YearMonth novo) {
        mes = novo;
        desenharMes();
    }

    private VBox progresso() {
        focoTrilha.getStyleClass().addAll("barra-trilha", "barra-fina");
        focoTrilha.setAlignment(Pos.CENTER_LEFT);
        focoBarra.getStyleClass().add("barra-preenchida");
        focoBarra.setMaxWidth(Region.USE_PREF_SIZE);
        VBox blocoFoco = new VBox(12, linha("Foco hoje", foco), focoTrilha);
        Tooltip.install(blocoFoco, new Tooltip("Minutos das sessões de foco de hoje e a meta das Configurações"));
        return new VBox(14, blocoFoco, linha("Sequência Kaizen", kaizen), linha("Concluídas na semana", concluidas));
    }

    private static VBox separado(VBox bloco) {
        bloco.getStyleClass().add("coluna-bloco");
        return bloco;
    }

    private static Label valor() {
        Label l = new Label();
        l.getStyleClass().add("coluna-valor");
        return l;
    }

    private static HBox linha(String rotulo, Label valor) {
        Label r = new Label(rotulo);
        r.getStyleClass().add("coluna-rotulo");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        return new HBox(r, espaco, valor);
    }

    // =====================================================================
    // Dados
    // =====================================================================

    private void atualizar() {
        LocalDate agora = LocalDate.now();
        if (!agora.equals(hoje)) {
            if (mes.equals(YearMonth.from(hoje))) mes = YearMonth.from(agora);
            hoje = agora;
        }
        List<Lembrete> deHoje = lembretes.agendados().stream()
                .filter(l -> l.getDia().equals(hoje))
                .sorted(Comparator.comparing(Lembrete::getInicio))
                .toList();
        // as concluídas sem horário só ficam na lista no dia em que foram concluídas
        List<Lembrete> semHorario = lembretes.semHorario().stream()
                .filter(l -> !l.isFeito()
                        || l.getConcluidaEm() != null && l.getConcluidaEm().toLocalDate().equals(hoje))
                .toList();
        List<Lembrete> prazos = lembretes.agendados().stream()
                .filter(l -> l.getTipo().geraPreparacao() && !l.isFeito() && l.getDia().isAfter(hoje))
                .sorted(Comparator.comparing(Lembrete::getInicioDataHora))
                .toList();

        data.setText(porExtenso(hoje));
        resumo.setText(textoResumo(deHoje, prazos));

        secoes.getChildren().setAll(secao("HOJE", deHoje.isEmpty()
                ? List.of(vazio()) : deHoje.stream().map(this::linhaTarefa).toList()));
        if (!semHorario.isEmpty()) {
            secoes.getChildren().add(secao("SEM HORÁRIO", semHorario.stream().map(this::linhaTarefa).toList()));
        }
        if (!prazos.isEmpty()) {
            secoes.getChildren().add(secao("PRÓXIMOS PRAZOS", prazos.stream().map(this::linhaPrazo).toList()));
        }

        desenharMes();
        int meta = config.metaDiariaMinutos();
        int focado = sessoes.minutosDoDia(hoje);
        foco.setText(focado + " / " + meta + " min");
        focoBarra.prefWidthProperty().bind(focoTrilha.widthProperty().multiply(Math.min(1, (double) focado / meta)));
        int dias = streakKaizen.get();
        kaizen.setText(dias + (dias == 1 ? " dia" : " dias"));
        concluidas.setText(String.valueOf(
                est.resumo(sessoes.todas(), lembretes.todas(), hoje).concluidasSemana()));
        desenharLegenda();
    }

    /** "3 tarefas hoje · Apresentação de Seminário amanhã · 50 min planejados". */
    private String textoResumo(List<Lembrete> deHoje, List<Lembrete> prazos) {
        List<String> partes = new ArrayList<>();
        partes.add(deHoje.isEmpty() ? "Nenhuma tarefa hoje"
                : deHoje.size() + (deHoje.size() == 1 ? " tarefa hoje" : " tarefas hoje"));
        if (!prazos.isEmpty()) {
            Lembrete p = prazos.get(0);
            long dias = ChronoUnit.DAYS.between(hoje, p.getDia());
            partes.add(Textos.titulo(p) + (dias == 1 ? " amanhã" : " em " + dias + " dias"));
        }
        // mesma conta do "planejadas hoje" da semana: a prova é o evento, não estudo
        int planejado = deHoje.stream().filter(l -> l.getTipo() != TipoTarefa.PROVA)
                .mapToInt(Lembrete::getDuracao).sum();
        if (planejado > 0) partes.add(duracao(planejado) + " planejados");
        return String.join(" · ", partes);
    }

    private static VBox secao(String titulo, List<? extends Node> linhas) {
        Label t = new Label(titulo);
        t.getStyleClass().add("rotulo-secao");
        VBox v = new VBox(t);
        v.getChildren().addAll(linhas);
        return v;
    }

    private static Label vazio() {
        Label l = new Label("Nenhuma tarefa agendada para hoje");
        l.getStyleClass().add("secao-vazia");
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    private HBox linhaTarefa(Lembrete l) {
        CheckBox feito = new CheckBox();
        feito.setSelected(l.isFeito());
        feito.setAccessibleText("Concluir " + Textos.titulo(l));
        feito.setOnAction(e -> lembretes.marcarFeito(l, feito.isSelected(), LocalDateTime.now()));

        Label hora = coluna(l.isAgendado() ? l.getInicio().format(HH_MM) + "–"
                + l.getInicio().plusMinutes(l.getDuracao()).format(HH_MM) : duracao(l.getDuracao()), 96, Pos.CENTER_LEFT);
        hora.getStyleClass().add("linha-hora-texto");
        Label materia = new Label(l.getMateria() == null ? "" : l.getMateria());
        materia.getStyleClass().add("linha-detalhe");
        materia.setMinWidth(0);
        materia.setMaxWidth(180);
        Label tecnica = coluna(l.getTecnica() == null ? "" : l.getTecnica().getNome(), 72, Pos.CENTER_RIGHT);

        StackPane acao = new StackPane();
        acao.setMinWidth(36);
        // mesma regra do "Começar" da grade: só tarefas de estudo ainda abertas
        if (l.getTipo() == TipoTarefa.ESTUDO && !l.isFeito()) {
            Button play = botaoIcone(Feather.PLAY, "Começar foco nesta tarefa");
            play.getStyleClass().add("linha-play");
            play.setOnAction(e -> aoComecar.accept(l));
            acao.getChildren().add(play);
        }

        HBox h = linhaBase(l, 60, feito, hora, titulo(l), materia, tecnica, acao);
        if (l.isFeito()) h.getStyleClass().add("feito");
        return h;
    }

    private HBox linhaPrazo(Lembrete l) {
        Label dia = coluna(diaCurto(l.getDia()), 96, Pos.CENTER_LEFT);
        LembreteService.ProgressoPreparo p = lembretes.progressoPreparo(l);
        Label preparo = coluna(p.total() == 0 ? "sem preparação" : p.feitas() + " de " + p.total()
                + (p.total() == 1 ? " preparação" : " preparações"), 144, Pos.CENTER_RIGHT);
        long dias = ChronoUnit.DAYS.between(hoje, l.getDia());
        Label falta = coluna(dias == 1 ? "amanhã" : dias + " dias", 80, Pos.CENTER_RIGHT);
        falta.getStyleClass().add("prazo-falta");
        if (dias <= 1) falta.getStyleClass().add("urgente");
        return linhaBase(l, 56, dia, titulo(l), preparo, falta);
    }

    /** Barrinha de 3px + colunas + separador; clique edita, botão direito abre o menu da tarefa. */
    private HBox linhaBase(Lembrete l, double altura, Node... colunas) {
        Region barra = new Region();
        barra.getStyleClass().add("linha-barra");
        barra.setStyle("-fx-background-color: " + Tema.corDe(l) + ";");
        HBox h = new HBox(16, barra);
        h.getChildren().addAll(colunas);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("linha-tarefa");
        h.setMinHeight(altura + 1);
        h.setPrefHeight(altura + 1);
        h.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.isStillSincePress()) semana.editar(l);
        });
        h.setOnContextMenuRequested(e -> semana.menuDaTarefa(l).show(h, e.getScreenX(), e.getScreenY()));
        return h;
    }

    private static Label titulo(Lembrete l) {
        Label t = new Label(Textos.titulo(l));
        t.getStyleClass().add("linha-titulo");
        t.setTooltip(new Tooltip(t.getText())); // o título pode estar cortado
        t.setMinWidth(0);
        t.setPrefWidth(0);
        t.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(t, Priority.ALWAYS);
        return t;
    }

    private static Label coluna(String texto, double largura, Pos alinhamento) {
        Label c = new Label(texto == null ? "" : texto);
        c.getStyleClass().add("linha-detalhe");
        c.setAlignment(alinhamento);
        c.setMinWidth(largura);
        c.setPrefWidth(largura);
        c.setMaxWidth(largura);
        return c;
    }

    private void desenharMes() {
        mesTitulo.setText(maiuscula(mes.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, PT)) + " " + mes.getYear());
        Map<LocalDate, Lembrete> primeira = new HashMap<>();
        lembretes.agendados().stream()
                .filter(l -> YearMonth.from(l.getDia()).equals(mes))
                .sorted(Comparator.comparing(Lembrete::isFeito).thenComparing(Lembrete::getInicioDataHora))
                .forEach(l -> primeira.putIfAbsent(l.getDia(), l));

        mesGrade.getChildren().clear();
        for (int i = 0; i < 7; i++) {
            Label d = new Label(DIAS[i]);
            d.getStyleClass().add("mes-semana");
            mesGrade.add(centro(d), i, 0);
        }
        int desloca = mes.atDay(1).getDayOfWeek().getValue() % 7; // a semana começa no domingo
        for (int n = 1; n <= mes.lengthOfMonth(); n++) {
            LocalDate dia = mes.atDay(n);
            Label numero = new Label(String.valueOf(n));
            numero.getStyleClass().add("mes-dia");
            if (dia.equals(hoje)) numero.getStyleClass().add("hoje");
            Region ponto = new Region();
            ponto.getStyleClass().add("mes-ponto");
            Lembrete l = primeira.get(dia);
            if (l != null) ponto.setStyle("-fx-background-color: " + Tema.corDe(l) + ";");
            VBox celula = new VBox(2, numero, ponto);
            celula.setAlignment(Pos.TOP_CENTER);
            celula.setMinHeight(38);
            int pos = desloca + n - 1;
            mesGrade.add(celula, pos % 7, 1 + pos / 7);
        }
    }

    private static StackPane centro(Node n) {
        StackPane s = new StackPane(n);
        s.setMinHeight(28);
        return s;
    }

    /** As matérias não têm cor própria: usa a cor que mais aparece nas tarefas de cada uma. */
    private void desenharLegenda() {
        Map<String, Map<String, Integer>> cores = new LinkedHashMap<>();
        for (Lembrete l : lembretes.todas()) {
            if (l.getMateria() == null || l.getMateria().isBlank()) continue;
            cores.computeIfAbsent(l.getMateria().trim(), m -> new LinkedHashMap<>())
                    .merge(Tema.corDe(l), 1, Integer::sum);
        }
        legenda.getChildren().clear();
        cores.entrySet().stream().sorted(Map.Entry.comparingByKey(java.text.Collator.getInstance(PT))).forEach(e -> {
            String cor = e.getValue().entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
            Region quadrado = new Region();
            quadrado.getStyleClass().add("legenda-quadrado");
            quadrado.setStyle("-fx-background-color: " + cor + ";");
            Label nome = new Label(e.getKey());
            nome.getStyleClass().add("legenda-materia");
            HBox item = new HBox(10, quadrado, nome);
            item.setAlignment(Pos.CENTER_LEFT);
            legenda.getChildren().add(item);
        });
        blocoLegenda.setVisible(!cores.isEmpty());
        blocoLegenda.setManaged(!cores.isEmpty());
    }

    // =====================================================================
    // Textos
    // =====================================================================

    /** "Quinta, 17 de dezembro". */
    private static String porExtenso(LocalDate d) {
        return maiuscula(d.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PT)).replace("-feira", ""));
    }

    /** "Sex, 18"; fora do mês atual, "Seg, 4 jan". */
    private String diaCurto(LocalDate d) {
        String s = maiuscula(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, PT).replace(".", ""))
                + ", " + d.getDayOfMonth();
        return YearMonth.from(d).equals(YearMonth.from(hoje)) ? s
                : s + " " + d.getMonth().getDisplayName(TextStyle.SHORT, PT).replace(".", "");
    }

    private static String duracao(int min) {
        if (min < 60) return min + " min";
        return (min / 60) + "h" + (min % 60 == 0 ? "" : String.format("%02d", min % 60));
    }

    private static String maiuscula(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}

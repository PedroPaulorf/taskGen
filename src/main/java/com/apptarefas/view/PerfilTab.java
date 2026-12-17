package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.service.ConfiguracaoService;
import com.apptarefas.service.EstatisticasService;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.SessaoService;
import com.apptarefas.service.SomService;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Line;
import javafx.util.StringConverter;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Perfil: nome, números de estudo, gráfico dos últimos 14 dias, histórico de concluídas
 * (com reabrir) e Configurações. Os cálculos ficam no {@link EstatisticasService}.
 */
public class PerfilTab {

    private static final Locale PT = Locale.of("pt", "BR");
    private static final int POR_PAGINA = 20;
    private static final int DIAS_GRAFICO = 14;
    private static final String TODAS = "Todas as matérias";

    private final LembreteService lembretes;
    private final SessaoService sessoes;
    private final ConfiguracaoService config;
    private final EstatisticasService est = new EstatisticasService();

    private final ScrollPane raiz;
    private final Label avatar = new Label();
    private final Label nome = new Label();
    private final HBox linhaNome = new HBox(8);
    private final Label desde = new Label();
    private final HBox numeros = new HBox(16);
    private final VBox destaques = new VBox();
    private final VBox secaoDestaques = new VBox(titulo("DESTAQUES"), destaques);
    private final Grafico grafico = new Grafico();
    private final Label graficoLegenda = new Label();
    private final VBox historico = new VBox();
    private final ComboBox<String> filtroMateria = new ComboBox<>();
    private final TextField busca = new TextField();
    private int mostrando = POR_PAGINA;
    private boolean montandoFiltro;

    // configurações
    private final TextField campoNome = new TextField();
    private final ComboBox<Integer> horaInicio = new ComboBox<>();
    private final ComboBox<Integer> horaFim = new ComboBox<>();
    private final Spinner<Integer> meta = new Spinner<>();
    private Node configuracoes;
    private final CheckBox fimDeSemana = new CheckBox();
    private final CheckBox somLigado = new CheckBox();
    private final SomService som;
    private final ToggleGroup tema = new ToggleGroup();
    private final ToggleButton temaClaro = new ToggleButton("Claro");
    private final ToggleButton temaEscuro = new ToggleButton("Escuro");
    private final Label erroHorario = new Label();
    private boolean carregandoConfig;

    public PerfilTab(LembreteService lembretes, SessaoService sessoes, ConfiguracaoService config, SomService som) {
        this.som = som;
        this.lembretes = lembretes;
        this.sessoes = sessoes;
        this.config = config;

        configuracoes = secaoConfig();
        VBox esquerda = new VBox(40, secaoGrafico(), secaoHistorico());
        secaoDestaques.getStyleClass().add("perfil-destaques");
        VBox direita = new VBox(40, configuracoes, secaoDestaques);
        direita.getStyleClass().add("perfil-direita");
        Pane colunas = new Colunas(esquerda, direita);
        VBox cabecalho = new VBox(32, cabecalho(), numeros);
        numeros.getStyleClass().add("perfil-numeros");
        VBox centro = new VBox(32, cabecalho, colunas);
        centro.getStyleClass().addAll("pagina", "perfil");
        raiz = new ScrollPane(centro);
        raiz.setFitToWidth(true);
        raiz.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        raiz.getStyleClass().add("perfil-scroll");

        lembretes.aoMudar(this::atualizar);
        sessoes.aoMudar(this::atualizar);
        config.aoMudar(() -> {
            carregarConfig();
            atualizar();
        });
        // ao abrir a tela: o som também muda no sino do Timer
        raiz.sceneProperty().addListener((o, a, cena) -> {
            if (cena != null) somLigado.setSelected(som.ligado());
        });
        carregarConfig();
        atualizar();
    }

    public Node getContent() {
        return raiz;
    }

    /** Avatar da barra lateral: abre no começo. */
    public void irParaTopo() {
        rolarAte(0);
    }

    /** "Configurações" da barra lateral: abre já nessa seção. */
    public void irParaConfiguracoes() {
        rolarAte(-1);
    }

    /** Espera o layout (a aba acabou de entrar na tela) e rola; y negativo = Configurações. */
    private void rolarAte(double y) {
        javafx.application.Platform.runLater(() -> {
            if (raiz.getScene() == null) return;
            raiz.getScene().getRoot().applyCss();
            raiz.getScene().getRoot().layout();
            raiz.getScene().getRoot().layout(); // a altura depende da largura: só fecha na segunda passada
            Node conteudo = raiz.getContent();
            double alvo = y >= 0 ? y : conteudo.sceneToLocal(configuracoes.localToScene(0, 0)).getY() - 24;
            double max = conteudo.getLayoutBounds().getHeight() - raiz.getViewportBounds().getHeight();
            raiz.setVvalue(max <= 0 ? 0 : Math.min(1, alvo / max));
        });
    }

    // =====================================================================
    // Montagem
    // =====================================================================

    private Node cabecalho() {
        avatar.getStyleClass().addAll("avatar", "avatar-grande");
        avatar.setAlignment(Pos.CENTER);
        nome.getStyleClass().add("perfil-nome");
        Button lapis = new Button(null, new FontIcon(Feather.EDIT_2));
        lapis.getStyleClass().addAll("flat", "botao-icone");
        lapis.setTooltip(new Tooltip("Mudar seu nome"));
        lapis.setOnAction(e -> editarNome());
        linhaNome.getChildren().setAll(nome, lapis);
        linhaNome.setAlignment(Pos.CENTER_LEFT);
        desde.getStyleClass().add("texto-secundario");
        VBox textos = new VBox(4, linhaNome, desde);
        textos.setAlignment(Pos.CENTER_LEFT);
        HBox h = new HBox(20, avatar, textos);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    /** Troca o nome por um campo de texto; Enter salva, Esc cancela. */
    private void editarNome() {
        TextField campo = new TextField(config.nome());
        campo.getStyleClass().add("perfil-nome-campo");
        campo.setPrefColumnCount(14);
        Runnable fechar = () -> linhaNome.getChildren().set(0, nome);
        campo.setOnAction(e -> {
            config.definirNome(campo.getText());
            fechar.run();
        });
        campo.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) fechar.run();
        });
        campo.focusedProperty().addListener((o, a, focado) -> {
            if (!focado && linhaNome.getChildren().contains(campo)) {
                config.definirNome(campo.getText());
                fechar.run();
            }
        });
        linhaNome.getChildren().set(0, campo);
        campo.requestFocus();
        campo.selectAll();
    }

    private Node secaoGrafico() {
        graficoLegenda.getStyleClass().add("texto-secundario");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox topo = new HBox(titulo("ÚLTIMOS 14 DIAS"), espaco, graficoLegenda);
        topo.setAlignment(Pos.BASELINE_LEFT);
        grafico.setPrefHeight(180);
        grafico.setMinHeight(180);
        return new VBox(8, topo, grafico);
    }

    private Node secaoHistorico() {
        filtroMateria.setOnAction(e -> {
            if (montandoFiltro) return;
            mostrando = POR_PAGINA;
            atualizarHistorico();
        });
        busca.setPromptText("Buscar…");
        busca.setPrefColumnCount(9);
        filtroMateria.setMinWidth(0);
        filtroMateria.getStyleClass().add("campo-filtro");
        busca.getStyleClass().add("campo-filtro");
        busca.textProperty().addListener(o -> {
            mostrando = POR_PAGINA;
            atualizarHistorico();
        });
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label titulo = titulo("TAREFAS CONCLUÍDAS");
        titulo.setMinWidth(Region.USE_PREF_SIZE);
        HBox topo = new HBox(8, titulo, espaco, filtroMateria, busca);
        topo.setAlignment(Pos.CENTER_LEFT);
        return new VBox(topo, historico);
    }

    private Node secaoConfig() {
        campoNome.setPromptText("Seu nome");
        campoNome.setPrefWidth(182);
        campoNome.setMaxWidth(182);
        campoNome.setOnAction(e -> config.definirNome(campoNome.getText()));
        campoNome.focusedProperty().addListener((o, a, focado) -> {
            if (!focado && !Objects.equals(campoNome.getText().trim(), config.nome())) {
                config.definirNome(campoNome.getText());
            }
        });

        StringConverter<Integer> hora = new StringConverter<>() {
            @Override public String toString(Integer h) { return h == null ? "" : String.format("%02d:00", h); }
            @Override public Integer fromString(String s) { return Integer.valueOf(s.substring(0, 2)); }
        };
        List<Integer> inicios = new ArrayList<>(), fins = new ArrayList<>();
        for (int h = 0; h <= 23; h++) inicios.add(h);
        for (int h = 1; h <= 24; h++) fins.add(h);
        horaInicio.setItems(FXCollections.observableArrayList(inicios));
        horaFim.setItems(FXCollections.observableArrayList(fins));
        horaInicio.setConverter(hora);
        horaFim.setConverter(hora);
        horaInicio.getStyleClass().add("campo-horario");
        horaFim.getStyleClass().add("campo-horario");
        horaInicio.setVisibleRowCount(8);
        horaFim.setVisibleRowCount(8);
        horaInicio.setOnAction(e -> salvarHorario());
        horaFim.setOnAction(e -> salvarHorario());
        erroHorario.getStyleClass().add("texto-alerta-pequeno");
        erroHorario.setManaged(false);
        Label ate = new Label("até");
        ate.setMinWidth(Region.USE_PREF_SIZE);
        horaInicio.setMinWidth(Region.USE_PREF_SIZE);
        horaFim.setMinWidth(Region.USE_PREF_SIZE);
        HBox horario = new HBox(6, horaInicio, ate, horaFim);
        erroHorario.setWrapText(true);

        meta.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(15, 720, 120, 15));
        meta.setEditable(true);
        meta.setPrefWidth(96);
        meta.valueProperty().addListener((o, a, v) -> {
            if (!carregandoConfig && v != null) config.definirMetaDiaria(v);
        });
        HBox linhaMeta = new HBox(8, meta, new Label("min"));

        fimDeSemana.setOnAction(e -> config.definirEsconderFimDeSemana(fimDeSemana.isSelected()));

        somLigado.setOnAction(e -> som.definirLigado(somLigado.isSelected()));

        for (ToggleButton b : List.of(temaClaro, temaEscuro)) {
            b.setToggleGroup(tema);
            b.getStyleClass().add("visao");
            b.setOnAction(e -> {
                b.setSelected(true); // sempre um marcado
                if (config.temaEscuro() != (b == temaEscuro)) config.definirTemaEscuro(b == temaEscuro);
            });
        }
        temaClaro.getStyleClass().add("primeira");
        temaEscuro.getStyleClass().add("ultima");
        HBox linhaTema = new HBox(temaClaro, temaEscuro);
        linhaTema.getStyleClass().add("visoes");
        linhaTema.setMaxHeight(Region.USE_PREF_SIZE);

        return new VBox(titulo("CONFIGURAÇÕES"),
                linhaConfig("Tema", linhaTema),
                linhaConfig("Nome", campoNome),
                linhaConfig("Horário do calendário", horario), erroHorario,
                linhaConfig("Meta diária", linhaMeta),
                linhaConfig("Esconder fim de semana", fimDeSemana),
                linhaConfig("Som ao fim do timer", somLigado));
    }

    private static Label titulo(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("rotulo-secao");
        return l;
    }

    /** Linha com o nome à esquerda e o campo (ou valor) à direita. */
    private static HBox linhaConfig(String rotulo, Node campo) {
        Label l = new Label(rotulo);
        l.setMinWidth(Region.USE_PREF_SIZE);
        l.setLabelFor(campo);
        if (campo instanceof CheckBox c) c.setAccessibleText(rotulo);
        if (campo instanceof HBox h) h.setAlignment(Pos.CENTER_RIGHT);
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox linha = new HBox(8, l, espaco, campo);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().add("config-linha");
        return linha;
    }

    private void carregarConfig() {
        carregandoConfig = true;
        if (!campoNome.isFocused()) campoNome.setText(config.nome());
        horaInicio.setValue(config.horaInicio());
        horaFim.setValue(config.horaFim());
        meta.getValueFactory().setValue(config.metaDiariaMinutos());
        fimDeSemana.setSelected(config.esconderFimDeSemana());
        somLigado.setSelected(som.ligado());
        (config.temaEscuro() ? temaEscuro : temaClaro).setSelected(true);
        carregandoConfig = false;
    }

    private void salvarHorario() {
        if (carregandoConfig || horaInicio.getValue() == null || horaFim.getValue() == null) return;
        if (horaInicio.getValue() == config.horaInicio() && horaFim.getValue() == config.horaFim()) {
            mostrarErro(null);
            return;
        }
        String erro = config.definirHorario(horaInicio.getValue(), horaFim.getValue());
        mostrarErro(erro);
    }

    private void mostrarErro(String erro) {
        erroHorario.setText(erro == null ? "" : erro);
        erroHorario.setManaged(erro != null);
        erroHorario.setVisible(erro != null);
    }

    // =====================================================================
    // Dados
    // =====================================================================

    /** Recalcula tudo mantendo a posição da rolagem (reabrir uma tarefa não pula para o topo). */
    private void atualizar() {
        double rolagem = raiz == null ? 0 : raiz.getVvalue();
        montar();
        if (raiz != null) {
            raiz.layout();
            raiz.setVvalue(rolagem);
            javafx.application.Platform.runLater(() -> raiz.setVvalue(rolagem));
        }
    }

    private void montar() {
        LocalDate hoje = LocalDate.now();
        List<Lembrete> tarefas = lembretes.todas();
        EstatisticasService.Resumo r = est.resumo(sessoes.todas(), tarefas, hoje);

        String n = config.nome();
        nome.setText(n.isEmpty() ? "Seu nome" : n);
        avatar.setText(inicial(n));
        desde.setText((r.estudandoDesde() == null ? "Nenhuma sessão de foco ainda"
                : "Estudando desde " + r.estudandoDesde().format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PT)))
                + " · versão " + com.apptarefas.Versao.atual());

        numeros.getChildren().setAll(
                numero("Horas focadas", duracao(r.minutosTotais()), duracao(r.minutosSemana()) + " nesta semana"),
                numero("Média por dia", duracao(r.mediaPorDiaMin()), dias(r.diasEstudados(), " estudado")),
                numero("Tarefas concluídas", String.valueOf(r.concluidasTotal()), r.concluidasSemana() + " nesta semana"),
                numero("Sequência", dias(r.sequenciaAtual(), ""), "melhor: " + dias(r.melhorSequencia(), "")));

        destaques.getChildren().clear();
        if (r.tecnicaMaisUsada() != null) destaque("Técnica favorita", r.tecnicaMaisUsada().getNome());
        if (r.materiaMaisEstudada() != null) destaque("Matéria mais estudada", r.materiaMaisEstudada());
        if (r.melhorDiaSemana() != null) destaque("Melhor dia", nomeDia(r.melhorDiaSemana()));
        if (r.horaMaisFoco() != null) destaque("Horário de mais foco",
                String.format("%02d:00–%02d:00", r.horaMaisFoco(), (r.horaMaisFoco() + 1) % 24));
        secaoDestaques.setVisible(!destaques.getChildren().isEmpty());
        secaoDestaques.setManaged(secaoDestaques.isVisible());

        int m = config.metaDiariaMinutos();
        grafico.mostrar(est.minutosPorDia(sessoes.todas(), hoje, DIAS_GRAFICO), m, hoje);
        graficoLegenda.setText("meta " + m + " min/dia");

        // filtro de matérias (mantém a escolha atual se ainda existir)
        montandoFiltro = true;
        String atual = filtroMateria.getValue();
        List<String> opcoes = new ArrayList<>();
        opcoes.add(TODAS);
        opcoes.addAll(est.materiasConcluidas(tarefas));
        filtroMateria.setItems(FXCollections.observableArrayList(opcoes));
        filtroMateria.setValue(atual != null && opcoes.contains(atual) ? atual : TODAS);
        montandoFiltro = false;
        atualizarHistorico();
    }

    private void atualizarHistorico() {
        LocalDate hoje = LocalDate.now();
        String materia = TODAS.equals(filtroMateria.getValue()) ? null : filtroMateria.getValue();
        List<Lembrete> lista = est.concluidas(lembretes.todas(), materia, busca.getText());
        historico.getChildren().clear();
        if (lista.isEmpty()) {
            Label vazio = new Label(busca.getText().isBlank() && materia == null
                    ? "Nenhuma tarefa concluída ainda" : "Nada encontrado");
            vazio.getStyleClass().add("lista-vazia");
            historico.getChildren().add(vazio);
            return;
        }
        String grupo = null;
        for (Lembrete l : lista.subList(0, Math.min(mostrando, lista.size()))) {
            String rotulo = EstatisticasService.rotuloDoDia(EstatisticasService.diaDaConclusao(l), hoje);
            if (!rotulo.equals(grupo)) {
                grupo = rotulo;
                Label g = new Label(rotulo);
                g.getStyleClass().add("historico-grupo");
                if (historico.getChildren().isEmpty()) g.getStyleClass().add("primeiro");
                historico.getChildren().add(g);
            }
            historico.getChildren().add(linha(l));
        }
        if (lista.size() > mostrando) {
            Button mais = new Button("Carregar mais (" + (lista.size() - mostrando) + ")");
            mais.getStyleClass().addAll("flat", "carregar-mais");
            mais.setFocusTraversable(false);
            mais.setOnAction(e -> {
                mostrando += POR_PAGINA;
                atualizarHistorico();
            });
            historico.getChildren().add(mais);
        }
    }

    private Node linha(Lembrete l) {
        Region barra = new Region();
        barra.getStyleClass().addAll("linha-barra", "historico-barra");
        barra.setStyle("-fx-background-color: " + Tema.corDe(l) + ";");
        Label titulo = new Label(Textos.titulo(l));
        titulo.getStyleClass().add("historico-titulo");
        titulo.setTextOverrun(OverrunStyle.ELLIPSIS);
        titulo.setMinWidth(0);
        titulo.setTooltip(new Tooltip(titulo.getText() + (l.getMateria() == null ? "" : "\n" + l.getMateria())));
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label minutos = new Label(l.getMinutosFocados() > 0 ? duracao(l.getMinutosFocados()) : "");
        minutos.setTooltip(new Tooltip("Tempo focado nesta tarefa"));
        minutos.getStyleClass().add("linha-detalhe");
        minutos.setMinWidth(Region.USE_PREF_SIZE);
        Button reabrir = new Button("Reabrir");
        reabrir.getStyleClass().addAll("flat", "botao-reabrir");
        reabrir.setFocusTraversable(false);
        reabrir.setOnAction(e -> lembretes.marcarFeito(l, false, LocalDateTime.now()));
        reabrir.setMinWidth(Region.USE_PREF_SIZE);
        HBox h = new HBox(12, barra, titulo, espaco, minutos, reabrir);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("historico-linha");
        return h;
    }

    /** Rótulo e número grande; o detalhe fica na dica. */
    private static Node numero(String rotulo, String valor, String detalhe) {
        Label rot = new Label(rotulo);
        rot.getStyleClass().add("linha-detalhe");
        Label v = new Label(valor);
        v.getStyleClass().add("numero-grande");
        VBox c = new VBox(2, rot, v);
        Tooltip.install(c, new Tooltip(detalhe));
        HBox.setHgrow(c, Priority.ALWAYS);
        c.setMaxWidth(Double.MAX_VALUE);
        c.setPrefWidth(0);
        return c;
    }

    private void destaque(String rotulo, String valor) {
        Label v = new Label(valor);
        v.getStyleClass().add("coluna-valor");
        HBox linha = linhaConfig(rotulo, v);
        linha.getStyleClass().add("destaque-linha");
        destaques.getChildren().add(linha);
    }

    /** Conteúdo à esquerda e Configurações (360px) à direita; numa janela estreita, uma embaixo da outra. */
    private static class Colunas extends Pane {
        private static final double DIREITA = 400, VAO = 48, MINIMO = 900;
        private final Region esquerda, direita;

        Colunas(Region esquerda, Region direita) {
            this.esquerda = esquerda;
            this.direita = direita;
            getChildren().addAll(esquerda, direita);
            widthProperty().addListener((o, a, w) -> {
                direita.getStyleClass().remove("embaixo");
                if (empilhado(w.doubleValue())) direita.getStyleClass().add("embaixo");
            });
        }

        private static boolean empilhado(double w) {
            return w < MINIMO;
        }

        @Override
        public javafx.geometry.Orientation getContentBias() {
            return javafx.geometry.Orientation.HORIZONTAL;
        }

        @Override
        protected double computeMinWidth(double h) {
            return 0;
        }

        @Override
        protected double computePrefHeight(double largura) {
            double w = largura < 0 ? getWidth() : largura;
            if (empilhado(w)) return esquerda.prefHeight(w) + VAO + direita.prefHeight(w);
            return Math.max(esquerda.prefHeight(w - DIREITA - VAO), direita.prefHeight(DIREITA));
        }

        @Override
        protected double computeMinHeight(double largura) {
            return computePrefHeight(largura);
        }

        @Override
        protected void layoutChildren() {
            double w = getWidth();
            if (empilhado(w)) {
                double h = esquerda.prefHeight(w);
                esquerda.resizeRelocate(0, 0, w, h);
                direita.resizeRelocate(0, h + VAO, w, direita.prefHeight(w));
            } else {
                esquerda.resizeRelocate(0, 0, w - DIREITA - VAO, getHeight());
                direita.resizeRelocate(w - DIREITA, 0, DIREITA, getHeight());
            }
        }
    }

    // =====================================================================
    // Gráfico de barras (minutos por dia + linha da meta)
    // =====================================================================

    private static class Grafico extends Pane {
        private static final double ROTULO = 28;
        private final List<Region> barras = new ArrayList<>();
        private final Label primeiroDia = new Label();
        private final Label ultimoDia = new Label("hoje");
        private final Region eixo = new Region();
        private final List<Integer> valores = new ArrayList<>();
        private final Line linhaMeta = new Line();
        private int meta;

        Grafico() {
            linhaMeta.getStyleClass().add("grafico-meta");
            linhaMeta.setManaged(false);
            primeiroDia.getStyleClass().add("grafico-rotulo");
            ultimoDia.getStyleClass().add("grafico-rotulo");
            eixo.getStyleClass().add("grafico-eixo");
            getStyleClass().add("grafico");
        }

        void mostrar(Map<LocalDate, Integer> dados, int meta, LocalDate hoje) {
            this.meta = meta;
            getChildren().clear();
            barras.clear();
            valores.clear();
            for (var e : dados.entrySet()) {
                Region b = new Region();
                b.getStyleClass().add("grafico-barra");
                if (e.getValue() >= meta || e.getKey().equals(hoje)) b.getStyleClass().add("cheia");
                if (e.getValue() == 0) b.getStyleClass().add("vazia");
                Tooltip.install(b, new Tooltip(e.getKey().format(DateTimeFormatter.ofPattern("EEE, d/MM", PT))
                        + ": " + duracao(e.getValue())));
                if (barras.isEmpty()) {
                    primeiroDia.setText(e.getKey().format(DateTimeFormatter.ofPattern("d MMM", PT)).replace(".", ""));
                }
                barras.add(b);
                valores.add(e.getValue());
                getChildren().add(b);
            }
            getChildren().addAll(eixo, linhaMeta, primeiroDia, ultimoDia);
            requestLayout();
        }

        @Override
        protected void layoutChildren() {
            int n = barras.size();
            if (n == 0) return;
            double w = getWidth(), h = getHeight() - ROTULO;
            int max = Math.max(meta, valores.stream().mapToInt(Integer::intValue).max().orElse(0));
            double escala = max == 0 ? 0 : (h - 4) / max;
            double vao = 8, largura = (w - vao * (n - 1)) / n;
            for (int i = 0; i < n; i++) {
                double alt = Math.max(valores.get(i) * escala, 2);
                double x = Math.round(i * (largura + vao));
                barras.get(i).resizeRelocate(x, Math.round(h - alt), Math.round(largura), Math.round(alt));
            }
            eixo.resizeRelocate(0, h, w, 1);
            primeiroDia.autosize();
            primeiroDia.relocate(0, h + 8);
            ultimoDia.autosize();
            ultimoDia.relocate(w - ultimoDia.getWidth(), h + 8);
            double y = Math.round(h - meta * escala) + 0.5;
            linhaMeta.setStartX(0);
            linhaMeta.setEndX(w);
            linhaMeta.setStartY(y);
            linhaMeta.setEndY(y);
        }
    }

    // =====================================================================
    // Utilitários
    // =====================================================================

    /** Primeira letra do nome para o avatar ("?" sem nome). */
    public static String inicial(String nome) {
        if (nome == null || nome.isBlank()) return "?";
        String t = nome.trim();
        return t.substring(0, t.offsetByCodePoints(0, 1)).toUpperCase(PT);
    }

    private static String duracao(int min) {
        if (min < 60) return min + " min";
        return (min / 60) + "h" + (min % 60 == 0 ? "" : String.format(" %02d", min % 60));
    }

    private static String dias(int n, String adjetivo) {
        return n + (n == 1 ? " dia" + adjetivo : " dias" + (adjetivo.isEmpty() ? "" : adjetivo + "s"));
    }

    private static String nomeDia(DayOfWeek d) {
        String s = d.getDisplayName(TextStyle.FULL, PT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}

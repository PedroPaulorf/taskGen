package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.service.ConfiguracaoService;
import com.apptarefas.service.EstatisticasService;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.SessaoService;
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
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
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
    private final HBox cards = new HBox(16);
    private final HBox destaques = new HBox(8);
    private final Grafico grafico = new Grafico();
    private final Label graficoLegenda = new Label();
    private final VBox historico = new VBox(4);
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
    private final CheckBox fimDeSemana = new CheckBox("Esconder sábado e domingo");
    private final ToggleGroup tema = new ToggleGroup();
    private final ToggleButton temaClaro = new ToggleButton("Claro");
    private final ToggleButton temaEscuro = new ToggleButton("Escuro");
    private final Label erroHorario = new Label();
    private boolean carregandoConfig;

    public PerfilTab(LembreteService lembretes, SessaoService sessoes, ConfiguracaoService config) {
        this.lembretes = lembretes;
        this.sessoes = sessoes;
        this.config = config;

        configuracoes = secaoConfig();
        VBox conteudo = new VBox(32, cabecalho(), cards, destaques, secaoGrafico(), secaoHistorico(), configuracoes);
        conteudo.getStyleClass().addAll("conteudo", "perfil");
        conteudo.setMaxWidth(980);
        StackPane centro = new StackPane(conteudo);
        centro.setAlignment(Pos.TOP_CENTER);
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
            Node conteudo = raiz.getContent();
            double alvo = y >= 0 ? y : conteudo.sceneToLocal(configuracoes.localToScene(0, 0)).getY();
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
        HBox h = new HBox(24, avatar, textos);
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
        Label titulo = new Label("Últimos 14 dias");
        titulo.getStyleClass().add("perfil-secao");
        graficoLegenda.getStyleClass().add("texto-secundario");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox topo = new HBox(titulo, espaco, graficoLegenda);
        topo.setAlignment(Pos.BASELINE_LEFT);
        grafico.setPrefHeight(180);
        grafico.setMinHeight(180);
        VBox v = new VBox(16, topo, grafico);
        v.getStyleClass().add("perfil-bloco");
        return v;
    }

    private Node secaoHistorico() {
        Label titulo = new Label("Tarefas concluídas");
        titulo.getStyleClass().add("perfil-secao");
        filtroMateria.setOnAction(e -> {
            if (montandoFiltro) return;
            mostrando = POR_PAGINA;
            atualizarHistorico();
        });
        busca.setPromptText("Buscar…");
        busca.setPrefColumnCount(14);
        busca.textProperty().addListener(o -> {
            mostrando = POR_PAGINA;
            atualizarHistorico();
        });
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox topo = new HBox(8, titulo, espaco, filtroMateria, busca);
        topo.setAlignment(Pos.CENTER_LEFT);
        VBox v = new VBox(16, topo, historico);
        v.getStyleClass().add("perfil-bloco");
        return v;
    }

    private Node secaoConfig() {
        Label titulo = new Label("Configurações");
        titulo.getStyleClass().add("perfil-secao");
        FontIcon engrenagem = new FontIcon(Feather.SETTINGS);
        engrenagem.getStyleClass().add("perfil-secao-icone");
        HBox topo = new HBox(8, engrenagem, titulo);
        topo.setAlignment(Pos.CENTER_LEFT);

        campoNome.setPromptText("Como você quer ser chamado");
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
        ate.getStyleClass().add("texto-secundario");
        HBox horario = new HBox(8, horaInicio, ate, horaFim, erroHorario);
        horario.setAlignment(Pos.CENTER_LEFT);

        meta.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(15, 720, 120, 15));
        meta.setEditable(true);
        meta.setPrefWidth(110);
        meta.valueProperty().addListener((o, a, v) -> {
            if (!carregandoConfig && v != null) config.definirMetaDiaria(v);
        });
        Label minutos = new Label("min por dia");
        minutos.getStyleClass().add("texto-secundario");
        HBox linhaMeta = new HBox(8, meta, minutos);
        linhaMeta.setAlignment(Pos.CENTER_LEFT);

        fimDeSemana.setOnAction(e -> config.definirEsconderFimDeSemana(fimDeSemana.isSelected()));

        // seletor provisório: o lugar definitivo vem na fase 5 do redesign
        for (ToggleButton b : List.of(temaClaro, temaEscuro)) {
            b.setToggleGroup(tema);
            b.getStyleClass().add("chip-opcao");
            b.setOnAction(e -> {
                b.setSelected(true); // sempre um marcado
                if (config.temaEscuro() != (b == temaEscuro)) config.definirTemaEscuro(b == temaEscuro);
            });
        }
        HBox linhaTema = new HBox(8, temaClaro, temaEscuro);

        GridPane g = new GridPane();
        g.setHgap(24);
        g.setVgap(16);
        g.addRow(0, rotulo("Nome"), campoNome);
        g.addRow(1, rotulo("Horário do calendário"), horario);
        g.addRow(2, rotulo("Meta diária de foco"), linhaMeta);
        g.addRow(3, rotulo("Fim de semana"), fimDeSemana);

        g.addRow(4, rotulo("Tema"), linhaTema);

        Label versao = new Label("taskGen " + com.apptarefas.Versao.atual());
        versao.getStyleClass().add("texto-secundario");
        VBox v = new VBox(16, topo, g, versao);
        v.getStyleClass().add("perfil-bloco");
        return v;
    }

    private static Label rotulo(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("texto-secundario");
        l.setMinWidth(170);
        return l;
    }

    private void carregarConfig() {
        carregandoConfig = true;
        if (!campoNome.isFocused()) campoNome.setText(config.nome());
        horaInicio.setValue(config.horaInicio());
        horaFim.setValue(config.horaFim());
        meta.getValueFactory().setValue(config.metaDiariaMinutos());
        fimDeSemana.setSelected(config.esconderFimDeSemana());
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
        desde.setText(r.estudandoDesde() == null ? "Nenhuma sessão de foco ainda"
                : "Estudando desde " + r.estudandoDesde().format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PT)));

        cards.getChildren().setAll(
                card(Feather.CLOCK, "Horas totais", duracao(r.minutosTotais()), duracao(r.minutosSemana()) + " nesta semana"),
                card(Feather.BAR_CHART_2, "Média/dia", duracao(r.mediaPorDiaMin()),
                        r.diasEstudados() + (r.diasEstudados() == 1 ? " dia estudado" : " dias estudados")),
                card(Feather.CHECK_CIRCLE, "Concluídas", String.valueOf(r.concluidasTotal()), r.concluidasSemana() + " nesta semana"),
                card(Feather.TRENDING_UP, "Sequência", r.sequenciaAtual() + (r.sequenciaAtual() == 1 ? " dia" : " dias"),
                        "melhor: " + r.melhorSequencia() + (r.melhorSequencia() == 1 ? " dia" : " dias")));
        cards.getChildren().get(0).getStyleClass().add("primeiro"); // sem linha à esquerda

        destaques.getChildren().clear();
        if (r.tecnicaMaisUsada() != null) destaques.getChildren().add(destaque("Técnica favorita",
                r.tecnicaMaisUsada().getNome()));
        if (r.materiaMaisEstudada() != null) destaques.getChildren().add(destaque("Mais estudada", r.materiaMaisEstudada()));
        if (r.melhorDiaSemana() != null) destaques.getChildren().add(destaque("Melhor dia", nomeDia(r.melhorDiaSemana())));
        if (r.horaMaisFoco() != null) destaques.getChildren().add(destaque("Horário de mais foco",
                String.format("%02d:00–%02d:00", r.horaMaisFoco(), (r.horaMaisFoco() + 1) % 24)));
        destaques.setVisible(!destaques.getChildren().isEmpty());
        destaques.setManaged(destaques.isVisible());

        int m = config.metaDiariaMinutos();
        grafico.mostrar(est.minutosPorDia(sessoes.todas(), hoje, DIAS_GRAFICO), m, hoje);
        graficoLegenda.setText("— meta: " + duracao(m) + " por dia");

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
        FontIcon icone = Icones.de(l.getTipo());
        Label titulo = new Label(Textos.titulo(l));
        titulo.getStyleClass().add("historico-titulo");
        titulo.setTextOverrun(OverrunStyle.ELLIPSIS);
        titulo.setMinWidth(0);
        HBox.setHgrow(titulo, Priority.ALWAYS);
        titulo.setMaxWidth(Double.MAX_VALUE);
        Label materia = new Label(l.getMateria() == null ? "" : l.getMateria());
        materia.getStyleClass().add("texto-secundario");
        materia.setMinWidth(Region.USE_PREF_SIZE);
        Label minutos = new Label(l.getMinutosFocados() > 0 ? duracao(l.getMinutosFocados()) + " focados" : "");
        minutos.getStyleClass().add("texto-secundario");
        minutos.setMinWidth(90);
        minutos.setAlignment(Pos.CENTER_RIGHT);
        Button reabrir = new Button("Reabrir");
        reabrir.getStyleClass().addAll("flat", "botao-reabrir");
        reabrir.setFocusTraversable(false);
        reabrir.setOnAction(e -> lembretes.marcarFeito(l, false, LocalDateTime.now()));
        HBox h = new HBox(16, icone, titulo, materia, minutos, reabrir);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("historico-linha");
        return h;
    }

    private static Node card(Feather icone, String rotulo, String valor, String detalhe) {
        Label r = new Label(rotulo, Icones.de(icone));
        r.getStyleClass().add("texto-secundario");
        Label v = new Label(valor);
        v.getStyleClass().add("numero-grande");
        Label d = new Label(detalhe);
        d.getStyleClass().add("texto-secundario");
        VBox c = new VBox(8, r, v, d);
        c.getStyleClass().add("perfil-card");
        HBox.setHgrow(c, Priority.ALWAYS);
        c.setMaxWidth(Double.MAX_VALUE);
        c.setPrefWidth(0);
        return c;
    }

    private static Node destaque(String rotulo, String valor) {
        Label r = new Label(rotulo + "  ");
        r.getStyleClass().add("texto-secundario");
        Label v = new Label(valor);
        v.getStyleClass().add("destaque-valor");
        HBox h = new HBox(r, v);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("perfil-destaque");
        return h;
    }

    // =====================================================================
    // Gráfico de barras (minutos por dia + linha da meta)
    // =====================================================================

    private static class Grafico extends Pane {
        private static final double ROTULO = 22;
        private final List<Region> barras = new ArrayList<>();
        private final List<Label> rotulos = new ArrayList<>();
        private final List<Integer> valores = new ArrayList<>();
        private final Line linhaMeta = new Line();
        private int meta;

        Grafico() {
            linhaMeta.getStyleClass().add("grafico-meta");
            linhaMeta.setManaged(false);
            getStyleClass().add("grafico");
        }

        void mostrar(Map<LocalDate, Integer> dados, int meta, LocalDate hoje) {
            this.meta = meta;
            getChildren().clear();
            barras.clear();
            rotulos.clear();
            valores.clear();
            for (var e : dados.entrySet()) {
                Region b = new Region();
                b.getStyleClass().add("grafico-barra");
                if (e.getValue() >= meta) b.getStyleClass().add("bateu-meta");
                if (e.getValue() == 0) b.getStyleClass().add("vazia");
                Tooltip.install(b, new Tooltip(e.getKey().format(DateTimeFormatter.ofPattern("EEE, d/MM", PT))
                        + ": " + duracao(e.getValue())));
                Label r = new Label(e.getKey().equals(hoje) ? "hoje" : String.valueOf(e.getKey().getDayOfMonth()));
                r.getStyleClass().add("grafico-rotulo");
                r.setAlignment(Pos.CENTER);
                barras.add(b);
                rotulos.add(r);
                valores.add(e.getValue());
                getChildren().addAll(b, r);
            }
            getChildren().add(linhaMeta);
            requestLayout();
        }

        @Override
        protected void layoutChildren() {
            int n = barras.size();
            if (n == 0) return;
            double w = getWidth(), h = getHeight() - ROTULO;
            int max = Math.max(meta, valores.stream().mapToInt(Integer::intValue).max().orElse(0));
            double escala = max == 0 ? 0 : (h - 8) / max;
            double slot = w / n;
            double largura = Math.min(28, slot * 0.6);
            for (int i = 0; i < n; i++) {
                double alt = Math.max(valores.get(i) * escala, 3);
                double x = i * slot + (slot - largura) / 2;
                barras.get(i).resizeRelocate(Math.round(x), Math.round(h - alt), Math.round(largura), Math.round(alt));
                rotulos.get(i).resizeRelocate(i * slot, h + 4, slot, ROTULO - 4);
            }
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
        if (min < 60) return min + "min";
        return (min / 60) + "h" + (min % 60 == 0 ? "" : String.format("%02d", min % 60));
    }

    private static String nomeDia(DayOfWeek d) {
        String s = d.getDisplayName(TextStyle.FULL, PT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}

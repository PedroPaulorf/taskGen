package com.apptarefas.view;

import atlantafx.base.controls.ProgressSliderSkin;
import com.apptarefas.model.Lembrete;
import com.apptarefas.model.SessaoFoco;
import com.apptarefas.model.Tecnica;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.SessaoService;
import com.apptarefas.service.SomService;
import com.apptarefas.service.TimerService;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Tela do timer: tarefa e técnica em uso, anel de progresso animado e as sessões de hoje à direita. */
public class TimerTab extends Tab {

    private static final double RAIO = 158;
    private static final double TRACO = 4;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final TimerService timer;
    private final SessaoService sessoes;
    private final LembreteService lembretes;
    private final VBox listaSessoes = new VBox();
    private final Arc arco = new Arc();
    private Timeline animArco;

    /**
     * @param escolherTarefa abre o modal "Escolher tarefa" (Vincular / Trocar tarefa)
     */
    public TimerTab(TimerService timer, SessaoService sessoes, LembreteService lembretes, SomService som,
                    Runnable escolherTarefa) {
        super("Timer");
        this.timer = timer;
        this.sessoes = sessoes;
        this.lembretes = lembretes;
        setClosable(false);

        // ---- técnica: texto clicável que abre o menu ----
        Hyperlink tecnica = new Hyperlink();
        tecnica.getStyleClass().addAll("foco-link", "foco-tecnica");
        tecnica.setGraphic(new FontIcon(Feather.CHEVRON_DOWN));
        tecnica.setContentDisplay(ContentDisplay.RIGHT);
        tecnica.setTooltip(new Tooltip("Trocar a técnica"));
        ContextMenu menuTecnica = new ContextMenu();
        ToggleGroup gTecnica = new ToggleGroup();
        for (Tecnica t : Tecnica.values()) {
            RadioMenuItem item = new RadioMenuItem(t.getNome());
            item.setUserData(t);
            item.setToggleGroup(gTecnica);
            item.setOnAction(e -> {
                if (timer.tecnicaProperty().get() != t) timer.configurar(t);
            });
            menuTecnica.getItems().add(item);
        }
        tecnica.setOnAction(e -> {
            tecnica.setVisited(false);
            menuTecnica.show(tecnica, Side.BOTTOM, 0, 4);
        });
        Runnable sincronizar = () -> {
            Tecnica atual = timer.tecnicaProperty().get();
            tecnica.setText(atual.getNome());
            gTecnica.getToggles().forEach(tg -> tg.setSelected(tg.getUserData() == atual));
        };
        timer.tecnicaProperty().addListener(o -> sincronizar.run());
        sincronizar.run();

        // ---- pausa: anel na cor do texto secundário ----
        Runnable atualizarFase = () -> {
            arco.getStyleClass().remove("pausa");
            if (timer.faseProperty().get() == TimerService.Fase.PAUSA) arco.getStyleClass().add("pausa");
        };
        timer.faseProperty().addListener(o -> atualizarFase.run());

        // ---- anel ----
        double c = RAIO + TRACO / 2;
        Circle trilha = new Circle(c, c, RAIO);
        trilha.getStyleClass().add("anel-trilha");
        arco.setCenterX(c);
        arco.setCenterY(c);
        arco.setRadiusX(RAIO);
        arco.setRadiusY(RAIO);
        arco.setStartAngle(90);
        arco.setType(ArcType.OPEN);
        arco.setStrokeLineCap(StrokeLineCap.ROUND);
        arco.getStyleClass().add("anel-progresso");
        Pane desenho = new Pane(trilha, arco);
        desenho.setPrefSize(2 * c, 2 * c);
        desenho.setMinSize(2 * c, 2 * c);
        desenho.setMaxSize(2 * c, 2 * c);

        Label tempo = new Label();
        tempo.getStyleClass().add("timer-tempo");
        tempo.setMinWidth(Region.USE_PREF_SIZE); // "100:00" não vira reticências
        tempo.textProperty().bind(Bindings.createStringBinding(
                () -> formatar(timer.segundosProperty().get()), timer.segundosProperty()));
        Label info = new Label();
        info.getStyleClass().add("timer-info");
        info.setWrapText(true);
        info.setTextAlignment(TextAlignment.CENTER);
        info.setMaxWidth(RAIO * 1.35);
        info.setAlignment(Pos.CENTER);
        info.textProperty().bind(Bindings.createStringBinding(
                () -> Textos.fase(timer.faseProperty().get(), timer.infoProperty().get()),
                timer.faseProperty(), timer.infoProperty()));
        VBox centro = new VBox(8, tempo, info);
        centro.setAlignment(Pos.CENTER);
        centro.setMaxSize(RAIO * 1.6, RAIO * 1.6);
        StackPane anel = new StackPane(desenho, centro);

        timer.segundosProperty().addListener((o, a, b) -> atualizarArco(true));
        timer.totalProperty().addListener(o -> atualizarArco(false));
        timer.faseProperty().addListener(o -> atualizarArco(false));

        // ---- botões ----
        Button principal = new Button();
        principal.getStyleClass().addAll("accent", "botao-timer");
        principal.setPrefWidth(160);
        principal.textProperty().bind(Bindings.createStringBinding(timer::textoBotao,
                timer.rodandoProperty(), timer.faseProperty(), timer.tecnicaProperty()));
        principal.setOnAction(e -> timer.alternar());

        Button resetar = new Button("Resetar");
        resetar.getStyleClass().addAll("secundario", "botao-timer");
        resetar.setPrefWidth(120);
        resetar.setOnAction(e -> timer.resetar());

        HBox botoes = new HBox(12, principal, resetar);
        botoes.setAlignment(Pos.CENTER);

        // ---- som ----
        Sino sino = new Sino();
        Button botaoSom = new Button(null, sino);
        botaoSom.getStyleClass().addAll("flat", "botao-som");
        botaoSom.setFocusTraversable(false);
        Slider volume = new Slider(0, 1, som.volume());
        volume.getStyleClass().add("volume");
        volume.setSkin(new ProgressSliderSkin(volume)); // pinta a parte preenchida
        volume.setPrefWidth(140);
        volume.setFocusTraversable(false);
        volume.setDisable(!som.ligado());
        Tooltip dicaSom = new Tooltip();
        botaoSom.setTooltip(dicaSom);
        Runnable textoSom = () -> dicaSom.setText(som.ligado()
                ? "Som ligado (fim do foco e da pausa) — clique para silenciar" : "Som desligado — clique para ligar");
        textoSom.run();
        Runnable desenharSino = () -> sino.mostrar(som.ligado() ? volume.getValue() : 0);
        volume.valueProperty().addListener(o -> desenharSino.run());
        desenharSino.run();
        Runnable atualizarSom = () -> {
            desenharSino.run();
            volume.setDisable(!som.ligado());
            textoSom.run();
        };
        botaoSom.setOnAction(e -> {
            som.definirLigado(!som.ligado());
            atualizarSom.run();
        });
        // ao abrir a tela: o som também muda nas Configurações
        botaoSom.sceneProperty().addListener(o -> atualizarSom.run());
        // grava e toca uma amostra só ao soltar o controle (não a cada pixel arrastado)
        volume.valueChangingProperty().addListener((o, antes, mudando) -> {
            if (!mudando) aplicarVolume(som, volume.getValue());
        });
        volume.setOnMouseReleased(e -> {
            if (!volume.isValueChanging()) aplicarVolume(som, volume.getValue());
        });
        Tooltip.install(volume, new Tooltip("Volume do alerta"));
        HBox linhaSom = new HBox(8, botaoSom, volume);
        linhaSom.setAlignment(Pos.CENTER);

        // ---- no que estou focando ----
        Label focandoEm = new Label("Focando em");
        focandoEm.getStyleClass().add("foco-rotulo");
        Label livre = new Label("Foco livre");
        livre.getStyleClass().add("foco-titulo");
        Hyperlink trocar = new Hyperlink(null, new FontIcon(Feather.REFRESH_CW));
        trocar.setContentDisplay(ContentDisplay.RIGHT);
        trocar.setTextOverrun(OverrunStyle.ELLIPSIS);
        trocar.setMaxWidth(420);
        trocar.getStyleClass().addAll("foco-titulo", "foco-trocar");
        Tooltip dicaTrocar = new Tooltip();
        trocar.setTooltip(dicaTrocar);
        trocar.setOnAction(e -> {
            trocar.setVisited(false);
            timer.pausarSeRodando();
            escolherTarefa.run();
        });
        Hyperlink vincular = new Hyperlink("Vincular uma tarefa");
        vincular.getStyleClass().add("foco-link");
        vincular.setOnAction(e -> {
            vincular.setVisited(false);
            escolherTarefa.run();
        });
        Region quadrado = new Region();
        quadrado.getStyleClass().add("foco-cor");
        Label materia = new Label();
        materia.getStyleClass().add("foco-rotulo");
        Label separador = new Label("·");
        separador.getStyleClass().add("foco-rotulo");
        HBox linhaTitulo = new HBox(trocar); // só o texto é clicável, não a linha toda
        linhaTitulo.setAlignment(Pos.CENTER);
        HBox detalhes = new HBox(8, quadrado, materia, vincular, separador, tecnica);
        detalhes.setAlignment(Pos.CENTER);
        VBox painelFoco = new VBox(8, focandoEm, livre, linhaTitulo, detalhes);
        painelFoco.setAlignment(Pos.CENTER);
        Runnable atualizarFoco = () -> {
            Lembrete t = timer.tarefaProperty().get();
            boolean comTarefa = t != null;
            mostrar(focandoEm, comTarefa);
            mostrar(linhaTitulo, comTarefa);
            mostrar(quadrado, comTarefa);
            mostrar(livre, !comTarefa);
            mostrar(vincular, !comTarefa);
            boolean temMateria = comTarefa && t.getMateria() != null;
            materia.setText(temMateria ? t.getMateria() : "");
            mostrar(materia, temMateria);
            mostrar(separador, temMateria || !comTarefa);
            if (!comTarefa) return;
            trocar.setText(Textos.titulo(t));
            quadrado.setStyle("-fx-background-color: " + Tema.corDe(t) + ";");
            int min = sessoes.minutosNaTarefa(t.getId(), LocalDate.now());
            dicaTrocar.setText(Textos.titulo(t) + "\nClique para trocar de tarefa"
                    + (min > 0 ? "\n" + min + " min hoje nesta tarefa" : ""));
        };
        timer.tarefaProperty().addListener(o -> atualizarFoco.run());
        sessoes.aoMudar(atualizarFoco);
        lembretes.aoMudar(atualizarFoco);
        atualizarFoco.run();

        VBox miolo = new VBox(32, painelFoco, anel, botoes, linhaSom);
        miolo.setAlignment(Pos.CENTER);
        miolo.getStyleClass().add("conteudo");
        // na altura mínima da janela o timer rola em vez de empurrar o resto
        ScrollPane rolagem = rolagem(miolo);
        rolagem.setFitToHeight(true);
        HBox.setHgrow(rolagem, Priority.ALWAYS);

        // ---- sessões de hoje ----
        Label tituloSessoes = new Label("SESSÕES DE HOJE");
        tituloSessoes.getStyleClass().add("rotulo-secao");
        ScrollPane rolagemSessoes = rolagem(listaSessoes);
        VBox.setVgrow(rolagemSessoes, Priority.ALWAYS);
        VBox coluna = new VBox(tituloSessoes, rolagemSessoes);
        coluna.getStyleClass().add("timer-sessoes");
        coluna.setMinWidth(Region.USE_PREF_SIZE);

        HBox root = new HBox(rolagem, coluna);
        root.getStyleClass().add("timer");
        // com a janela apertada, as margens da coluna encolhem
        root.widthProperty().addListener((o, a, w) -> {
            root.getStyleClass().remove("estreita");
            if (w.doubleValue() < 880) root.getStyleClass().add("estreita");
        });
        sessoes.aoMudar(this::listarSessoes);
        lembretes.aoMudar(this::listarSessoes);
        // ao voltar para a tela: o dia pode ter virado
        root.sceneProperty().addListener((o, a, cena) -> {
            if (cena != null) listarSessoes();
        });
        listarSessoes();
        setContent(root);

        atualizarFase.run();
        atualizarArco(false);
    }

    private void listarSessoes() {
        listaSessoes.getChildren().clear();
        List<SessaoFoco> hoje = sessoes.doDia(LocalDate.now()).stream()
                .sorted(Comparator.comparing(SessaoFoco::inicio)).toList();
        if (hoje.isEmpty()) {
            Label vazio = new Label("Nenhuma sessão ainda");
            vazio.getStyleClass().add("secao-vazia");
            listaSessoes.getChildren().add(vazio);
            return;
        }
        int total = 0;
        for (SessaoFoco s : hoje) {
            total += s.minutosFoco();
            listaSessoes.getChildren().add(linhaSessao(s));
        }
        Label rotulo = new Label("Total");
        rotulo.getStyleClass().add("coluna-rotulo");
        listaSessoes.getChildren().add(linha("sessao-total", rotulo, total));
    }

    private HBox linhaSessao(SessaoFoco s) {
        Optional<Lembrete> tarefa = s.tarefaId() == null ? Optional.empty() : lembretes.porId(s.tarefaId());
        Region barra = new Region();
        barra.getStyleClass().add("linha-barra");
        barra.setStyle("-fx-background-color: " + tarefa.map(Tema::corDe).orElse("-texto-2") + ";");
        Label titulo = new Label(tarefa.map(Textos::titulo)
                .orElse(s.tarefaId() == null ? "Foco livre" : "Tarefa excluída"));
        titulo.getStyleClass().add("linha-titulo");
        titulo.setTooltip(new Tooltip(titulo.getText()));
        Label detalhe = new Label(s.inicio().format(HH_MM) + " · " + s.tecnica().getNome());
        detalhe.getStyleClass().add("sessao-detalhe");
        VBox textos = new VBox(titulo, detalhe);
        textos.setAlignment(Pos.CENTER_LEFT);
        textos.setMinWidth(0);
        HBox conteudo = new HBox(12, barra, textos);
        conteudo.setAlignment(Pos.CENTER_LEFT);
        return linha("sessao-linha", conteudo, s.minutosFoco());
    }

    private static HBox linha(String classe, Region esquerda, int minutos) {
        Label valor = new Label(minutos + " min");
        valor.getStyleClass().add("coluna-valor");
        valor.setMinWidth(Region.USE_PREF_SIZE);
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        esquerda.setMinWidth(0);
        HBox linha = new HBox(8, esquerda, espaco, valor);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().add(classe);
        return linha;
    }

    private static ScrollPane rolagem(Region conteudo) {
        ScrollPane s = new ScrollPane(conteudo);
        s.setFitToWidth(true);
        s.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        s.getStyleClass().add("lateral-scroll");
        return s;
    }

    private static void mostrar(Node no, boolean visivel) {
        no.setVisible(visivel);
        no.setManaged(visivel);
    }

    /** Sino do volume: cortado em 0%, uma barrinha de cada lado até 50% e duas acima disso. */
    private static final class Sino extends Pane {
        private final FontIcon icone = new FontIcon(Feather.BELL);
        private final SVGPath perto = barrinhas("M7 8 Q4.5 12 7 16 M29 8 Q31.5 12 29 16");
        private final SVGPath longe = barrinhas("M3.5 5.5 Q-0.5 12 3.5 18.5 M32.5 5.5 Q36.5 12 32.5 18.5");

        Sino() {
            setMinSize(36, 24);
            setMaxSize(36, 24);
            StackPane centro = new StackPane(icone);
            centro.setPrefSize(36, 24);
            getChildren().addAll(centro, perto, longe);
        }

        void mostrar(double volume) {
            icone.setIconCode(volume <= 0 ? Feather.BELL_OFF : Feather.BELL);
            perto.setVisible(volume > 0);
            longe.setVisible(volume > 0.5);
        }

        private static SVGPath barrinhas(String desenho) {
            SVGPath p = new SVGPath();
            p.setContent(desenho);
            p.getStyleClass().add("sino-barra");
            return p;
        }
    }

    private static void aplicarVolume(SomService som, double v) {
        if (Math.abs(som.volume() - v) < 0.005) return;
        som.definirVolume(v);
        FluxoFoco.testarSom(som.volumeParaTocar());
    }

    /** Anel cheio = tempo restante total. No foco do Flowtime o anel enche a cada hora. */
    private void atualizarArco(boolean tick) {
        int seg = timer.segundosProperty().get();
        int total = timer.totalProperty().get();
        double frac = total > 0 ? (double) seg / total : (seg % 3600) / 3600.0;
        double alvo = -360 * Math.max(0, Math.min(1, frac));
        if (animArco != null) animArco.stop();
        boolean continuo = tick && timer.rodandoProperty().get() && Math.abs(alvo - arco.getLength()) < 30;
        animArco = new Timeline(new KeyFrame(Duration.millis(continuo ? timer.intervaloMs() : 350),
                new KeyValue(arco.lengthProperty(), alvo, continuo ? Interpolator.LINEAR : Interpolator.SPLINE(0.2, 0, 0, 1))));
        animArco.play();
    }

    private static String formatar(int totalSegundos) {
        int s = Math.max(totalSegundos, 0);
        return String.format("%02d:%02d", s / 60, s % 60);
    }
}

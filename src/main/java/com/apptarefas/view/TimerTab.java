package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Tecnica;
import com.apptarefas.service.SessaoService;
import com.apptarefas.service.SomService;
import com.apptarefas.service.TimerService;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.Tooltip;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.time.LocalDate;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

/** Tela do timer: seletor de técnica, FOCO/PAUSA e um anel de progresso animado. */
public class TimerTab extends Tab {

    private static final double RAIO = 140;
    private static final double TRACO = 12;

    private final TimerService timer;
    private final SessaoService sessoes;
    private final Label focoTitulo = new Label();
    private final Label focoMateria = new Label();
    private final Label focoMinutos = new Label();
    private final Arc arco = new Arc();
    private Timeline animArco;

    /**
     * @param escolherTarefa abre o modal "Escolher tarefa" (Vincular / Trocar tarefa)
     */
    public TimerTab(TimerService timer, SessaoService sessoes, SomService som, Runnable escolherTarefa) {
        super("Timer");
        this.timer = timer;
        this.sessoes = sessoes;
        setClosable(false);

        // ---- seletor de técnica ----
        ToggleGroup gTecnica = new ToggleGroup();
        HBox seletor = new HBox(4);
        seletor.getStyleClass().add("segmentado");
        seletor.setMaxWidth(Region.USE_PREF_SIZE);
        for (Tecnica t : Tecnica.values()) {
            ToggleButton b = new ToggleButton(t.getNome(), Icones.de(t));
            b.getStyleClass().add("segmento-tecnica");
            b.setUserData(t);
            b.setToggleGroup(gTecnica);
            b.setFocusTraversable(false);
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true); // sempre uma marcada
                if (timer.tecnicaProperty().get() != t) timer.configurar(t);
            });
            seletor.getChildren().add(b);
        }
        Runnable sincronizar = () -> gTecnica.getToggles().forEach(
                tg -> tg.setSelected(tg.getUserData() == timer.tecnicaProperty().get()));
        timer.tecnicaProperty().addListener(o -> sincronizar.run());
        sincronizar.run();

        // ---- FOCO | PAUSA ----
        Label foco = new Label("FOCO");
        Label pausa = new Label("PAUSA");
        foco.getStyleClass().add("segmento-fase");
        pausa.getStyleClass().add("segmento-fase");
        HBox fases = new HBox(4, foco, pausa);
        fases.getStyleClass().add("segmentado");
        fases.setMaxWidth(Region.USE_PREF_SIZE);
        Runnable atualizarFase = () -> {
            boolean emPausa = timer.faseProperty().get() == TimerService.Fase.PAUSA;
            foco.getStyleClass().remove("ativo");
            pausa.getStyleClass().remove("ativo");
            (emPausa ? pausa : foco).getStyleClass().add("ativo");
            arco.getStyleClass().remove("pausa");
            if (emPausa) arco.getStyleClass().add("pausa");
        };
        timer.faseProperty().addListener(o -> atualizarFase.run());

        // ---- anel ----
        double c = RAIO + TRACO;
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
                () -> Textos.limpo(timer.infoProperty().get()), timer.infoProperty()));
        VBox centro = new VBox(2, tempo, info);
        centro.setAlignment(Pos.CENTER);
        centro.setMaxSize(RAIO * 1.6, RAIO * 1.6);
        StackPane anel = new StackPane(desenho, centro);

        timer.segundosProperty().addListener((o, a, b) -> atualizarArco(true));
        timer.totalProperty().addListener(o -> atualizarArco(false));
        timer.faseProperty().addListener(o -> atualizarArco(false));

        // ---- botões ----
        FontIcon iconePrincipal = new FontIcon(Feather.PLAY);
        Button principal = new Button();
        principal.setGraphic(iconePrincipal);
        principal.getStyleClass().addAll("accent", "botao-grande");
        principal.setPrefWidth(180);
        principal.textProperty().bind(Bindings.createStringBinding(timer::textoBotao,
                timer.rodandoProperty(), timer.faseProperty(), timer.tecnicaProperty()));
        principal.textProperty().addListener((o, a, texto) -> iconePrincipal.setIconCode(
                switch (texto) {
                    case "Pausar" -> Feather.PAUSE;
                    case "Parar" -> Feather.SQUARE;
                    default -> Feather.PLAY;
                }));
        principal.setOnAction(e -> timer.alternar());

        Button resetar = new Button("Resetar", new FontIcon(Feather.ROTATE_CCW));
        resetar.getStyleClass().addAll("secundario", "botao-grande");
        resetar.setOnAction(e -> timer.resetar());

        HBox botoes = new HBox(16, principal, resetar);
        botoes.setAlignment(Pos.CENTER);

        // ---- som ----
        FontIcon iconeSom = new FontIcon(som.ligado() ? Feather.BELL : Feather.BELL_OFF);
        Button botaoSom = new Button(null, iconeSom);
        botaoSom.getStyleClass().addAll("flat", "botao-som");
        botaoSom.setFocusTraversable(false);
        Slider volume = new Slider(0, 1, som.volume());
        volume.getStyleClass().add("volume");
        volume.setPrefWidth(110);
        volume.setFocusTraversable(false);
        volume.setDisable(!som.ligado());
        Tooltip dicaSom = new Tooltip();
        botaoSom.setTooltip(dicaSom);
        Runnable textoSom = () -> dicaSom.setText(som.ligado()
                ? "Som ligado (fim do foco e da pausa) — clique para silenciar" : "Som desligado — clique para ligar");
        textoSom.run();
        botaoSom.setOnAction(e -> {
            som.definirLigado(!som.ligado());
            iconeSom.setIconCode(som.ligado() ? Feather.BELL : Feather.BELL_OFF);
            volume.setDisable(!som.ligado());
            textoSom.run();
        });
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
        linhaSom.getStyleClass().add("linha-som");

        // ---- no que estou focando ----
        Label focandoEm = new Label("Focando em:");
        focandoEm.getStyleClass().add("foco-rotulo");
        focoTitulo.getStyleClass().add("foco-titulo");
        focoTitulo.setMaxWidth(420);
        focoMateria.getStyleClass().add("foco-materia");
        HBox linhaFoco = new HBox(8, focandoEm, focoTitulo, focoMateria);
        linhaFoco.setAlignment(Pos.CENTER);
        focoMinutos.getStyleClass().add("foco-minutos");
        Hyperlink vincular = new Hyperlink("Vincular uma tarefa");
        vincular.getStyleClass().add("foco-link");
        vincular.setOnAction(e -> escolherTarefa.run());
        Button trocar = new Button("Trocar tarefa", new FontIcon(Feather.REFRESH_CW));
        trocar.getStyleClass().addAll("flat", "foco-trocar");
        trocar.setOnAction(e -> {
            timer.pausarSeRodando();
            escolherTarefa.run();
        });
        HBox acoesFoco = new HBox(8, focoMinutos, vincular, trocar);
        acoesFoco.setAlignment(Pos.CENTER);
        VBox painelFoco = new VBox(4, linhaFoco, acoesFoco);
        painelFoco.setAlignment(Pos.CENTER);
        painelFoco.getStyleClass().add("painel-foco");
        Runnable atualizarFoco = () -> {
            Lembrete t = timer.tarefaProperty().get();
            boolean comTarefa = t != null;
            focandoEm.setVisible(comTarefa);
            focandoEm.setManaged(comTarefa);
            focoTitulo.setText(comTarefa ? Textos.titulo(t) : "Foco livre");
            boolean temMateria = comTarefa && t.getMateria() != null;
            focoMateria.setText(temMateria ? t.getMateria() : "");
            focoMateria.setVisible(temMateria);
            focoMateria.setManaged(temMateria);
            int min = comTarefa ? sessoes.minutosNaTarefa(t.getId(), LocalDate.now()) : 0;
            focoMinutos.setText("+" + min + " min hoje nesta tarefa");
            focoMinutos.setVisible(min > 0);
            focoMinutos.setManaged(min > 0);
            vincular.setVisible(!comTarefa);
            vincular.setManaged(!comTarefa);
            trocar.setVisible(comTarefa);
            trocar.setManaged(comTarefa);
        };
        timer.tarefaProperty().addListener(o -> atualizarFoco.run());
        sessoes.aoMudar(atualizarFoco);
        atualizarFoco.run();

        VBox root = new VBox(16, seletor, fases, painelFoco, anel, botoes, linhaSom);
        root.setAlignment(Pos.CENTER);
        root.getStyleClass().add("conteudo");
        VBox.setMargin(anel, new javafx.geometry.Insets(8, 0, 8, 0));
        // na altura mínima da janela o timer rola em vez de empurrar o resto
        ScrollPane rolagem = new ScrollPane(root);
        rolagem.setFitToWidth(true);
        rolagem.setFitToHeight(true);
        rolagem.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rolagem.getStyleClass().add("lateral-scroll");
        setContent(rolagem);

        atualizarFase.run();
        atualizarArco(false);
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

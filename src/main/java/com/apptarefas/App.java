package com.apptarefas;

import atlantafx.base.theme.PrimerDark;
import com.apptarefas.persistencia.Armazenamento;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.MateriaService;
import com.apptarefas.service.ConfiguracaoService;
import com.apptarefas.service.SchedulerService;
import com.apptarefas.service.SessaoService;
import com.apptarefas.service.SomService;
import com.apptarefas.service.TimerService;
import com.apptarefas.view.CalendarioTab;
import com.apptarefas.view.FluxoFoco;
import com.apptarefas.view.PerfilTab;
import com.apptarefas.view.TecnicasTab;
import com.apptarefas.view.TimerTab;
import com.apptarefas.view.Toast;
import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;

public class App extends Application {

    private final StackPane area = new StackPane();
    private final ToggleGroup abas = new ToggleGroup();
    private TimerService timerService;
    private FluxoFoco fluxo;

    @Override
    public void start(Stage stage) {
        Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());

        // ---- dados (~/.taskgen) ----
        Armazenamento.migrarArquivosAntigos();
        ConfiguracaoService config = new ConfiguracaoService();
        Runnable janela = () -> SchedulerService.definirJanelaPadrao(config.horaInicio(), config.horaFim());
        janela.run();
        config.aoMudar(janela);
        LembreteService lembretes = new LembreteService();
        MateriaService materias = new MateriaService();
        SessaoService sessoes = new SessaoService(lembretes);
        IntegerProperty streak = new SimpleIntegerProperty(sessoes.streakKaizen(LocalDate.now()));
        sessoes.aoMudar(() -> streak.set(sessoes.streakKaizen(LocalDate.now())));
        timerService = new TimerService(() -> sessoes.metaKaizen(LocalDate.now()), streak::get);

        StackPane raiz = new StackPane();
        Toast toast = new Toast(raiz);

        // as abas e o fluxo se referenciam: o fluxo troca de aba, as abas chamam o fluxo
        ToggleButton[] pTimer = new ToggleButton[1];
        SomService som = new SomService();
        fluxo = new FluxoFoco(stage, timerService, lembretes, materias, sessoes, som, toast,
                () -> pTimer[0].setSelected(true));

        CalendarioTab agenda = new CalendarioTab(lembretes, materias, sessoes, streak, config,
                toast, fluxo::comecarDireto);
        TimerTab timer = new TimerTab(timerService, sessoes, som, fluxo::escolherNoTimer);
        TecnicasTab tecnicas = new TecnicasTab(timerService.tecnicaProperty(), streak, sessoes, fluxo::usarTecnica);
        PerfilTab perfil = new PerfilTab(lembretes, sessoes, config);

        ToggleButton pAgenda = pilula("Agenda", Feather.CALENDAR, agenda.getContent());
        pTimer[0] = pilula("Timer", Feather.CLOCK, timer.getContent());
        ToggleButton pTecnicas = pilula("Técnicas", Feather.STAR, tecnicas.getContent());

        // avatar com a inicial do nome: abre o Perfil (faz parte do mesmo grupo das pílulas)
        Label inicial = new Label(PerfilTab.inicial(config.nome()));
        inicial.getStyleClass().add("avatar");
        config.aoMudar(() -> inicial.setText(PerfilTab.inicial(config.nome())));
        ToggleButton pPerfil = new ToggleButton(null, inicial);
        pPerfil.getStyleClass().add("avatar-botao");
        pPerfil.setToggleGroup(abas);
        pPerfil.setUserData(perfil.getContent());
        pPerfil.setFocusTraversable(false);
        pPerfil.setTooltip(new javafx.scene.control.Tooltip("Perfil e configurações"));

        abas.selectedToggleProperty().addListener((o, antiga, nova) -> {
            if (nova == null) { // sempre uma pílula ativa
                antiga.setSelected(true);
                return;
            }
            mostrar((Node) nova.getUserData());
        });
        pAgenda.setSelected(true);

        // ---- barra superior ----
        FontIcon iconeLogo = new FontIcon(Feather.ACTIVITY);
        iconeLogo.getStyleClass().add("logo-icone");
        StackPane logo = new StackPane(iconeLogo);
        logo.getStyleClass().add("logo");
        Label nome = new Label("taskGen");
        nome.getStyleClass().add("logo-nome");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox pilulas = new HBox(6, pAgenda, pTimer[0], pTecnicas);
        pilulas.setAlignment(Pos.CENTER_LEFT);
        HBox.setMargin(pPerfil, new javafx.geometry.Insets(0, 0, 0, 8));
        HBox topo = new HBox(12, logo, nome, espaco, pilulas, pPerfil);
        if (TimerService.DEV) {
            Label dev = new Label("DEV · 25 min = 10 s");
            dev.getStyleClass().add("selo");
            topo.getChildren().add(2, dev);
        }
        topo.setAlignment(Pos.CENTER_LEFT);
        topo.getStyleClass().add("topo");

        VBox.setVgrow(area, Priority.ALWAYS);
        VBox moldura = new VBox(topo, area);
        moldura.getStyleClass().add("moldura");
        raiz.getChildren().add(moldura);
        raiz.getStyleClass().add("raiz");

        Scene scene = new Scene(raiz, 1280, 800);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        // Ctrl+N: Criador rápido, de qualquer aba
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), () -> {
            pAgenda.setSelected(true);
            agenda.abrirCriadorRapido();
        });
        // Ctrl+Z: desfaz a última conclusão de tarefa
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN),
                () -> fluxo.desfazer());

        stage.setTitle("taskGen " + Versao.atual());
        stage.setScene(scene);
        stage.show();
    }

    private ToggleButton pilula(String texto, Ikon icone, Node conteudo) {
        ToggleButton b = new ToggleButton(texto, new FontIcon(icone));
        b.getStyleClass().add("pilula");
        b.setToggleGroup(abas);
        b.setUserData(conteudo);
        b.setFocusTraversable(false);
        return b;
    }

    private void mostrar(Node conteudo) {
        area.getChildren().setAll(conteudo);
        conteudo.setOpacity(0);
        FadeTransition f = new FadeTransition(Duration.millis(160), conteudo);
        f.setToValue(1);
        f.play();
    }

    @Override
    public void stop() {
        if (timerService != null) timerService.parar(); // guarda os minutos de um bloco em andamento
        FluxoFoco.limparAlertas();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

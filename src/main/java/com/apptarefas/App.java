package com.apptarefas;

import com.apptarefas.persistencia.Armazenamento;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.MateriaService;
import com.apptarefas.service.ConfiguracaoService;
import com.apptarefas.service.SchedulerService;
import com.apptarefas.service.SessaoService;
import com.apptarefas.service.SomService;
import com.apptarefas.service.TimerService;
import com.apptarefas.view.AgendaTab;
import com.apptarefas.view.CalendarioTab;
import com.apptarefas.view.FluxoFoco;
import com.apptarefas.view.JanelaSemana;
import com.apptarefas.view.PerfilTab;
import com.apptarefas.view.TecnicasTab;
import com.apptarefas.view.Tema;
import com.apptarefas.view.TimerTab;
import com.apptarefas.view.Toast;
import javafx.application.Application;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.geometry.Insets;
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
        Tema.carregarFontes();

        // ---- dados (~/.taskgen) ----
        Armazenamento.migrarArquivosAntigos();
        ConfiguracaoService config = new ConfiguracaoService();
        Runnable janela = () -> SchedulerService.definirJanelaPadrao(config.horaInicio(), config.horaFim());
        janela.run();
        config.aoMudar(janela);
        Tema.definir(config.temaEscuro());
        config.aoMudar(() -> Tema.definir(config.temaEscuro()));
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

        CalendarioTab semana = new CalendarioTab(stage, lembretes, materias, sessoes, config,
                toast, fluxo::comecarDireto);
        HBox moldura = new HBox();
        JanelaSemana janelaSemana = new JanelaSemana(raiz, moldura, semana);
        AgendaTab agenda = new AgendaTab(lembretes, sessoes, streak, config, semana, janelaSemana::abrir,
                fluxo::comecarDireto);
        TimerTab timer = new TimerTab(timerService, sessoes, lembretes, som, fluxo::escolherNoTimer);
        TecnicasTab tecnicas = new TecnicasTab(timerService.tecnicaProperty(), streak, sessoes, fluxo::usarTecnica);
        PerfilTab perfil = new PerfilTab(lembretes, sessoes, config, som);

        ToggleButton pAgenda = item("Agenda", Feather.CALENDAR, agenda.getContent());
        pTimer[0] = item("Timer", Feather.CLOCK, timer.getContent());
        ToggleButton pTecnicas = item("Técnicas", Feather.BOOK_OPEN, tecnicas.getContent());

        // rodapé: as duas entradas mostram o Perfil (Configurações é uma seção dele)
        ToggleButton pConfig = item("Configurações", Feather.SETTINGS, perfil.getContent());
        Label inicial = new Label();
        inicial.getStyleClass().addAll("avatar", "avatar-pequeno");
        ToggleButton pPerfil = new ToggleButton(null, inicial);
        Runnable textoPerfil = () -> {
            inicial.setText(PerfilTab.inicial(config.nome()));
            pPerfil.setText(config.nome().isEmpty() ? "Perfil" : config.nome());
        };
        config.aoMudar(textoPerfil);
        textoPerfil.run();
        configurarItem(pPerfil, perfil.getContent());

        abas.selectedToggleProperty().addListener((o, antiga, nova) -> {
            if (nova == null) { // sempre um item ativo
                antiga.setSelected(true);
                return;
            }
            janelaSemana.fechar(); // ex.: "Começar" num bloco leva ao Timer
            area.getChildren().setAll((Node) nova.getUserData());
        });
        pConfig.setOnAction(e -> perfil.irParaConfiguracoes());
        pPerfil.setOnAction(e -> perfil.irParaTopo());
        pAgenda.setSelected(true);

        // ---- barra lateral ----
        FontIcon iconeLogo = new FontIcon(Feather.ACTIVITY);
        iconeLogo.getStyleClass().add("logo-icone");
        Label logo = new Label("taskGen", iconeLogo);
        logo.getStyleClass().add("logo");
        VBox itens = new VBox(4, pAgenda, pTimer[0], pTecnicas);
        Region espaco = new Region();
        VBox.setVgrow(espaco, Priority.ALWAYS);
        VBox rodape = new VBox(pPerfil);
        rodape.getStyleClass().add("navegacao-rodape");
        VBox navegacao = new VBox(logo, itens, espaco, pConfig, rodape);
        if (TimerService.DEV) {
            Label dev = new Label("DEV · 25 min = 10 s");
            dev.getStyleClass().add("selo");
            navegacao.getChildren().add(2, dev);
            VBox.setMargin(dev, new Insets(16, 0, 0, 12));
        }
        navegacao.getStyleClass().add("navegacao");

        HBox.setHgrow(area, Priority.ALWAYS);
        area.setMinSize(0, 0);
        moldura.getChildren().addAll(navegacao, area);
        moldura.getStyleClass().add("moldura");
        raiz.getChildren().add(moldura);
        raiz.getStyleClass().add("raiz");

        Scene scene = new Scene(raiz, 1280, 800);
        Tema.vestir(scene);

        // Ctrl+N: Criador rápido, de qualquer aba
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), () -> {
            pAgenda.setSelected(true);
            semana.abrirCriadorRapido();
        });
        // Ctrl+Z: desfaz a última conclusão de tarefa
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN),
                () -> fluxo.desfazer());

        stage.setTitle("taskGen " + Versao.atual());
        stage.setScene(scene);
        stage.setMinWidth(960);
        stage.setMinHeight(640);
        stage.show();
    }

    private ToggleButton item(String texto, Ikon icone, Node conteudo) {
        ToggleButton b = new ToggleButton(texto, new FontIcon(icone));
        configurarItem(b, conteudo);
        return b;
    }

    private void configurarItem(ToggleButton b, Node conteudo) {
        b.getStyleClass().add("navegacao-item");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setToggleGroup(abas);
        b.setUserData(conteudo);
        b.setFocusTraversable(false);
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

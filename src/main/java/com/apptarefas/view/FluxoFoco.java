package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.SessaoFoco;
import com.apptarefas.model.SessaoFoco.Resultado;
import com.apptarefas.model.Sugestao;
import com.apptarefas.model.Tecnica;
import com.apptarefas.service.LembreteService;
import com.apptarefas.service.MateriaService;
import com.apptarefas.service.SchedulerService;
import com.apptarefas.service.SessaoService;
import com.apptarefas.service.SomService;
import com.apptarefas.service.SugestaoService;
import com.apptarefas.service.TimerService;
import com.apptarefas.service.TimerService.FimDeFoco;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Liga as abas num fluxo só: Técnica → Tarefa → Timer → Conclusão.
 * Escuta o {@link TimerService} e usa os services para registrar sessões e concluir tarefas;
 * aqui ficam só as decisões de tela (qual modal abrir, toast, desfazer).
 */
public class FluxoFoco {

    private enum Modo { USAR, VINCULAR, TROCAR }

    private final Stage stage;
    private final TimerService timer;
    private final LembreteService lembretes;
    private final MateriaService materias;
    private final SessaoService sessoes;
    private final SugestaoService sugestoes = new SugestaoService();
    private final Toast toast;
    private final SomService som;
    private final Runnable irParaTimer;
    private Runnable desfazer;

    public FluxoFoco(Stage stage, TimerService timer, LembreteService lembretes, MateriaService materias,
                     SessaoService sessoes, SomService som, Toast toast, Runnable irParaTimer) {
        this.som = som;
        this.stage = stage;
        this.timer = timer;
        this.lembretes = lembretes;
        this.materias = materias;
        this.sessoes = sessoes;
        this.toast = toast;
        this.irParaTimer = irParaTimer;
        timer.onFimFoco(this::aoTerminarFoco);
        timer.onFimPausa(this::aoTerminarPausa);
    }

    private void aoTerminarPausa() {
        Alertas.tocarFimPausa(som.volumeParaTocar());
        if (!stage.isFocused()) Alertas.notificar("⏰ Pausa acabou", "Hora de voltar ao foco");
    }

    // ---------- entradas ----------

    /** Aba Técnicas → "Usar". */
    public void usarTecnica(Tecnica tecnica) {
        escolher(tecnica, Modo.USAR);
    }

    /** Aba Timer → "Vincular uma tarefa" ou "Trocar tarefa". */
    public void escolherNoTimer() {
        escolher(timer.tecnicaProperty().get(), timer.tarefaProperty().get() == null ? Modo.VINCULAR : Modo.TROCAR);
    }

    /** Calendário → "▶ Começar" num evento de estudo: pula o modal e usa a técnica do evento. */
    public void comecarDireto(Lembrete tarefa) {
        Tecnica t = tarefa.getTecnica() != null ? tarefa.getTecnica()
                : SchedulerService.tecnicaPara(tarefa.getTipo(), tarefa.getDuracao());
        if (timer.tecnicaProperty().get() != t) timer.configurar(t);
        timer.vincular(tarefa);
        timer.comecarFoco();
        irParaTimer.run();
    }

    /** Ctrl+Z: desfaz a última conclusão (enquanto o aviso está na tela). */
    public boolean desfazer() {
        if (desfazer == null) return false;
        Runnable acao = desfazer;
        desfazer = null;
        acao.run();
        toast.esconder();
        Label msg = new Label("↩ Conclusão desfeita");
        msg.getStyleClass().add("toast-texto");
        toast.mostrar(Duration.seconds(2.5), null, msg);
        return true;
    }

    private void escolher(Tecnica tecnica, Modo modo) {
        Optional<EscolherTarefaDialog.Escolha> escolha =
                new EscolherTarefaDialog(stage, tecnica, lembretes, materias).mostrar();
        if (escolha.isEmpty()) return;
        Lembrete tarefa = escolha.get().tarefa();
        switch (modo) {
            case USAR -> {
                if (timer.tecnicaProperty().get() != tecnica) timer.configurar(tecnica);
                timer.vincular(tarefa);
                timer.comecarFoco();
            }
            case VINCULAR -> {
                // o que já foi focado passa a contar para a tarefa escolhida
                timer.transferirPara(tarefa);
                if (!timer.rodandoProperty().get()) {
                    if (timer.faseProperty().get() == TimerService.Fase.FOCO) timer.alternar();
                    else timer.comecarFoco();
                }
            }
            case TROCAR -> {
                timer.vincular(tarefa);
                timer.comecarFoco();
            }
        }
        irParaTimer.run();
    }

    // ---------- fim de um bloco de foco ----------

    private void aoTerminarFoco(FimDeFoco fim) {
        if (fim.minutos() < 1) return;
        Lembrete tarefa = fim.tarefa();
        // registra já (os minutos não se perdem mesmo se o app fechar com o modal aberto)
        SessaoFoco sessao = SessaoFoco.nova(tarefa != null ? tarefa.getId() : null, fim.tecnica(),
                fim.inicio(), fim.fim(), fim.minutos(),
                fim.interrompida() ? Resultado.INTERROMPIDA : tarefa == null ? Resultado.CONCLUIDA : Resultado.DEPOIS);
        sessoes.registrar(sessao);
        if (fim.interrompida()) return;
        // o modal espera resposta; não pode abrir dentro do tique da animação
        Platform.runLater(() -> perguntar(fim, sessao));
    }

    private void perguntar(FimDeFoco fim, SessaoFoco sessao) {
        Lembrete tarefa = fim.tarefa() != null && !fim.tarefa().isFeito() ? fim.tarefa() : null;
        Alertas.tocarFimFoco(som.volumeParaTocar());
        if (!stage.isFocused()) {
            Alertas.notificar("🎉 Sessão concluída!", fim.minutos() + " min de foco"
                    + (tarefa != null ? " em " + EscolherTarefaDialog.semEmojiInicial(tarefa.getTitulo()) : ""));
        }
        FimSessaoDialog.Resposta resposta = new FimSessaoDialog(stage, fim.minutos(), tarefa).mostrar();
        if (tarefa == null) return;
        switch (resposta) {
            case CONCLUIR -> {
                sessoes.definirResultado(sessao.id(), Resultado.CONCLUIDA);
                concluir(tarefa, sessao, fim.tecnica());
            }
            case MAIS_UM -> {
                sessoes.definirResultado(sessao.id(), Resultado.CONTINUAR);
                timer.maisUmCiclo();
            }
            case DEPOIS -> { /* já registrada como DEPOIS; a tarefa continua aberta */ }
        }
    }

    private void concluir(Lembrete tarefa, SessaoFoco sessao, Tecnica tecnica) {
        Runnable desfazerConclusao = lembretes.concluir(tarefa, LocalDateTime.now());
        if (timer.tarefaProperty().get() == tarefa) timer.vincular(null);
        desfazer = () -> {
            desfazerConclusao.run();
            sessoes.definirResultado(sessao.id(), Resultado.DEPOIS);
            if (timer.tarefaProperty().get() == null && !timer.rodandoProperty().get()) timer.vincular(tarefa);
        };

        Label feito = new Label("Tarefa concluída ✅");
        feito.getStyleClass().add("toast-texto");
        Button botaoDesfazer = new Button("Desfazer");
        botaoDesfazer.getStyleClass().addAll("flat", "toast-acao");
        botaoDesfazer.setTooltip(new javafx.scene.control.Tooltip("Ctrl+Z"));
        botaoDesfazer.setOnAction(e -> desfazer());
        HBox linha1 = linhaToast(feito, botaoDesfazer);

        Optional<Sugestao> proxima = sugestoes.sugerir(tecnica, lembretes.todas(), LocalDateTime.now())
                .stream().findFirst();
        if (proxima.isEmpty()) {
            toast.mostrar(Duration.seconds(8), () -> desfazer = null, linha1);
            return;
        }
        Lembrete prox = proxima.get().tarefa();
        Label sugestao = new Label("Próxima sugestão: " + EscolherTarefaDialog.semEmojiInicial(prox.getTitulo()));
        sugestao.getStyleClass().add("toast-sugestao");
        sugestao.setTextOverrun(OverrunStyle.ELLIPSIS);
        sugestao.setMaxWidth(300);
        Button continuar = new Button("Continuar focando", new FontIcon(Feather.PLAY));
        continuar.getStyleClass().addAll("accent", "botao-pequeno");
        continuar.setOnAction(e -> {
            toast.esconder();
            timer.vincular(prox);
            timer.comecarFoco();
            irParaTimer.run();
        });
        toast.mostrar(Duration.seconds(12), () -> desfazer = null, linha1, linhaToast(sugestao, continuar));
    }

    /** Amostra do som (ao mexer no volume na aba Timer). */
    public static void testarSom(double volume) {
        Alertas.tocarFimPausa(volume);
    }

    /** Remove o ícone de notificação ao fechar o app. */
    public static void limparAlertas() {
        Alertas.limpar();
    }

    private static HBox linhaToast(Label texto, Button acao) {
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox linha = new HBox(14, texto, espaco, acao);
        linha.setAlignment(Pos.CENTER_LEFT);
        return linha;
    }
}

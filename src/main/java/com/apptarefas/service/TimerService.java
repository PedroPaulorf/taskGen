package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Tecnica;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * Relógio das técnicas (Pomodoro, Kaizen, Flowtime).
 * Não sabe nada de telas: avisa por {@link #onFimFoco(Consumer)} quando um bloco de foco termina
 * ou é interrompido, e quem ouve decide o que registrar.
 */
public class TimerService {

    public enum Fase { FOCO, PAUSA }

    /**
     * Um bloco de foco que terminou.
     *
     * @param tarefa       tarefa vinculada (null = foco livre)
     * @param interrompida true se foi cortado no meio (Resetar, trocar técnica/tarefa, fechar o app)
     */
    public record FimDeFoco(Tecnica tecnica, Lembrete tarefa, LocalDateTime inicio, LocalDateTime fim,
                            int minutos, boolean interrompida) {
    }

    /** Modo de teste: -Dtaskgen.dev=true ou variável TASKGEN_DEV=1 → 25 min passam em 10 s. */
    public static final boolean DEV = Boolean.getBoolean("taskgen.dev")
            || "1".equals(System.getenv("TASKGEN_DEV")) || "true".equalsIgnoreCase(System.getenv("TASKGEN_DEV"));
    private static final int INTERVALO_MS = DEV ? 100 : 1000;
    private static final int PASSO_SEG = DEV ? 15 : 1;

    private final Timeline timeline = new Timeline(new KeyFrame(Duration.millis(INTERVALO_MS), e -> tick()));
    private final IntSupplier metaKaizen;
    private final IntSupplier streakKaizen;
    private final List<Consumer<FimDeFoco>> ouvintesFim = new CopyOnWriteArrayList<>();
    private final List<Runnable> ouvintesFimPausa = new CopyOnWriteArrayList<>();

    private final ObjectProperty<Tecnica> tecnica = new SimpleObjectProperty<>(Tecnica.POMODORO);
    private final ObjectProperty<Fase> fase = new SimpleObjectProperty<>(Fase.FOCO);
    private final ObjectProperty<Lembrete> tarefa = new SimpleObjectProperty<>();
    private final IntegerProperty segundos = new SimpleIntegerProperty();
    private final BooleanProperty rodando = new SimpleBooleanProperty(false);
    private final StringProperty info = new SimpleStringProperty("");
    /** Duração total da fase atual em segundos (0 no foco do Flowtime, que é crescente). */
    private final IntegerProperty total = new SimpleIntegerProperty();

    private int ciclosPomodoro = 0;
    /** Segundos focados no bloco atual (ainda não registrados). */
    private int segundosFocados = 0;
    private LocalDateTime inicioBloco;
    /** "Mais um ciclo": ao acabar a pausa, o foco seguinte começa sozinho. */
    private boolean continuarAposPausa;

    /**
     * @param metaKaizen   meta de hoje do Kaizen, em minutos
     * @param streakKaizen dias seguidos do Kaizen (só para o texto)
     */
    public TimerService(IntSupplier metaKaizen, IntSupplier streakKaizen) {
        this.metaKaizen = metaKaizen;
        this.streakKaizen = streakKaizen;
        timeline.setCycleCount(Animation.INDEFINITE);
        configurar(Tecnica.POMODORO);
    }

    // ---------- API pública ----------

    public void onFimFoco(Consumer<FimDeFoco> ouvinte) {
        ouvintesFim.add(ouvinte);
    }

    /** Chamado quando uma pausa chega ao fim sozinha (não quando é pulada). */
    public void onFimPausa(Runnable ouvinte) {
        ouvintesFimPausa.add(ouvinte);
    }

    /** Troca de técnica (o que já foi focado no bloco atual é registrado como interrompido). */
    public void configurar(Tecnica nova) {
        encerrarBlocoInterrompido();
        pausar();
        tecnica.set(nova);
        ciclosPomodoro = 0;
        continuarAposPausa = false;
        iniciarFoco();
    }

    /** Vincula uma tarefa (ou null = foco livre). Minutos já focados ficam com a tarefa anterior. */
    public void vincular(Lembrete nova) {
        if (nova == tarefa.get()) return;
        encerrarBlocoInterrompido();
        tarefa.set(nova);
    }

    /** Troca a tarefa sem cortar o bloco atual: os minutos já focados passam a contar para a nova. */
    public void transferirPara(Lembrete nova) {
        tarefa.set(nova);
    }

    /** Começa um bloco de foco novo agora (pula a pausa, se estiver nela). */
    public void comecarFoco() {
        encerrarBlocoInterrompido();
        pausar();
        continuarAposPausa = false;
        iniciarFoco();
        iniciar();
    }

    /** "Mais um ciclo": faz a pausa (se houver) e emenda outro foco automaticamente. */
    public void maisUmCiclo() {
        continuarAposPausa = fase.get() == Fase.PAUSA;
        iniciar();
    }

    /** Botão principal: Iniciar / Pausar (ou Parar, no foco do Flowtime). */
    public void alternar() {
        if (!rodando.get()) {
            iniciar();
        } else if (isFlowtimeFoco()) {
            pararFlowtime();
        } else {
            pausar();
        }
    }

    public void pausarSeRodando() {
        pausar();
    }

    public void resetar() {
        encerrarBlocoInterrompido();
        pausar();
        continuarAposPausa = false;
        iniciarFoco();
    }

    /** Ao fechar o app: guarda o que foi focado e para o relógio. */
    public void parar() {
        encerrarBlocoInterrompido();
        timeline.stop();
    }

    public String textoBotao() {
        if (!rodando.get()) return "Iniciar";
        return isFlowtimeFoco() ? "Parar" : "Pausar";
    }

    /** Intervalo de cada tique (1 s, ou 100 ms no modo de teste). */
    public int intervaloMs() {
        return INTERVALO_MS;
    }

    // ---------- Regras ----------

    private boolean isFlowtimeFoco() {
        return tecnica.get() == Tecnica.FLOWTIME && fase.get() == Fase.FOCO;
    }

    private void iniciar() {
        rodando.set(true);
        timeline.play();
    }

    private void pausar() {
        timeline.stop();
        rodando.set(false);
    }

    private void iniciarFoco() {
        fase.set(Fase.FOCO);
        switch (tecnica.get()) {
            case POMODORO -> {
                segundos.set(25 * 60);
                info.set("ciclo " + (ciclosPomodoro % 4 + 1) + "/4");
            }
            case KAIZEN -> {
                segundos.set(metaKaizen.getAsInt() * 60);
                info.set(textoKaizen());
            }
            case FLOWTIME -> {
                segundos.set(0);
                info.set("Foque o quanto quiser e clique em Parar");
            }
        }
        total.set(segundos.get());
    }

    private void iniciarPausa(int minutos, String mensagem) {
        fase.set(Fase.PAUSA);
        segundos.set(minutos * 60);
        total.set(minutos * 60);
        info.set(mensagem);
    }

    private void tick() {
        if (fase.get() == Fase.FOCO) {
            if (segundosFocados == 0) inicioBloco = LocalDateTime.now();
            segundosFocados += isFlowtimeFoco() ? PASSO_SEG : Math.min(PASSO_SEG, segundos.get());
        }
        if (isFlowtimeFoco()) {
            segundos.set(segundos.get() + PASSO_SEG);
            return;
        }
        segundos.set(Math.max(0, segundos.get() - PASSO_SEG));
        if (segundos.get() <= 0) fimDaFase();
    }

    private void fimDaFase() {
        pausar();
        if (fase.get() == Fase.PAUSA) {
            iniciarFoco();
            if (continuarAposPausa) {
                continuarAposPausa = false;
                iniciar();
            }
            ouvintesFimPausa.forEach(Runnable::run);
            return;
        }
        FimDeFoco fim = fecharBloco(false);
        switch (tecnica.get()) {
            case POMODORO -> {
                ciclosPomodoro++;
                boolean longa = ciclosPomodoro % 4 == 0;
                iniciarPausa(longa ? 15 : 5, longa ? "Pausa longa! 4 ciclos concluídos" : "Pausa curta");
            }
            case KAIZEN -> {
                avisar(fim);      // registra a sessão antes, para a nova meta já valer
                iniciarFoco();
                info.set("Meta de hoje cumprida! " + textoKaizen());
                return;
            }
            default -> iniciarFoco();
        }
        avisar(fim);
    }

    private void pararFlowtime() {
        pausar();
        FimDeFoco fim = fecharBloco(false);
        int minutosFocados = segundos.get() / 60;
        int pausa = calcularPausaFlowtime(minutosFocados);
        iniciarPausa(pausa, "Você focou " + minutosFocados + " min → pausa de " + pausa + " min");
        avisar(fim);
    }

    /** Até 25 min → 5; de 25 a 50 → 8; mais de 50 → 15. */
    static int calcularPausaFlowtime(int minutosFocados) {
        if (minutosFocados <= 25) return 5;
        if (minutosFocados <= 50) return 8;
        return 15;
    }

    private void encerrarBlocoInterrompido() {
        if (segundosFocados <= 0 || fase.get() != Fase.FOCO) {
            segundosFocados = 0;
            return;
        }
        avisar(fecharBloco(true));
    }

    private FimDeFoco fecharBloco(boolean interrompida) {
        LocalDateTime inicio = inicioBloco != null ? inicioBloco : LocalDateTime.now();
        FimDeFoco fim = new FimDeFoco(tecnica.get(), tarefa.get(), inicio, LocalDateTime.now(),
                segundosFocados / 60, interrompida);
        segundosFocados = 0;
        inicioBloco = null;
        return fim;
    }

    private void avisar(FimDeFoco fim) {
        ouvintesFim.forEach(o -> o.accept(fim));
    }

    private String textoKaizen() {
        int streak = streakKaizen.getAsInt();
        return "🔥 Streak: " + streak + (streak == 1 ? " dia" : " dias")
                + "  •  Meta: " + metaKaizen.getAsInt() + " min";
    }

    // ---------- Propriedades ----------

    public ObjectProperty<Tecnica> tecnicaProperty() { return tecnica; }
    public ObjectProperty<Fase> faseProperty() { return fase; }
    public ObjectProperty<Lembrete> tarefaProperty() { return tarefa; }
    public IntegerProperty segundosProperty() { return segundos; }
    public BooleanProperty rodandoProperty() { return rodando; }
    public StringProperty infoProperty() { return info; }
    public IntegerProperty totalProperty() { return total; }
}

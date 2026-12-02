package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.SessaoFoco;
import com.apptarefas.model.SessaoFoco.Resultado;
import com.apptarefas.model.Tecnica;
import com.apptarefas.persistencia.RepositorioEmMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SessaoServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 10);

    private RepositorioEmMemoria<SessaoFoco> repo;
    private LembreteService lembretes;
    private SessaoService service;

    @BeforeEach
    void preparar() {
        repo = new RepositorioEmMemoria<>();
        lembretes = new LembreteService(new RepositorioEmMemoria<>());
        service = new SessaoService(repo, lembretes, null);
    }

    private SessaoFoco sessao(LocalDate dia, int minutos, Resultado r) {
        return sessao(dia, minutos, r, null, Tecnica.POMODORO);
    }

    private SessaoFoco sessao(LocalDate dia, int minutos, Resultado r, String tarefaId, Tecnica t) {
        LocalDateTime inicio = dia.atTime(9, 0);
        return SessaoFoco.nova(tarefaId, t, inicio, inicio.plusMinutes(minutos), minutos, r);
    }

    // ---------- minutos ----------

    @Test
    void minutosDoDiaSomaSoAqueleDia() {
        service.registrar(sessao(HOJE, 25, Resultado.DEPOIS));
        service.registrar(sessao(HOJE, 50, Resultado.CONCLUIDA));
        service.registrar(sessao(HOJE.minusDays(1), 40, Resultado.DEPOIS));
        assertEquals(75, service.minutosDoDia(HOJE));
        assertEquals(40, service.minutosDoDia(HOJE.minusDays(1)));
        assertEquals(0, service.minutosDoDia(HOJE.plusDays(1)));
    }

    @Test
    void sessaoDeMenosDe1MinutoNaoERegistrada() {
        assertFalse(service.registrar(sessao(HOJE, 0, Resultado.INTERROMPIDA)));
        assertTrue(service.todas().isEmpty());
        assertEquals(0, repo.salvamentos);
    }

    @Test
    void sessaoInterrompidaComMinutosERegistrada() {
        assertTrue(service.registrar(sessao(HOJE, 3, Resultado.INTERROMPIDA)));
        assertEquals(1, repo.listar().size());
        assertEquals(Resultado.INTERROMPIDA, repo.listar().get(0).resultado());
    }

    @Test
    void registrarSomaMinutosESessaoNaTarefa() {
        Lembrete t = new Lembrete("Lista", Prioridade.MEDIA);
        lembretes.adicionar(t);
        service.registrar(sessao(HOJE, 25, Resultado.DEPOIS, t.getId(), Tecnica.POMODORO));
        service.registrar(sessao(HOJE, 25, Resultado.CONTINUAR, t.getId(), Tecnica.POMODORO));
        assertEquals(50, t.getMinutosFocados());
        assertEquals(2, t.getSessoes());
        assertEquals(50, service.minutosNaTarefa(t.getId(), HOJE));
    }

    @Test
    void contaSessoesEMinutosPorTecnica() {
        service.registrar(sessao(HOJE, 25, Resultado.DEPOIS, null, Tecnica.POMODORO));
        service.registrar(sessao(HOJE, 25, Resultado.DEPOIS, null, Tecnica.POMODORO));
        service.registrar(sessao(HOJE, 70, Resultado.DEPOIS, null, Tecnica.FLOWTIME));
        assertEquals(2, service.sessoesDoDia(Tecnica.POMODORO, HOJE));
        assertEquals(50, service.minutosDoDia(Tecnica.POMODORO, HOJE));
        assertEquals(1, service.sessoesDoDia(Tecnica.FLOWTIME, HOJE));
        assertEquals(0, service.sessoesDoDia(Tecnica.KAIZEN, HOJE));
    }

    @Test
    void definirResultadoAtualizaASessaoSalva() {
        SessaoFoco s = sessao(HOJE, 25, Resultado.DEPOIS);
        service.registrar(s);
        service.definirResultado(s.id(), Resultado.CONCLUIDA);
        assertEquals(Resultado.CONCLUIDA, repo.listar().get(0).resultado());
    }

    @Test
    void avisaOuvintesAoRegistrar() {
        int[] avisos = {0};
        service.aoMudar(() -> avisos[0]++);
        service.registrar(sessao(HOJE, 10, Resultado.DEPOIS));
        service.registrar(sessao(HOJE, 0, Resultado.INTERROMPIDA)); // ignorada
        assertEquals(1, avisos[0]);
    }

    // ---------- streak do Kaizen ----------

    @Test
    void semSessoesStreakZeroEMeta5() {
        assertEquals(0, service.streakKaizen(HOJE));
        assertEquals(5, service.metaKaizen(HOJE));
    }

    @Test
    void diasSeguidosCumprindoAMetaContam() {
        service.registrar(sessao(HOJE.minusDays(2), 5, Resultado.DEPOIS)); // meta 5
        service.registrar(sessao(HOJE.minusDays(1), 6, Resultado.DEPOIS)); // meta 6
        service.registrar(sessao(HOJE, 7, Resultado.DEPOIS));              // meta 7
        assertEquals(3, service.streakKaizen(HOJE));
        assertEquals(7, service.metaKaizen(HOJE), "a meta de hoje foi a que acabou de ser cumprida");
    }

    @Test
    void hojeSemSessaoAindaNaoQuebraASequencia() {
        service.registrar(sessao(HOJE.minusDays(2), 25, Resultado.DEPOIS));
        service.registrar(sessao(HOJE.minusDays(1), 25, Resultado.DEPOIS));
        assertEquals(2, service.streakKaizen(HOJE));
        assertEquals(7, service.metaKaizen(HOJE));
    }

    @Test
    void pularUmDiaQuebraASequencia() {
        service.registrar(sessao(HOJE.minusDays(3), 25, Resultado.DEPOIS));
        service.registrar(sessao(HOJE.minusDays(2), 25, Resultado.DEPOIS));
        // ontem: nada
        service.registrar(sessao(HOJE, 25, Resultado.DEPOIS));
        assertEquals(1, service.streakKaizen(HOJE));
    }

    @Test
    void sessaoAbaixoDaMetaNaoContaOdia() {
        service.registrar(sessao(HOJE.minusDays(2), 10, Resultado.DEPOIS)); // meta 5 → ok
        service.registrar(sessao(HOJE.minusDays(1), 3, Resultado.DEPOIS));  // meta 6 → não
        service.registrar(sessao(HOJE.minusDays(1), 4, Resultado.DEPOIS));  // somadas não valem: é por sessão
        assertEquals(0, service.streakKaizen(HOJE));
        assertEquals(5, service.metaKaizen(HOJE));
    }

    @Test
    void viradaDeDia() {
        service.registrar(sessao(HOJE, 30, Resultado.DEPOIS));
        assertEquals(1, service.streakKaizen(HOJE));
        // amanhã, antes de focar: a sequência continua viva e a meta sobe
        assertEquals(1, service.streakKaizen(HOJE.plusDays(1)));
        assertEquals(6, service.metaKaizen(HOJE.plusDays(1)));
        // depois de amanhã sem ter focado amanhã: zera
        assertEquals(0, service.streakKaizen(HOJE.plusDays(2)));
        assertEquals(5, service.metaKaizen(HOJE.plusDays(2)));
    }

    @Test
    void recarregaSessoesSalvas() {
        service.registrar(sessao(HOJE, 25, Resultado.DEPOIS));
        SessaoService reaberto = new SessaoService(repo, lembretes, null);
        assertEquals(25, reaberto.minutosDoDia(HOJE));
        assertEquals(1, reaberto.streakKaizen(HOJE));
    }
}

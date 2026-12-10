package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Sugestao;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import com.apptarefas.persistencia.Json;
import com.apptarefas.persistencia.RepositorioEmMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Comportamento do vínculo evento ↔ sessões de preparação no LembreteService. */
class VinculoTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 1, 10, 0); // terça

    private RepositorioEmMemoria<Lembrete> repo;
    private LembreteService service;
    private Lembrete evento;
    private List<Lembrete> preps;

    @BeforeEach
    void preparar() {
        repo = new RepositorioEmMemoria<>();
        service = new LembreteService(repo);
        evento = new Lembrete("📢 Seminário", Prioridade.ALTA);
        evento.setTipo(TipoTarefa.APRESENTACAO);
        evento.agendar(LocalDate.of(2026, 12, 4), LocalTime.of(14, 0)); // sexta
        preps = new PreparacaoService().planejar(evento, 2, 50, 2, List.of(evento), AGORA);
        service.adicionarComPreparacoes(evento, preps);
    }

    @Test
    void progressoESeloPreparado() {
        assertEquals(new LembreteService.ProgressoPreparo(0, 2), service.progressoPreparo(evento));
        service.marcarFeito(preps.get(0), true, AGORA);
        assertEquals(1, service.progressoPreparo(evento).feitas());
        assertFalse(service.progressoPreparo(evento).preparado());
        service.marcarFeito(preps.get(1), true, AGORA);
        assertTrue(service.progressoPreparo(evento).preparado());
        assertEquals(evento, service.eventoDe(preps.get(0)).orElseThrow());
    }

    @Test
    void moverEventoReagendaMantendoAntecedencia() {
        LocalDateTime antigo = evento.getInicioDataHora();
        evento.agendar(LocalDate.of(2026, 12, 9), LocalTime.of(14, 0)); // quarta seguinte
        int fora = service.reagendarPreparacoes(evento, antigo, AGORA);
        assertEquals(0, fora);
        assertEquals(LocalDate.of(2026, 12, 7), preps.get(0).getDia());
        assertEquals(LocalDate.of(2026, 12, 8), preps.get(1).getDia());
    }

    @Test
    void reagendarNaoMexeNasConcluidas() {
        service.marcarFeito(preps.get(0), true, AGORA);
        LocalDate diaFeita = preps.get(0).getDia();
        LocalDateTime antigo = evento.getInicioDataHora();
        evento.agendar(LocalDate.of(2026, 12, 9), LocalTime.of(14, 0));
        service.reagendarPreparacoes(evento, antigo, AGORA);
        assertEquals(diaFeita, preps.get(0).getDia());
        assertTrue(preps.get(1).getDia().isBefore(LocalDate.of(2026, 12, 9)));
    }

    @Test
    void reagendarParaPertoDemaisDesagendaOQueNaoCabe() {
        LocalDateTime antigo = evento.getInicioDataHora();
        evento.agendar(AGORA.toLocalDate(), LocalTime.of(11, 0)); // hoje às 11h
        int fora = service.reagendarPreparacoes(evento, antigo, AGORA);
        assertEquals(1, fora);
        assertEquals(1, preps.stream().filter(l -> !l.isAgendado()).count());
    }

    @Test
    void excluirEventoComPreparacoesPendentes() {
        service.marcarFeito(preps.get(0), true, AGORA);
        service.removerEvento(evento, true);
        assertEquals(List.of(preps.get(0)), service.todas(), "só a concluída fica");
        assertNull(preps.get(0).getVinculadaA(), "e fica solta");
    }

    @Test
    void excluirSoOEventoSoltaAsSessoes() {
        service.remover(evento);
        assertEquals(2, service.todas().size());
        assertTrue(service.todas().stream().allMatch(l -> l.getVinculadaA() == null));
    }

    @Test
    void adicionarPreparacaoCriaMaisUma() {
        assertTrue(service.adicionarPreparacao(evento, AGORA).isPresent());
        assertEquals(3, service.preparacoesDe(evento).size());
    }

    @Test
    void apresentacaoEmSiNaoESugerida() {
        LocalDateTime quarta = LocalDateTime.of(2026, 12, 2, 8, 0);
        assertTrue(new SugestaoService().sugerir(Tecnica.KAIZEN, service.todas(), quarta).stream()
                .noneMatch(x -> x.tarefa() == evento), "a apresentação em si não é sugerida");
    }

    @Test
    void bonusDePreparacaoValeVintePontos() {
        Lembrete prova = new Lembrete("Prova", Prioridade.BAIXA);
        prova.setTipo(TipoTarefa.PROVA);
        prova.agendar(LocalDate.of(2026, 12, 2), LocalTime.of(8, 0));
        Lembrete sessao = PreparacaoService.novaSessao(prova, 60);
        sessao.setPrioridade(Prioridade.BAIXA);
        sessao.setCriadaEm(AGORA);
        Lembrete solta = PreparacaoService.novaSessao(prova, 60);
        solta.setPrioridade(Prioridade.BAIXA);
        solta.setCriadaEm(AGORA);
        solta.setVinculadaA(null);
        List<Sugestao> r = new SugestaoService().sugerir(Tecnica.KAIZEN, List.of(prova, sessao, solta), AGORA);
        Sugestao comBonus = r.stream().filter(x -> x.tarefa() == sessao).findFirst().orElseThrow();
        Sugestao semBonus = r.stream().filter(x -> x.tarefa() == solta).findFirst().orElseThrow();
        assertEquals(20, comBonus.pontos() - semBonus.pontos());
        assertEquals("📝 Prova em 1 dia", comBonus.motivo());
    }

    @Test
    void jsonAntigoSemVinculoCarrega() {
        Lembrete l = Json.gson().fromJson("{\"id\":\"a\",\"titulo\":\"t\"}", Lembrete.class);
        assertNull(l.getVinculadaA());
        assertTrue(service.preparacoesDe(l).isEmpty());
    }
}

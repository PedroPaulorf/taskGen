package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.SessaoFoco;
import com.apptarefas.model.Tecnica;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class EstatisticasServiceTest {

    // quinta-feira, 10 de dezembro de 2026 (semana começa no domingo, dia 6)
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 10);
    private final EstatisticasService est = new EstatisticasService();

    private static SessaoFoco sessao(Lembrete t, Tecnica tec, LocalDate dia, int hora, int min) {
        LocalDateTime ini = dia.atTime(hora, 0);
        return SessaoFoco.nova(t == null ? null : t.getId(), tec, ini, ini.plusMinutes(min), min,
                SessaoFoco.Resultado.CONTINUAR);
    }

    private static Lembrete tarefa(String titulo, String materia) {
        Lembrete l = new Lembrete(titulo, Prioridade.MEDIA);
        l.setMateria(materia);
        l.setCriadaEm(HOJE.minusDays(30).atStartOfDay());
        return l;
    }

    private static Lembrete concluida(String titulo, String materia, LocalDateTime quando) {
        Lembrete l = tarefa(titulo, materia);
        l.setFeito(true);
        l.setConcluidaEm(quando);
        return l;
    }

    @Test
    void semNadaTudoZerado() {
        EstatisticasService.Resumo r = est.resumo(List.of(), List.of(), HOJE);
        assertEquals(0, r.minutosTotais());
        assertEquals(0, r.mediaPorDiaMin());
        assertEquals(0, r.sequenciaAtual());
        assertNull(r.tecnicaMaisUsada());
        assertNull(r.materiaMaisEstudada());
        assertNull(r.horaMaisFoco());
        assertNull(r.estudandoDesde());
    }

    @Test
    void totaisSemanaEMedia() {
        Lembrete calc = tarefa("Cálculo", "Cálculo");
        List<SessaoFoco> s = List.of(
                sessao(calc, Tecnica.POMODORO, HOJE.minusDays(9), 9, 60),   // 1/12, primeira sessão
                sessao(calc, Tecnica.POMODORO, HOJE.minusDays(4), 9, 30),   // 6/12 (domingo, já é esta semana)
                sessao(calc, Tecnica.FLOWTIME, HOJE, 20, 60));
        EstatisticasService.Resumo r = est.resumo(s, List.of(calc), HOJE);
        assertEquals(150, r.minutosTotais());
        assertEquals(90, r.minutosSemana());
        assertEquals(15, r.mediaPorDiaMin()); // 150 min em 10 dias (1/12 a 10/12)
        assertEquals(3, r.diasEstudados());
    }

    @Test
    void sessoesFuturasSaoIgnoradas() {
        EstatisticasService.Resumo r = est.resumo(
                List.of(sessao(null, Tecnica.KAIZEN, HOJE.plusDays(1), 9, 40)), List.of(), HOJE);
        assertEquals(0, r.minutosTotais());
    }

    @Test
    void sequencias() {
        TreeSet<LocalDate> dias = new TreeSet<>(List.of(
                HOJE.minusDays(10), HOJE.minusDays(9), HOJE.minusDays(8), HOJE.minusDays(7), // 4 seguidos
                HOJE.minusDays(2), HOJE.minusDays(1)));                                      // 2 até ontem
        int[] r = EstatisticasService.sequencias(dias, HOJE);
        assertEquals(4, r[0]);
        assertEquals(2, r[1]); // hoje ainda sem foco não quebra
        dias.add(HOJE);
        assertEquals(3, EstatisticasService.sequencias(dias, HOJE)[1]);
        dias.remove(HOJE.minusDays(1));
        assertEquals(1, EstatisticasService.sequencias(dias, HOJE)[1]);
    }

    @Test
    void maisUsadosMelhorDiaEHorario() {
        Lembrete calc = tarefa("Cálculo", "Cálculo");
        Lembrete redes = tarefa("Redes", "Redes");
        List<SessaoFoco> s = List.of(
                sessao(calc, Tecnica.POMODORO, HOJE.minusDays(1), 9, 25),   // quarta
                sessao(calc, Tecnica.POMODORO, HOJE.minusDays(1), 10, 25),  // quarta
                sessao(redes, Tecnica.FLOWTIME, HOJE, 20, 90),              // quinta
                sessao(null, Tecnica.POMODORO, HOJE, 9, 25));               // foco livre, quinta
        EstatisticasService.Resumo r = est.resumo(s, List.of(calc, redes), HOJE);
        assertEquals(Tecnica.POMODORO, r.tecnicaMaisUsada()); // 3 sessões
        assertEquals("Redes", r.materiaMaisEstudada());       // 90 min > 50 min
        assertEquals(DayOfWeek.THURSDAY, r.melhorDiaSemana());
        assertEquals(20, r.horaMaisFoco());
    }

    @Test
    void concluidasTotalESemana() {
        List<Lembrete> t = new ArrayList<>(List.of(
                concluida("A", "Cálculo", HOJE.atTime(10, 0)),
                concluida("B", "Redes", HOJE.minusDays(4).atTime(8, 0)),   // domingo: conta na semana
                concluida("C", "Redes", HOJE.minusDays(5).atTime(8, 0)),   // sábado passado
                tarefa("pendente", "Redes")));
        EstatisticasService.Resumo r = est.resumo(List.of(), t, HOJE);
        assertEquals(3, r.concluidasTotal());
        assertEquals(2, r.concluidasSemana());
        assertEquals(HOJE.minusDays(30), r.estudandoDesde());
    }

    @Test
    void minutosDosUltimosDiasComZeros() {
        Map<LocalDate, Integer> m = est.minutosPorDia(List.of(
                sessao(null, Tecnica.POMODORO, HOJE, 9, 25),
                sessao(null, Tecnica.POMODORO, HOJE, 10, 25),
                sessao(null, Tecnica.POMODORO, HOJE.minusDays(13), 9, 30),
                sessao(null, Tecnica.POMODORO, HOJE.minusDays(14), 9, 99)), HOJE, 14);
        assertEquals(14, m.size());
        assertEquals(HOJE.minusDays(13), m.keySet().iterator().next());
        assertEquals(50, m.get(HOJE));
        assertEquals(30, m.get(HOJE.minusDays(13)));
        assertEquals(0, m.get(HOJE.minusDays(5)));
    }

    @Test
    void historicoOrdenadoFiltradoEBuscaSemAcento() {
        Lembrete antiga = concluida("📚 Estudo · Cálculo", "Cálculo", HOJE.minusDays(3).atTime(9, 0));
        Lembrete nova = concluida("📝 Lista de Redes", "Redes", HOJE.atTime(9, 0));
        Lembrete semData = tarefa("Velha", null);
        semData.setFeito(true);
        List<Lembrete> t = List.of(antiga, tarefa("pendente", "Cálculo"), nova, semData);

        assertEquals(List.of(nova, antiga, semData), est.concluidas(t, null, ""));
        assertEquals(List.of(antiga), est.concluidas(t, "cálculo", null));
        assertEquals(List.of(antiga), est.concluidas(t, null, "CALCULO"));
        assertEquals(List.of(nova), est.concluidas(t, "", "lista"));
        assertEquals(List.of("Cálculo", "Redes"), est.materiasConcluidas(t));
    }

    @Test
    void conclusaoAntigaUsaODiaAgendado() {
        Lembrete l = tarefa("antiga", null);
        l.setFeito(true);
        l.agendar(HOJE.minusDays(2), LocalTime.of(14, 0));
        assertEquals(HOJE.minusDays(2), EstatisticasService.diaDaConclusao(l));
    }

    @Test
    void rotulosDoHistorico() {
        assertEquals("Hoje", EstatisticasService.rotuloDoDia(HOJE, HOJE));
        assertEquals("Ontem", EstatisticasService.rotuloDoDia(HOJE.minusDays(1), HOJE));
        assertEquals("3 de dezembro", EstatisticasService.rotuloDoDia(HOJE.minusDays(7), HOJE));
        assertEquals("20 de novembro de 2025", EstatisticasService.rotuloDoDia(LocalDate.of(2025, 11, 20), HOJE));
        assertEquals("Sem data", EstatisticasService.rotuloDoDia(null, HOJE));
    }
}

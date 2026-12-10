package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PreparacaoServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 1, 10, 0); // terça
    private static final LocalDate SEXTA = LocalDate.of(2026, 12, 4);

    private final PreparacaoService service = new PreparacaoService();

    private static Lembrete evento(LocalDate dia, LocalTime hora) {
        Lembrete e = new Lembrete("🎤 Apresentação do seminário", Prioridade.ALTA);
        e.setTipo(TipoTarefa.APRESENTACAO);
        e.setMateria("História");
        e.setDuracao(60);
        e.agendar(dia, hora);
        return e;
    }

    private static Lembrete ocupado(LocalDate dia, LocalTime inicio, int dur) {
        Lembrete l = new Lembrete("ocupado", Prioridade.MEDIA);
        l.setDuracao(dur);
        l.agendar(dia, inicio);
        return l;
    }

    private static boolean sobrepoe(Lembrete a, Lembrete b) {
        return a.getInicioDataHora().isBefore(b.getFimDataHora()) && b.getInicioDataHora().isBefore(a.getFimDataHora());
    }

    @Test
    void sessoesEmDiasDistintosAntesDoEvento() {
        Lembrete ev = evento(SEXTA, LocalTime.of(14, 0));
        List<Lembrete> s = service.planejar(ev, 2, 50, 2, List.of(ev), AGORA);
        assertEquals(2, s.size());
        assertEquals(LocalDate.of(2026, 12, 2), s.get(0).getDia(), "quarta");
        assertEquals(LocalDate.of(2026, 12, 3), s.get(1).getDia(), "quinta");
    }

    @Test
    void tresSessoesEmTresDias() {
        Lembrete ev = evento(SEXTA, LocalTime.of(14, 0));
        List<Lembrete> s = service.planejar(ev, 3, 25, 3, List.of(ev), AGORA);
        assertEquals(3, new HashSet<>(s.stream().map(Lembrete::getDia).toList()).size());
        assertTrue(s.stream().allMatch(l -> l.getDia().isBefore(SEXTA)));
    }

    @Test
    void umaSessaoComecaNoPrimeiroDiaEscolhido() {
        Lembrete ev = evento(SEXTA, LocalTime.of(14, 0));
        List<Lembrete> s = service.planejar(ev, 1, 50, 3, List.of(ev), AGORA);
        assertEquals(LocalDate.of(2026, 12, 1), s.get(0).getDia(), "3 dias antes da sexta = terça");
    }

    @Test
    void sessoesVemPreenchidasELigadasAoEvento() {
        Lembrete ev = evento(SEXTA, LocalTime.of(14, 0));
        Lembrete s = service.planejar(ev, 1, 90, 2, List.of(ev), AGORA).get(0);
        assertEquals("📚 Preparar: 🎤 Apresentação do seminário", s.getTitulo());
        assertEquals(TipoTarefa.ESTUDO, s.getTipo());
        assertEquals("História", s.getMateria());
        assertEquals(ev.getId(), s.getVinculadaA());
        assertEquals(90, s.getDuracao());
        assertEquals(Tecnica.FLOWTIME, s.getTecnica());
        assertEquals(Tecnica.POMODORO, service.planejar(ev, 1, 25, 2, List.of(ev), AGORA).get(0).getTecnica());
    }

    @Test
    void nuncaDepoisDoInicioDoEventoNemNoPassado() {
        Lembrete ev = evento(SEXTA, LocalTime.of(8, 0));
        List<Lembrete> s = service.planejar(ev, 3, 90, 5, List.of(ev), AGORA);
        for (Lembrete l : s) {
            assertFalse(l.getFimDataHora().isAfter(ev.getInicioDataHora()));
            assertFalse(l.getInicioDataHora().isBefore(AGORA));
        }
    }

    @Test
    void naoSobrepoeNadaNemEntreSi() {
        Lembrete ev = evento(SEXTA, LocalTime.of(14, 0));
        List<Lembrete> existentes = new ArrayList<>(List.of(ev,
                ocupado(LocalDate.of(2026, 12, 2), LocalTime.of(7, 0), 8 * 60),
                ocupado(LocalDate.of(2026, 12, 3), LocalTime.of(7, 0), 3 * 60)));
        List<Lembrete> s = service.planejar(ev, 3, 90, 2, existentes, AGORA);
        List<Lembrete> todos = new ArrayList<>(existentes);
        todos.addAll(s);
        for (int i = 0; i < todos.size(); i++) {
            for (int j = i + 1; j < todos.size(); j++) {
                assertFalse(sobrepoe(todos.get(i), todos.get(j)), todos.get(i).getTitulo() + " x " + todos.get(j).getTitulo());
            }
        }
        assertEquals(LocalTime.of(15, 0), s.get(0).getInicio(), "quarta: logo depois do compromisso de 8h");
    }

    @Test
    void eventoAmanhaUsaOQueDerInclusiveNoDia() {
        Lembrete ev = evento(LocalDate.of(2026, 12, 2), LocalTime.of(10, 0)); // amanhã 10h
        List<Lembrete> s = service.planejar(ev, 3, 50, 3, List.of(ev), AGORA);
        assertEquals(3, s.size(), "hoje sobra o dia todo; amanhã cabe antes das 10h");
        assertTrue(s.stream().anyMatch(l -> l.getDia().equals(AGORA.toLocalDate())));
        assertTrue(s.stream().anyMatch(l -> l.getDia().equals(ev.getDia())), "usa a manhã do próprio dia");
        assertTrue(s.stream().allMatch(l -> !l.getFimDataHora().isAfter(ev.getInicioDataHora())));
    }

    @Test
    void eventoDaquiAPoucoCabeMenos() {
        Lembrete ev = evento(AGORA.toLocalDate(), LocalTime.of(11, 0)); // hoje, daqui a 1h
        List<Lembrete> s = service.planejar(ev, 3, 50, 2, List.of(ev), AGORA);
        assertEquals(1, s.size(), "só cabe uma sessão de 50 min antes das 11h");
        assertEquals(LocalTime.of(10, 0), s.get(0).getInicio());
    }

    @Test
    void semHorarioLivreNaoCriaNada() {
        Lembrete ev = evento(LocalDate.of(2026, 12, 3), LocalTime.of(7, 0));
        List<Lembrete> existentes = List.of(ev,
                ocupado(AGORA.toLocalDate(), LocalTime.of(10, 0), 12 * 60),
                ocupado(LocalDate.of(2026, 12, 2), LocalTime.of(7, 0), 15 * 60));
        assertTrue(service.planejar(ev, 2, 50, 2, existentes, AGORA).isEmpty());
    }

    @Test
    void eventoNoPassadoOuSemHorarioNaoCriaNada() {
        Lembrete passado = evento(LocalDate.of(2026, 11, 30), LocalTime.of(9, 0));
        assertTrue(service.planejar(passado, 2, 50, 2, List.of(), AGORA).isEmpty());
        Lembrete semHora = new Lembrete("x", Prioridade.MEDIA);
        assertTrue(service.planejar(semHora, 2, 50, 2, List.of(), AGORA).isEmpty());
    }

    @Test
    void espalharEscolhePrimeiroEVespera() {
        List<LocalDate> dias = List.of(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 3));
        assertEquals(List.of(dias.get(0), dias.get(2)), PreparacaoService.espalhar(dias, 2));
        assertEquals(List.of(dias.get(0)), PreparacaoService.espalhar(dias, 1));
        assertEquals(dias, PreparacaoService.espalhar(dias, 3));
    }
}

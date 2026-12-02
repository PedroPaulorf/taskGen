package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Sugestao;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cada teste isola uma regra: a tarefa base tem prioridade BAIXA, 60 min, tipo OUTRO,
 * sem data e criada agora — o que vale 0 pontos em qualquer técnica.
 */
class SugestaoServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 1, 10, 0); // terça
    private static final LocalDate HOJE = AGORA.toLocalDate();

    private final SugestaoService service = new SugestaoService();

    private static Lembrete tarefa(String titulo) {
        Lembrete l = new Lembrete(titulo, Prioridade.BAIXA);
        l.setDuracao(60);
        l.setTipo(TipoTarefa.OUTRO);
        l.setCriadaEm(AGORA);
        return l;
    }

    private static Lembrete prova(String materia, LocalDate dia) {
        Lembrete p = tarefa("Prova " + materia);
        p.setTipo(TipoTarefa.PROVA);
        p.setMateria(materia);
        p.agendar(dia, LocalTime.of(8, 0));
        return p;
    }

    private Sugestao unica(Tecnica tecnica, Lembrete alvo, Lembrete... outras) {
        List<Lembrete> todas = new java.util.ArrayList<>(List.of(outras));
        todas.add(alvo);
        return service.sugerir(tecnica, todas, AGORA).stream()
                .filter(s -> s.tarefa() == alvo).findFirst().orElseThrow();
    }

    // ---------- base ----------

    @Test
    void tarefaNeutraValeZero() {
        for (Tecnica t : Tecnica.values()) {
            Sugestao s = unica(t, tarefa("neutra"));
            assertEquals(0, s.pontos(), t.name());
            assertEquals("📌 Tarefa pendente", s.motivo());
        }
    }

    @Test
    void prioridadeAltaSoma30() {
        Lembrete l = tarefa("a");
        l.setPrioridade(Prioridade.ALTA);
        Sugestao s = unica(Tecnica.POMODORO, l);
        assertEquals(30, s.pontos());
        assertEquals("🔴 Prioridade alta", s.motivo());
    }

    @Test
    void prioridadeMediaSoma15() {
        Lembrete l = tarefa("m");
        l.setPrioridade(Prioridade.MEDIA);
        assertEquals(15, unica(Tecnica.POMODORO, l).pontos());
    }

    @Test
    void agendadaParaHojeSoma25() {
        Lembrete l = tarefa("hoje");
        l.agendar(HOJE, LocalTime.of(15, 0));
        Sugestao s = unica(Tecnica.POMODORO, l);
        assertEquals(25, s.pontos());
        assertEquals("📅 Para hoje", s.motivo());
    }

    @Test
    void atrasadaSoma20() {
        Lembrete l = tarefa("atrasada");
        l.agendar(HOJE.minusDays(2), LocalTime.of(15, 0));
        Sugestao s = unica(Tecnica.POMODORO, l);
        assertEquals(20, s.pontos());
        assertEquals("⏰ Atrasada há 2 dias", s.motivo());
    }

    @Test
    void amanhaSoma10EDepoisNada() {
        Lembrete amanha = tarefa("amanhã");
        amanha.agendar(HOJE.plusDays(1), LocalTime.of(9, 0));
        Lembrete depois = tarefa("depois");
        depois.agendar(HOJE.plusDays(2), LocalTime.of(9, 0));
        assertEquals(10, unica(Tecnica.POMODORO, amanha).pontos());
        assertEquals(0, unica(Tecnica.POMODORO, depois).pontos());
    }

    @Test
    void provaDaMesmaMateriaEm2DiasSoma22() {
        Lembrete l = tarefa("Revisar");
        l.setMateria("CG");
        Sugestao s = unica(Tecnica.POMODORO, l, prova("CG", HOJE.plusDays(2)));
        assertEquals(30 - 4 * 2, s.pontos());
        assertEquals("📝 Prova de CG em 2 dias", s.motivo());
    }

    @Test
    void provaHojeVale30EProvaEm7DiasVale2() {
        Lembrete a = tarefa("a");
        a.setMateria("Física");
        Lembrete b = tarefa("b");
        b.setMateria("Química");
        List<Sugestao> r = service.sugerir(Tecnica.POMODORO,
                List.of(a, b, prova("física", HOJE), prova("Química", HOJE.plusDays(7))), AGORA);
        assertEquals(30, r.stream().filter(s -> s.tarefa() == a).findFirst().orElseThrow().pontos());
        assertEquals(2, r.stream().filter(s -> s.tarefa() == b).findFirst().orElseThrow().pontos());
    }

    @Test
    void provaForaDaJanelaOuDeOutraMateriaNaoConta() {
        Lembrete l = tarefa("x");
        l.setMateria("CG");
        assertEquals(0, unica(Tecnica.POMODORO, l, prova("CG", HOJE.plusDays(8))).pontos());
        assertEquals(0, unica(Tecnica.POMODORO, l, prova("Cálculo", HOJE.plusDays(1))).pontos());
        assertEquals(0, unica(Tecnica.POMODORO, l, prova("CG", HOJE.minusDays(1))).pontos());
    }

    @Test
    void provaNuncaESugerida() {
        List<Sugestao> r = service.sugerir(Tecnica.POMODORO, List.of(prova("CG", HOJE)), AGORA);
        assertTrue(r.isEmpty());
    }

    @Test
    void tarefaEmAndamentoSoma10() {
        Lembrete l = tarefa("andamento");
        l.setMinutosFocados(25);
        Sugestao s = unica(Tecnica.POMODORO, l);
        assertEquals(10, s.pontos());
        assertEquals("▶ Em andamento (25 min)", s.motivo());
    }

    // ---------- Pomodoro ----------

    @Test
    void pomodoroGostaDe25a50Min() {
        for (int dur : new int[]{25, 40, 50}) {
            Lembrete l = tarefa("p" + dur);
            l.setDuracao(dur);
            Sugestao s = unica(Tecnica.POMODORO, l);
            assertEquals(25, s.pontos(), "duração " + dur);
            assertEquals("🎯 Ideal para Pomodoro (25–50 min)", s.motivo());
        }
        Lembrete curta = tarefa("15");
        curta.setDuracao(15);
        assertEquals(0, unica(Tecnica.POMODORO, curta).pontos());
    }

    @Test
    void pomodoroPerde10AcimaDe90Min() {
        Lembrete longa = tarefa("longa");
        longa.setDuracao(120);
        Lembrete limite = tarefa("90");
        limite.setDuracao(90);
        assertEquals(-10, unica(Tecnica.POMODORO, longa).pontos());
        assertEquals(0, unica(Tecnica.POMODORO, limite).pontos());
    }

    // ---------- Kaizen ----------

    @Test
    void kaizenGostaDeTarefaAdiadaHa3Dias() {
        Lembrete velha = tarefa("velha");
        velha.setCriadaEm(AGORA.minusDays(4));
        Sugestao s = unica(Tecnica.KAIZEN, velha);
        assertEquals(30, s.pontos());
        assertEquals("⏳ Adiada há 4 dias", s.motivo());

        Lembrete recente = tarefa("recente");
        recente.setCriadaEm(AGORA.minusDays(2));
        assertEquals(0, unica(Tecnica.KAIZEN, recente).pontos());
    }

    @Test
    void kaizenContaTarefaAtrasadaComoAdiada() {
        Lembrete l = tarefa("atrasada");
        l.agendar(HOJE.minusDays(1), LocalTime.of(9, 0));
        // +20 (atrasada) +30 (adiada)
        Sugestao s = unica(Tecnica.KAIZEN, l);
        assertEquals(50, s.pontos());
        assertEquals("⏳ Adiada há 1 dia", s.motivo());
    }

    @Test
    void kaizenGostaDeTarefaCurta() {
        Lembrete l = tarefa("curta");
        l.setDuracao(30);
        Sugestao s = unica(Tecnica.KAIZEN, l);
        assertEquals(10, s.pontos());
        assertEquals("🌱 Passo pequeno (até 30 min)", s.motivo());
    }

    // ---------- Flowtime ----------

    @Test
    void flowtimeGostaDeTarefaLonga() {
        Lembrete l = tarefa("longa");
        l.setDuracao(90);
        Sugestao s = unica(Tecnica.FLOWTIME, l);
        assertEquals(30, s.pontos());
        assertEquals("🌊 Bom para foco profundo", s.motivo());
    }

    @Test
    void flowtimeGostaDeEstudo() {
        Lembrete l = tarefa("estudo");
        l.setTipo(TipoTarefa.ESTUDO);
        assertEquals(15, unica(Tecnica.FLOWTIME, l).pontos());
    }

    @Test
    void flowtimePerde15EmTarefaCurta() {
        Lembrete l = tarefa("curta");
        l.setDuracao(25);
        assertEquals(-15, unica(Tecnica.FLOWTIME, l).pontos());
    }

    // ---------- soma, motivo e ordem ----------

    @Test
    void somaTodosOsFatoresEMotivoEOMaior() {
        Lembrete l = tarefa("Lista de CG");
        l.setPrioridade(Prioridade.MEDIA);          // +15
        l.setMateria("CG");
        l.setDuracao(50);                           // +25 (Pomodoro)
        l.agendar(HOJE, LocalTime.of(14, 0));       // +25
        Sugestao s = unica(Tecnica.POMODORO, l, prova("CG", HOJE.plusDays(1))); // +26
        assertEquals(15 + 25 + 25 + 26, s.pontos());
        assertEquals("📝 Prova de CG amanhã", s.motivo());
    }

    @Test
    void empateNoMotivoFicaComARegraQueVemAntes() {
        Lembrete l = tarefa("x");
        l.agendar(HOJE, LocalTime.of(14, 0)); // +25 "para hoje"
        l.setDuracao(40);                     // +25 pomodoro
        assertEquals("📅 Para hoje", unica(Tecnica.POMODORO, l).motivo());
    }

    @Test
    void ordenaPorPontuacaoDecrescente() {
        Lembrete baixa = tarefa("baixa");
        Lembrete media = tarefa("media");
        media.setPrioridade(Prioridade.MEDIA);
        Lembrete alta = tarefa("alta");
        alta.setPrioridade(Prioridade.ALTA);
        List<Sugestao> r = service.sugerir(Tecnica.POMODORO, List.of(baixa, media, alta), AGORA);
        assertEquals(List.of(alta, media, baixa), r.stream().map(Sugestao::tarefa).toList());
    }

    @Test
    void empateVaiParaAMaisProximaDeAgoraESemHorarioPorUltimo() {
        Lembrete semHora = tarefa("sem hora");
        semHora.setPrioridade(Prioridade.MEDIA);      // 15
        Lembrete longe = tarefa("longe");
        longe.agendar(HOJE.plusDays(3), LocalTime.of(9, 0));
        longe.setPrioridade(Prioridade.MEDIA);        // 15
        Lembrete perto = tarefa("perto");
        perto.agendar(HOJE.plusDays(2), LocalTime.of(9, 0));
        perto.setPrioridade(Prioridade.MEDIA);        // 15
        List<Sugestao> r = service.sugerir(Tecnica.POMODORO, List.of(semHora, longe, perto), AGORA);
        assertEquals(List.of(perto, longe, semHora), r.stream().map(Sugestao::tarefa).toList());
    }

    @Test
    void listaVaziaDevolveVazio() {
        assertTrue(service.sugerir(Tecnica.FLOWTIME, List.of(), AGORA).isEmpty());
    }

    @Test
    void tarefasConcluidasFicamDeFora() {
        Lembrete a = tarefa("a");
        a.setFeito(true);
        Lembrete b = tarefa("b");
        b.setFeito(true);
        assertTrue(service.sugerir(Tecnica.POMODORO, List.of(a, b), AGORA).isEmpty());

        Lembrete aberta = tarefa("aberta");
        assertEquals(List.of(aberta), service.sugerir(Tecnica.POMODORO, List.of(a, aberta, b), AGORA)
                .stream().map(Sugestao::tarefa).toList());
    }
}

package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import com.apptarefas.service.SchedulerService.Pedido;
import com.apptarefas.service.SchedulerService.Sugestao;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SchedulerServiceTest {

    // terça-feira, 1 de dezembro de 2026
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 1);
    private final SchedulerService scheduler = new SchedulerService();

    private static Lembrete evento(LocalDate dia, String inicio, int dur) {
        Lembrete l = new Lembrete("evento", Prioridade.MEDIA);
        l.agendar(dia, LocalTime.parse(inicio));
        l.setDuracao(dur);
        return l;
    }

    private static Lembrete prova(LocalDate dia, String inicio, String materia) {
        Lembrete l = evento(dia, inicio, 120);
        l.setTipo(TipoTarefa.PROVA);
        l.setMateria(materia);
        return l;
    }

    private static Pedido pedido(Prioridade p, int dur) {
        return new Pedido(TipoTarefa.TRABALHO, null, p, dur);
    }

    private Sugestao sugerir(Pedido p, List<Lembrete> ev, LocalDateTime agora) {
        return scheduler.sugerir(p, ev, agora).orElseThrow();
    }

    @Test
    void arredondaAgoraParaOProximoMultiploDe15() {
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 25), List.of(), HOJE.atTime(10, 7, 30));
        assertEquals(HOJE.atTime(10, 15), s.inicio());
        assertEquals(HOJE.atTime(10, 40), s.fim());
    }

    @Test
    void horarioExatoNaoEhArredondado() {
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 25), List.of(), HOJE.atTime(10, 15));
        assertEquals(HOJE.atTime(10, 15), s.inicio());
    }

    @Test
    void antesDas7ComecaAs7() {
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 50), List.of(), HOJE.atTime(5, 0));
        assertEquals(HOJE.atTime(7, 0), s.inicio());
    }

    @Test
    void quandoNaoCabeAte22VaiParaOutroDia() {
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 50), List.of(), HOJE.atTime(21, 30));
        assertEquals(HOJE.plusDays(1).atTime(7, 0), s.inicio());
    }

    @Test
    void cabeExatamenteAte22() {
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 30), List.of(), HOJE.atTime(21, 30));
        assertEquals(HOJE.atTime(21, 30), s.inicio());
    }

    @Test
    void naoSobrepoeEventosExistentes() {
        List<Lembrete> ev = List.of(
                evento(HOJE, "10:00", 60),
                evento(HOJE, "11:10", 50)); // termina 12:00
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 25), ev, HOJE.atTime(10, 0));
        // 11:00–11:25 colide com 11:10; próximo encaixe após 12:00
        assertEquals(HOJE.atTime(12, 0), s.inicio());
    }

    @Test
    void usaBuracoEntreEventosQuandoCabe() {
        List<Lembrete> ev = List.of(
                evento(HOJE, "09:00", 60),
                evento(HOJE, "11:00", 60));
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 50), ev, HOJE.atTime(9, 0));
        assertEquals(HOJE.atTime(10, 0), s.inicio());
    }

    @Test
    void fimDeEventoForaDaGradeEhArredondado() {
        List<Lembrete> ev = List.of(evento(HOJE, "10:00", 40)); // termina 10:40
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 25), ev, HOJE.atTime(10, 0));
        assertEquals(HOJE.atTime(10, 45), s.inicio());
    }

    @Test
    void mediaComHojeCheioVaiParaAmanha() {
        List<Lembrete> ev = List.of(evento(HOJE, "07:00", 15 * 60)); // 07:00–22:00 ocupado
        Sugestao s = sugerir(pedido(Prioridade.MEDIA, 50), ev, HOJE.atTime(8, 0));
        assertEquals(HOJE.plusDays(1).atTime(7, 0), s.inicio());
    }

    @Test
    void mediaComEspacoHojeFicaHoje() {
        Sugestao s = sugerir(pedido(Prioridade.MEDIA, 50), List.of(), HOJE.atTime(14, 0));
        assertEquals(HOJE.atTime(14, 0), s.inicio());
    }

    @Test
    void baixaPrefereODiaComMenosEventos() {
        List<Lembrete> ev = new ArrayList<>();
        // hoje e amanhã têm 2 eventos; depois de amanhã nenhum; os demais 1
        ev.add(evento(HOJE, "08:00", 30));
        ev.add(evento(HOJE, "09:00", 30));
        ev.add(evento(HOJE.plusDays(1), "08:00", 30));
        ev.add(evento(HOJE.plusDays(1), "09:00", 30));
        for (int i = 3; i < 7; i++) ev.add(evento(HOJE.plusDays(i), "08:00", 30));
        Sugestao s = sugerir(pedido(Prioridade.BAIXA, 50), ev, HOJE.atTime(10, 0));
        assertEquals(HOJE.plusDays(2).atTime(7, 0), s.inicio());
    }

    @Test
    void baixaEmEmpateFicaComODiaMaisCedo() {
        Sugestao s = sugerir(pedido(Prioridade.BAIXA, 50), List.of(), HOJE.atTime(10, 0));
        assertEquals(HOJE.atTime(10, 0), s.inicio());
    }

    @Test
    void altaIgnoraQuantidadeDeEventosEPegaOPrimeiroLivre() {
        List<Lembrete> ev = List.of(evento(HOJE, "08:00", 30), evento(HOJE, "09:00", 30));
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 50), ev, HOJE.atTime(10, 0));
        assertEquals(HOJE.atTime(10, 0), s.inicio());
    }

    @Test
    void estudoComProvaDaMesmaMateriaFicaAntesDaProva() {
        Lembrete p = prova(HOJE.plusDays(3), "08:00", "Cálculo");
        // Baixa normalmente escolheria um dia vazio qualquer; mas precisa ser antes da prova
        List<Lembrete> ev = List.of(p, evento(HOJE.plusDays(1), "07:00", 15 * 60),
                evento(HOJE.plusDays(2), "07:00", 15 * 60));
        Pedido pd = new Pedido(TipoTarefa.ESTUDO, "cálculo", Prioridade.BAIXA, 50);
        Sugestao s = sugerir(pd, ev, HOJE.atTime(21, 0));
        assertTrue(s.fim().isBefore(p.getInicioDataHora()) || s.fim().equals(p.getInicioDataHora()));
        assertSame(p, s.prova());
        assertEquals(HOJE.atTime(21, 0), s.inicio());
    }

    @Test
    void estudoPodeTerminarExatamenteNoInicioDaProva() {
        Lembrete p = prova(HOJE, "11:00", "Física");
        Pedido pd = new Pedido(TipoTarefa.ESTUDO, "Física", Prioridade.ALTA, 45);
        Sugestao s = sugerir(pd, List.of(p), HOJE.atTime(10, 10));
        assertEquals(HOJE.atTime(10, 15), s.inicio()); // 10:15–11:00 termina junto com o início da prova
        assertSame(p, s.prova());
    }

    @Test
    void semEspacoAntesDaProvaUsaOProximoHorarioLivre() {
        Lembrete p = prova(HOJE, "10:30", "Física");
        Pedido pd = new Pedido(TipoTarefa.ESTUDO, "Física", Prioridade.ALTA, 50);
        Sugestao s = sugerir(pd, List.of(p), HOJE.atTime(10, 0));
        assertNull(s.prova());
        assertEquals(HOJE.atTime(12, 30), s.inicio()); // depois da prova (10:30–12:30)
    }

    @Test
    void provaDeOutraMateriaNaoLimita() {
        Lembrete p = prova(HOJE.plusDays(1), "08:00", "Química");
        Pedido pd = new Pedido(TipoTarefa.ESTUDO, "Física", Prioridade.BAIXA, 50);
        Sugestao s = sugerir(pd, List.of(p), HOJE.atTime(10, 0));
        assertNull(s.prova());
    }

    @Test
    void provaQueJaPassouNaoLimita() {
        Lembrete p = prova(HOJE.minusDays(1), "08:00", "Física");
        Pedido pd = new Pedido(TipoTarefa.ESTUDO, "Física", Prioridade.ALTA, 50);
        Sugestao s = sugerir(pd, List.of(p), HOJE.atTime(10, 0));
        assertNull(s.prova());
        assertEquals(HOJE.atTime(10, 0), s.inicio());
    }

    @Test
    void tarefasSemHorarioSaoIgnoradas() {
        Lembrete semHorario = new Lembrete("solta", Prioridade.ALTA);
        Sugestao s = sugerir(pedido(Prioridade.ALTA, 25), List.of(semHorario), HOJE.atTime(10, 0));
        assertEquals(HOJE.atTime(10, 0), s.inicio());
    }

    @Test
    void tecnicaAutomaticaParaEstudo() {
        assertEquals(Tecnica.POMODORO, SchedulerService.tecnicaPara(TipoTarefa.ESTUDO, 25));
        assertEquals(Tecnica.POMODORO, SchedulerService.tecnicaPara(TipoTarefa.ESTUDO, 50));
        assertEquals(Tecnica.FLOWTIME, SchedulerService.tecnicaPara(TipoTarefa.ESTUDO, 90));
        assertEquals(Tecnica.FLOWTIME, SchedulerService.tecnicaPara(TipoTarefa.ESTUDO, 120));
        assertNull(SchedulerService.tecnicaPara(TipoTarefa.TRABALHO, 50));
        assertEquals("🍅 Pomodoro (2 ciclos)",
                SchedulerService.descreverTecnica(Tecnica.POMODORO, 50));
    }

    @Test
    void respeitaAJanelaDoCalendario() {
        SchedulerService s = new SchedulerService(LocalTime.of(9, 0), LocalTime.of(13, 0));
        // às 06:00 o primeiro horário é a abertura da janela
        assertEquals(HOJE.atTime(9, 0),
                s.sugerir(pedido(Prioridade.ALTA, 60), List.of(), HOJE.atTime(6, 0)).orElseThrow().inicio());
        // depois do fim da janela vai para o dia seguinte
        assertEquals(HOJE.plusDays(1).atTime(9, 0),
                s.sugerir(pedido(Prioridade.ALTA, 60), List.of(), HOJE.atTime(12, 30)).orElseThrow().inicio());
    }

    @Test
    void janelaAteMeiaNoite() {
        SchedulerService s = new SchedulerService(LocalTime.of(8, 0), LocalTime.of(23, 59));
        assertEquals(HOJE.atTime(22, 30),
                s.sugerir(pedido(Prioridade.ALTA, 60), List.of(), HOJE.atTime(22, 30)).orElseThrow().inicio());
    }
}

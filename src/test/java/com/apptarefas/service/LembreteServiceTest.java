package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.persistencia.RepositorioEmMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class LembreteServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 1, 15, 30);

    private RepositorioEmMemoria<Lembrete> repo;
    private LembreteService service;
    private Lembrete tarefa;

    @BeforeEach
    void preparar() {
        repo = new RepositorioEmMemoria<>();
        service = new LembreteService(repo);
        tarefa = new Lembrete("Lista de CG", Prioridade.ALTA);
        service.adicionar(tarefa);
    }

    @Test
    void concluirMarcaFeitaComDataESalva() {
        int antes = repo.salvamentos;
        service.concluir(tarefa, AGORA);
        assertTrue(tarefa.isFeito());
        assertEquals(AGORA, tarefa.getConcluidaEm());
        assertTrue(repo.salvamentos > antes);
        assertTrue(repo.listar().get(0).isFeito());
    }

    @Test
    void desfazerRestauraOEstadoAnterior() {
        Runnable desfazer = service.concluir(tarefa, AGORA);
        desfazer.run();
        assertFalse(tarefa.isFeito());
        assertNull(tarefa.getConcluidaEm());
        assertFalse(repo.listar().get(0).isFeito(), "o desfazer também é salvo");
    }

    @Test
    void desfazerDeTarefaQueJaEstavaFeitaMantemADataOriginal() {
        LocalDateTime ontem = AGORA.minusDays(1);
        service.marcarFeito(tarefa, true, ontem);
        Runnable desfazer = service.concluir(tarefa, AGORA);
        desfazer.run();
        assertTrue(tarefa.isFeito());
        assertEquals(ontem, tarefa.getConcluidaEm());
    }

    @Test
    void marcarFeitoGuardaEApagaADataDeConclusao() {
        service.marcarFeito(tarefa, true, AGORA);
        assertEquals(AGORA, tarefa.getConcluidaEm());
        service.marcarFeito(tarefa, false, AGORA);
        assertNull(tarefa.getConcluidaEm());
    }

    @Test
    void cadaAlteracaoESalvaEAvisada() {
        int[] avisos = {0};
        service.aoMudar(() -> avisos[0]++);
        int antes = repo.salvamentos;
        Lembrete outra = new Lembrete("outra", Prioridade.BAIXA);
        service.adicionar(outra);
        service.registrarFoco(outra, 25);
        service.concluir(outra, AGORA);
        service.remover(outra);
        assertEquals(4, repo.salvamentos - antes);
        assertEquals(4, avisos[0]);
        assertEquals(25, outra.getMinutosFocados());
        assertEquals(1, outra.getSessoes());
        assertEquals(1, repo.listar().size());
    }
}

package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.TipoTarefa;
import com.apptarefas.persistencia.Json;
import com.apptarefas.persistencia.RepositorioEmMemoria;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoresTest {

    @Test
    void semCorUsaAPadraoDoTipo() {
        Lembrete l = new Lembrete("x", Prioridade.MEDIA);
        l.setTipo(TipoTarefa.PROVA);
        assertEquals("#FF5C7A", Cores.corDe(l));
        l.setTipo(TipoTarefa.ESTUDO);
        assertEquals("#7C5CFF", Cores.corDe(l));
        l.setTipo(TipoTarefa.OUTRO);
        assertEquals("#5B6B8C", Cores.corDe(l));
    }

    @Test
    void corEscolhidaVenceOTipo() {
        Lembrete l = new Lembrete("x", Prioridade.MEDIA);
        l.setTipo(TipoTarefa.PROVA);
        l.setCor("#34c77b");
        assertEquals("#34C77B", Cores.corDe(l));
    }

    @Test
    void corInvalidaViraPadrao() {
        assertNull(Cores.normalizar("vermelho"));
        assertNull(Cores.normalizar("#12345"));
        assertNull(Cores.normalizar(null));
        Lembrete l = new Lembrete("x", Prioridade.MEDIA);
        l.setTipo(TipoTarefa.ESTUDO);
        l.setCor("lixo");
        assertEquals("#7C5CFF", Cores.corDe(l));
    }

    @Test
    void textoEscuroSoEmFundosClaros() {
        assertTrue(Cores.pedeTextoEscuro("#F5C542"), "amarelo");
        assertTrue(Cores.pedeTextoEscuro("#34C77B"), "verde");
        assertFalse(Cores.pedeTextoEscuro("#8B5CF6"), "roxo");
        assertFalse(Cores.pedeTextoEscuro("#FF5C7A"), "a prova continua com texto branco");
        assertFalse(Cores.pedeTextoEscuro("#6B7690"), "cinza");
        assertEquals(Cores.TEXTO_ESCURO, Cores.corDoTexto("#F5C542"));
    }

    @Test
    void paletaTemOitoCoresValidas() {
        assertEquals(8, Cores.PALETA.size());
        Cores.PALETA.forEach(o -> assertEquals(o.hex(), Cores.normalizar(o.hex())));
    }

    @Test
    void definirCorSalvaEAvisa() {
        RepositorioEmMemoria<Lembrete> repo = new RepositorioEmMemoria<>();
        LembreteService service = new LembreteService(repo);
        Lembrete l = new Lembrete("x", Prioridade.MEDIA);
        service.adicionar(l);
        int[] avisos = {0};
        service.aoMudar(() -> avisos[0]++);
        service.definirCor(l, "#f5c542");
        assertEquals("#F5C542", repo.listar().get(0).getCor());
        service.definirCor(l, null);
        assertNull(l.getCor());
        assertEquals(2, avisos[0]);
    }

    @Test
    void jsonAntigoSemCorCarregaComNull() {
        Lembrete l = Json.gson().fromJson("{\"id\":\"a\",\"titulo\":\"t\",\"tipo\":\"PROVA\"}", Lembrete.class);
        assertNull(l.getCor());
        assertEquals("#FF5C7A", Cores.corDe(l));
    }

    @Test
    void corComOpacidade() {
        assertEquals("rgba(124, 92, 255, 0.2)", Cores.comOpacidade("#7C5CFF", 0.2));
        assertEquals("rgba(255, 255, 255, 1)", Cores.comOpacidade("#ffffff", 3));
        assertEquals("rgba(107, 118, 144, 0.2)", Cores.comOpacidade("xyz", 0.2));
    }
}

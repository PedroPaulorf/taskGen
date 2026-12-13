package com.apptarefas.service;

import com.apptarefas.model.Configuracao;
import com.apptarefas.persistencia.ArquivoJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SomServiceTest {

    @TempDir
    Path pasta;

    private ArquivoJson<Configuracao> arquivo() {
        return new ArquivoJson<>(pasta.resolve("config.json"), Configuracao.class, Configuracao::new);
    }

    @Test
    void padraoLigadoComVolumeMedio() {
        SomService s = new SomService(arquivo());
        assertTrue(s.ligado());
        assertEquals(SomService.VOLUME_PADRAO, s.volume());
    }

    @Test
    void preferenciasFicamSalvas() {
        SomService s = new SomService(arquivo());
        s.definirLigado(false);
        s.definirVolume(0.3);
        SomService outro = new SomService(arquivo());
        assertFalse(outro.ligado());
        assertEquals(0.3, outro.volume(), 1e-9);
        assertEquals(0, outro.volumeParaTocar());
    }

    @Test
    void volumeFicaEntreZeroEUm() {
        SomService s = new SomService(arquivo());
        s.definirVolume(4);
        assertEquals(1, s.volume());
        s.definirVolume(-1);
        assertEquals(0, s.volume());
    }

    @Test
    void configAntigoSoComNomeCarrega() throws Exception {
        Files.writeString(pasta.resolve("config.json"), "{\"nome\":\"Bia\"}");
        SomService s = new SomService(arquivo());
        assertTrue(s.ligado());
        assertEquals(SomService.VOLUME_PADRAO, s.volume());
    }
}

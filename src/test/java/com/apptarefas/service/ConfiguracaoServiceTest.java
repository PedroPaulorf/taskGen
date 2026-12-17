package com.apptarefas.service;

import com.apptarefas.model.Configuracao;
import com.apptarefas.persistencia.ArquivoJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfiguracaoServiceTest {

    @TempDir
    Path pasta;

    private ArquivoJson<Configuracao> arquivo() {
        return new ArquivoJson<>(pasta.resolve("config.json"), Configuracao.class, Configuracao::new);
    }

    private ConfiguracaoService abrir() {
        return new ConfiguracaoService(arquivo());
    }

    @Test
    void padroesSemArquivo() {
        ConfiguracaoService c = abrir();
        assertEquals(8, c.horaInicio());
        assertEquals(22, c.horaFim());
        assertEquals(120, c.metaDiariaMinutos());
        assertFalse(c.esconderFimDeSemana());
    }

    @Test
    void configAntigoSoComNomeEsomCarrega() throws Exception {
        Files.writeString(pasta.resolve("config.json"), "{\"nome\":\"Bia\",\"somLigado\":false,\"volume\":0.3}");
        ConfiguracaoService c = abrir();
        assertEquals("Bia", c.nome());
        assertEquals(8, c.horaInicio());
        assertEquals(22, c.horaFim());
    }

    @Test
    void nomeDoSistemaSoQuandoPareceNome() {
        assertEquals("Maria", ConfiguracaoService.nomeDoSistema("maria"));
        assertEquals("João", ConfiguracaoService.nomeDoSistema("joão.silva"));
        assertEquals("Maria", ConfiguracaoService.nomeDoSistema("MARIA"));
        assertEquals("", ConfiguracaoService.nomeDoSistema("jp123"));
        assertEquals("", ConfiguracaoService.nomeDoSistema("x"));
        assertEquals("", ConfiguracaoService.nomeDoSistema(null));
    }

    @Test
    void nomeDefinidoFicaSalvo() {
        abrir().definirNome("  Bia ");
        assertEquals("Bia", abrir().nome());
    }

    @Test
    void validaHorario() {
        assertNull(ConfiguracaoService.validarHorario(8, 22));
        assertNull(ConfiguracaoService.validarHorario(0, 24));
        assertNull(ConfiguracaoService.validarHorario(8, 12)); // exatamente 4 h
        assertNotNull(ConfiguracaoService.validarHorario(22, 8));
        assertNotNull(ConfiguracaoService.validarHorario(10, 10));
        assertNotNull(ConfiguracaoService.validarHorario(8, 11)); // menos de 4 h
        assertNotNull(ConfiguracaoService.validarHorario(-1, 10));
        assertNotNull(ConfiguracaoService.validarHorario(8, 25));
    }

    @Test
    void horarioInvalidoNaoSalva() {
        ConfiguracaoService c = abrir();
        assertNotNull(c.definirHorario(20, 22));
        assertEquals(8, c.horaInicio());
        assertNull(c.definirHorario(6, 23));
        ConfiguracaoService outra = abrir();
        assertEquals(6, outra.horaInicio());
        assertEquals(23, outra.horaFim());
    }

    @Test
    void horarioSalvoInvalidoVoltaAoPadrao() throws Exception {
        Files.writeString(pasta.resolve("config.json"), "{\"horaInicioCalendario\":21,\"horaFimCalendario\":9}");
        assertEquals(8, abrir().horaInicio());
        assertEquals(22, abrir().horaFim());
    }

    @Test
    void metaEFimDeSemanaSalvamEAvisam() {
        ConfiguracaoService c = abrir();
        int[] avisos = {0};
        c.aoMudar(() -> avisos[0]++);
        c.definirMetaDiaria(90);
        c.definirEsconderFimDeSemana(true);
        assertEquals(2, avisos[0]);
        assertEquals(90, abrir().metaDiariaMinutos());
        assertTrue(abrir().esconderFimDeSemana());
    }

    @Test
    void naoApagaOSomENemOContrario() {
        ConfiguracaoService c = abrir();
        SomService som = new SomService(arquivo());
        c.definirNome("Bia");
        som.definirVolume(0.4);
        c.definirHorario(7, 21);
        assertEquals(0.4, new SomService(arquivo()).volume(), 1e-9);
        som.definirLigado(false);
        assertEquals("Bia", abrir().nome());
        assertEquals(7, abrir().horaInicio());
    }
}

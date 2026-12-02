package com.apptarefas.service;

import com.apptarefas.persistencia.ArquivoJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PerfilServiceTest {

    @TempDir
    Path pasta;

    private PerfilService abrir() {
        return new PerfilService(new ArquivoJson<>(pasta.resolve("config.json"), PerfilService.Config.class,
                PerfilService.Config::new));
    }

    @Test
    void nomeDoSistemaSoQuandoPareceNome() {
        assertEquals("Ana", PerfilService.nomeDoSistema("ana"));
        assertEquals("João", PerfilService.nomeDoSistema("joão.silva"));
        assertEquals("Maria", PerfilService.nomeDoSistema("MARIA"));
        assertEquals("", PerfilService.nomeDoSistema("jp123"));
        assertEquals("", PerfilService.nomeDoSistema("user01"));
        assertEquals("", PerfilService.nomeDoSistema("x"));
        assertEquals("", PerfilService.nomeDoSistema(null));
    }

    @Test
    void nomeDefinidoFicaSalvo() {
        abrir().definirNome("  Bia ");
        assertEquals("Bia", abrir().nome());
    }
}

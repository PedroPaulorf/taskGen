package com.apptarefas.persistencia;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.SessaoFoco;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import com.apptarefas.service.LembreteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class JsonRepositorioTest {

    @TempDir
    Path pasta;

    @Test
    void tarefaSalvaContinuaDepoisDeReabrir() {
        Path arquivo = pasta.resolve("tarefas.json");
        LembreteService antes = new LembreteService(new JsonRepositorio<>(arquivo, Lembrete.class));
        Lembrete l = new Lembrete("📚 Estudo · Cálculo", Prioridade.ALTA);
        l.setTipo(TipoTarefa.ESTUDO);
        l.setMateria("Cálculo");
        l.setDuracao(50);
        l.setTecnica(Tecnica.POMODORO);
        l.agendar(LocalDate.of(2026, 12, 2), LocalTime.of(14, 30));
        antes.adicionar(l);

        // "fecha e abre o app": um service novo lendo o mesmo arquivo
        LembreteService depois = new LembreteService(new JsonRepositorio<>(arquivo, Lembrete.class));
        assertEquals(1, depois.todas().size());
        Lembrete lido = depois.todas().get(0);
        assertEquals(l.getId(), lido.getId());
        assertEquals("📚 Estudo · Cálculo", lido.getTitulo());
        assertEquals(LocalDate.of(2026, 12, 2), lido.getDia());
        assertEquals(LocalTime.of(14, 30), lido.getInicio());
        assertEquals(50, lido.getDuracao());
        assertEquals(TipoTarefa.ESTUDO, lido.getTipo());
        assertEquals("Cálculo", lido.getMateria());
        assertEquals(Prioridade.ALTA, lido.getPrioridade());
        assertEquals(Tecnica.POMODORO, lido.getTecnica());
        assertEquals(l.getCriadaEm(), lido.getCriadaEm());
        assertFalse(lido.isFeito());
    }

    @Test
    void datasSaoGravadasComoTextoLegivel() throws IOException {
        Path arquivo = pasta.resolve("tarefas.json");
        Lembrete l = new Lembrete("x", Prioridade.MEDIA);
        l.agendar(LocalDate.of(2026, 12, 2), LocalTime.of(7, 0));
        new JsonRepositorio<>(arquivo, Lembrete.class).salvarTodos(List.of(l));
        String json = Files.readString(arquivo);
        assertTrue(json.contains("\"data\": \"2026-12-02\""), json);
        assertTrue(json.contains("\"horario\": \"07:00\""), json);
    }

    @Test
    void leFormatoAntigoDoLembretesJson() throws IOException {
        Path arquivo = pasta.resolve("tarefas.json");
        Files.writeString(arquivo, """
                [{"id":"a1","data":"2026-12-02","horario":"07:00","duracao":50,"titulo":"📚 Estudo",
                  "feito":false,"prioridade":"MEDIA","tipo":"ESTUDO","tecnica":"POMODORO"}]""");
        List<Lembrete> lidos = new JsonRepositorio<>(arquivo, Lembrete.class).listar();
        assertEquals(1, lidos.size());
        assertEquals(LocalTime.of(7, 0), lidos.get(0).getInicio());
        assertNull(lidos.get(0).getCriadaEm());
        assertEquals(0, lidos.get(0).getMinutosFocados());
    }

    @Test
    void sessoesComRecordELocalDateTime() {
        Path arquivo = pasta.resolve("sessoes.json");
        SessaoFoco s = SessaoFoco.nova("t1", Tecnica.FLOWTIME, LocalDateTime.of(2026, 12, 1, 9, 0),
                LocalDateTime.of(2026, 12, 1, 9, 50), 50, SessaoFoco.Resultado.CONCLUIDA);
        JsonRepositorio<SessaoFoco> repo = new JsonRepositorio<>(arquivo, SessaoFoco.class);
        repo.salvarTodos(List.of(s));
        assertEquals(List.of(s), repo.listar());
    }

    @Test
    void arquivoInexistenteComecaVazio() {
        assertTrue(new JsonRepositorio<>(pasta.resolve("nao-existe.json"), Lembrete.class).listar().isEmpty());
    }

    @Test
    void arquivoVazioComecaVazioSemBackup() throws IOException {
        Path arquivo = pasta.resolve("tarefas.json");
        Files.writeString(arquivo, "   \n");
        assertTrue(new JsonRepositorio<>(arquivo, Lembrete.class).listar().isEmpty());
        assertEquals(0, backups().size());
    }

    @Test
    void arquivoCorrompidoComecaVazioEGuardaBackup() throws IOException {
        Path arquivo = pasta.resolve("tarefas.json");
        String ruim = "[{\"id\": \"a1\", \"titulo\": \"sem fechar";
        Files.writeString(arquivo, ruim);

        JsonRepositorio<Lembrete> repo = new JsonRepositorio<>(arquivo, Lembrete.class);
        assertTrue(repo.listar().isEmpty());

        List<Path> backups = backups();
        assertEquals(1, backups.size());
        assertEquals(ruim, Files.readString(backups.get(0)));
        assertFalse(Files.exists(arquivo), "o arquivo ruim sai do caminho");

        // e o app continua funcionando: o próximo salvamento cria um arquivo novo e válido
        repo.salvarTodos(List.of(new Lembrete("nova", Prioridade.BAIXA)));
        assertEquals(1, repo.listar().size());
    }

    @Test
    void tipoErradoTambemContaComoCorrompido() throws IOException {
        Path arquivo = pasta.resolve("tarefas.json");
        Files.writeString(arquivo, "{\"isso\": \"não é uma lista\"}");
        assertTrue(new JsonRepositorio<>(arquivo, Lembrete.class).listar().isEmpty());
        assertEquals(1, backups().size());
    }

    @Test
    void criaAPastaAoSalvar() {
        Path arquivo = pasta.resolve("sub/pasta/materias.json");
        new JsonRepositorio<>(arquivo, String.class).salvarTodos(List.of("Cálculo"));
        assertTrue(Files.exists(arquivo));
    }

    @Test
    void armazenamentoUsaPontoTaskGenNaHome() {
        String home = System.getProperty("user.home");
        try {
            System.setProperty("user.home", pasta.toString());
            Path p = Armazenamento.arquivo(Armazenamento.TAREFAS);
            assertEquals(pasta.resolve(".taskgen").resolve("tarefas.json"), p);
            assertTrue(Files.isDirectory(pasta.resolve(".taskgen")));
        } finally {
            System.setProperty("user.home", home);
        }
    }

    private List<Path> backups() throws IOException {
        try (Stream<Path> s = Files.list(pasta)) {
            return s.filter(p -> p.getFileName().toString().contains(".corrompido-")).toList();
        }
    }
}

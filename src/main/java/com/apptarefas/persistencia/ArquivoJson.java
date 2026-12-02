package com.apptarefas.persistencia;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;

/**
 * Um arquivo JSON com um valor do tipo {@code T}.
 * <ul>
 *   <li>arquivo inexistente ou vazio → valor vazio;</li>
 *   <li>arquivo corrompido → cópia de segurança ({@code nome.json.corrompido-<data>}) e valor vazio;</li>
 *   <li>gravação atômica (arquivo temporário + move), para não deixar JSON pela metade.</li>
 * </ul>
 */
public class ArquivoJson<T> {

    private static final DateTimeFormatter CARIMBO = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path arquivo;
    private final Type tipo;
    private final Supplier<T> vazio;

    public ArquivoJson(Path arquivo, Type tipo, Supplier<T> vazio) {
        this.arquivo = arquivo;
        this.tipo = tipo;
        this.vazio = vazio;
    }

    public Path caminho() {
        return arquivo;
    }

    public T ler() {
        if (!Files.exists(arquivo)) return vazio.get();
        String texto;
        try {
            texto = Files.readString(arquivo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Não consegui ler " + arquivo + ": " + e.getMessage());
            fazerBackup();
            return vazio.get();
        }
        if (texto.isBlank()) return vazio.get();
        try {
            T valor = Json.gson().fromJson(texto, tipo);
            return valor != null ? valor : vazio.get();
        } catch (RuntimeException e) {
            System.err.println("Arquivo corrompido " + arquivo + " (" + e.getMessage() + ") — começando vazio");
            fazerBackup();
            return vazio.get();
        }
    }

    public void escrever(T valor) {
        try {
            Files.createDirectories(arquivo.toAbsolutePath().getParent());
            Path tmp = arquivo.resolveSibling(arquivo.getFileName() + ".tmp");
            Files.writeString(tmp, Json.gson().toJson(valor, tipo), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, arquivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, arquivo, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            System.err.println("Erro ao salvar " + arquivo + ": " + e.getMessage());
        }
    }

    /** Guarda o arquivo ruim para não ser sobrescrito no próximo salvamento. */
    private void fazerBackup() {
        Path backup = arquivo.resolveSibling(arquivo.getFileName() + ".corrompido-"
                + LocalDateTime.now().format(CARIMBO));
        try {
            Files.move(arquivo, backup, StandardCopyOption.REPLACE_EXISTING);
            System.err.println("Backup salvo em " + backup);
        } catch (IOException e) {
            System.err.println("Não consegui fazer backup de " + arquivo + ": " + e.getMessage());
        }
    }
}

package com.apptarefas.persistencia;

import com.google.gson.reflect.TypeToken;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** {@link Repositorio} que guarda a lista inteira num arquivo JSON. */
public class JsonRepositorio<T> implements Repositorio<T> {

    private final ArquivoJson<List<T>> arquivo;

    public JsonRepositorio(Path caminho, Class<T> classe) {
        this.arquivo = new ArquivoJson<>(caminho, TypeToken.getParameterized(List.class, classe).getType(),
                ArrayList::new);
    }

    @Override
    public List<T> listar() {
        List<T> lidos = new ArrayList<>(arquivo.ler());
        lidos.removeIf(Objects::isNull); // ex.: vírgula sobrando no JSON
        return lidos;
    }

    @Override
    public void salvarTodos(List<T> itens) {
        arquivo.escrever(new ArrayList<>(itens));
    }
}

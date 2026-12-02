package com.apptarefas.service;

import com.apptarefas.persistencia.Armazenamento;
import com.apptarefas.persistencia.JsonRepositorio;
import com.apptarefas.persistencia.Repositorio;

import java.util.ArrayList;
import java.util.List;

/** Matérias usadas no Criador rápido (~/.taskgen/materias.json). */
public class MateriaService {

    private final Repositorio<String> repositorio;
    private final List<String> materias = new ArrayList<>();

    public MateriaService() {
        this(new JsonRepositorio<>(Armazenamento.arquivo(Armazenamento.MATERIAS), String.class));
    }

    public MateriaService(Repositorio<String> repositorio) {
        this.repositorio = repositorio;
        for (String m : repositorio.listar()) {
            if (m != null && !m.isBlank()) materias.add(m.trim());
        }
    }

    public List<String> listar() {
        return List.copyOf(materias);
    }

    /** Adiciona (sem duplicar, ignorando maiúsculas) e devolve o nome como ficou salvo. */
    public String adicionar(String nome) {
        String limpo = nome.trim();
        for (String m : materias) {
            if (m.equalsIgnoreCase(limpo)) return m;
        }
        materias.add(limpo);
        repositorio.salvarTodos(materias);
        return limpo;
    }
}

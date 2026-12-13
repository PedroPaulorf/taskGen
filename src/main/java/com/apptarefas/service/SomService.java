package com.apptarefas.service;

import com.apptarefas.persistencia.ArquivoJson;
import com.apptarefas.model.Configuracao;

/** Preferências do alerta sonoro do timer (ligado/desligado e volume), salvas em ~/.taskgen/config.json. */
public class SomService {

    public static final double VOLUME_PADRAO = 0.7;

    private final ArquivoJson<Configuracao> arquivo;
    private boolean ligado;
    private double volume;

    public SomService() {
        this(ConfiguracaoService.arquivoPadrao());
    }

    public SomService(ArquivoJson<Configuracao> arquivo) {
        this.arquivo = arquivo;
        Configuracao c = arquivo.ler();
        this.ligado = c.somLigado == null || c.somLigado;
        this.volume = c.volume == null ? VOLUME_PADRAO : limitar(c.volume);
    }

    public boolean ligado() { return ligado; }

    /** Volume de 0 a 1. */
    public double volume() { return volume; }

    /** Volume efetivo para tocar: 0 quando o som está desligado. */
    public double volumeParaTocar() {
        return ligado ? volume : 0;
    }

    public void definirLigado(boolean ligado) {
        this.ligado = ligado;
        gravar();
    }

    public void definirVolume(double volume) {
        this.volume = limitar(volume);
        gravar();
    }

    private void gravar() {
        Configuracao c = arquivo.ler(); // relê para não apagar o que o ConfiguracaoService salvou
        c.somLigado = ligado;
        c.volume = volume;
        arquivo.escrever(c);
    }

    static double limitar(double v) {
        if (Double.isNaN(v)) return VOLUME_PADRAO;
        return Math.max(0, Math.min(1, v));
    }
}

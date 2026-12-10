package com.apptarefas.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AlertasTest {

    private static short amostra(byte[] pcm, int i) {
        return (short) ((pcm[2 * i] & 0xFF) | (pcm[2 * i + 1] << 8));
    }

    @Test
    void sonsComecamETerminamEmSilencioSemEstalos() {
        for (var notas : java.util.List.of(Alertas.FIM_FOCO, Alertas.FIM_PAUSA)) {
            byte[] pcm = Alertas.sintetizar(notas, 1);
            int n = pcm.length / 2;
            assertTrue(Math.abs(amostra(pcm, 0)) < 50, "início");
            assertTrue(Math.abs(amostra(pcm, n - 1)) < 50, "fim");
            int pico = 0;
            for (int i = 0; i < n; i++) pico = Math.max(pico, Math.abs(amostra(pcm, i)));
            assertTrue(pico > 15000 && pico <= 0.61 * 32767, "pico " + pico);
        }
    }

    @Test
    void volumeEscalaOSomEZeroESilencio() {
        byte[] alto = Alertas.sintetizar(Alertas.FIM_FOCO, 1);
        byte[] baixo = Alertas.sintetizar(Alertas.FIM_FOCO, 0.25);
        int i = alto.length / 8;
        assertEquals(amostra(alto, i) * 0.25, amostra(baixo, i), 2);
        byte[] mudo = Alertas.sintetizar(Alertas.FIM_PAUSA, 0);
        for (byte b : mudo) assertEquals(0, b);
    }

    @Test
    void focoTemTresNotasEPausaDuas() {
        assertEquals(3, Alertas.FIM_FOCO.size());
        assertEquals(2, Alertas.FIM_PAUSA.size());
        assertTrue(Alertas.FIM_FOCO.get(2).freq() > Alertas.FIM_FOCO.get(0).freq(), "subindo");
    }
}

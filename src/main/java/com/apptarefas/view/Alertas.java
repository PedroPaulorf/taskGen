package com.apptarefas.view;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.awt.AWTException;
import java.awt.Color;
import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.util.List;

/** Sons do timer e notificação do sistema. Falhas são ignoradas (não são essenciais). */
final class Alertas {

    /** -Dtaskgen.silencioso=true desliga som e notificação (útil em testes automáticos). */
    private static final boolean SILENCIOSO = Boolean.getBoolean("taskgen.silencioso");

    private static TrayIcon icone;

    private Alertas() {
    }

    /** Uma nota do som: frequência (Hz), quando começa (s) e quanto dura (s). */
    record Nota(double freq, double inicio, double duracao) {}

    static final float TAXA = 44_100f;

    /** Fim do foco: acorde de 3 notas subindo (dó–mi–sol), que se somam e vão sumindo. */
    static final List<Nota> FIM_FOCO = List.of(
            new Nota(523.25, 0.00, 1.25),
            new Nota(659.25, 0.13, 1.12),
            new Nota(783.99, 0.26, 0.99));

    /** Fim da pausa: duas notas suaves, "bora voltar" (lá → ré). */
    static final List<Nota> FIM_PAUSA = List.of(
            new Nota(440.00, 0.00, 0.55),
            new Nota(587.33, 0.24, 0.75));

    /** Acorde do fim do foco. {@code volume} de 0 a 1 (0 = não toca). */
    static void tocarFimFoco(double volume) {
        tocar(FIM_FOCO, volume);
    }

    /** Duas notas do fim da pausa. */
    static void tocarFimPausa(double volume) {
        tocar(FIM_PAUSA, volume);
    }

    /** Toca numa thread separada para não travar a interface. */
    static void tocar(List<Nota> notas, double volume) {
        if (SILENCIOSO || volume <= 0) return;
        byte[] pcm = sintetizar(notas, volume);
        Thread t = new Thread(() -> {
            try (SourceDataLine linha = AudioSystem.getSourceDataLine(new AudioFormat(TAXA, 16, 1, true, false))) {
                linha.open();
                linha.start();
                linha.write(pcm, 0, pcm.length);
                linha.drain();
            } catch (Exception | LinkageError e) {
                System.err.println("Sem som: " + e.getMessage());
            }
        }, "taskgen-som");
        t.setDaemon(true);
        t.start();
    }

    /**
     * PCM 16 bits mono. Cada nota tem ataque curto (fade in), decaimento suave e fade out no fim,
     * então a onda começa e termina em zero (sem estalos).
     */
    static byte[] sintetizar(List<Nota> notas, double volume) {
        double total = notas.stream().mapToDouble(n -> n.inicio() + n.duracao()).max().orElse(0);
        int n = (int) (total * TAXA);
        double[] mix = new double[n];
        for (Nota nota : notas) {
            int ini = (int) (nota.inicio() * TAXA);
            int len = Math.min((int) (nota.duracao() * TAXA), n - ini);
            int ataque = (int) (0.015 * TAXA);
            int saida = (int) (0.08 * TAXA);
            for (int i = 0; i < len; i++) {
                double t = i / (double) TAXA;
                double env = Math.min(1, i / (double) ataque)            // fade in
                        * Math.exp(-t / (nota.duracao() * 0.45))           // decaimento natural
                        * Math.min(1, (len - 1 - i) / (double) saida);     // fade out
                double onda = Math.sin(2 * Math.PI * nota.freq() * t)
                        + 0.18 * Math.sin(2 * Math.PI * 2 * nota.freq() * t); // harmônico para soar "redondo"
                mix[ini + i] += onda * env;
            }
        }
        double pico = 0;
        for (double v : mix) pico = Math.max(pico, Math.abs(v));
        double ganho = pico == 0 ? 0 : 0.6 * Math.max(0, Math.min(1, volume)) * 32767 / pico;
        byte[] buf = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            short v = (short) Math.round(mix[i] * ganho);
            buf[2 * i] = (byte) v;
            buf[2 * i + 1] = (byte) (v >> 8);
        }
        return buf;
    }

    /** Notificação na área de notificações do Windows (quando a janela não está em foco). */
    static void notificar(String titulo, String texto) {
        if (SILENCIOSO) return;
        EventQueue.invokeLater(() -> {
            try {
                if (!SystemTray.isSupported()) return;
                if (icone == null) {
                    icone = new TrayIcon(desenharIcone(), "taskGen");
                    icone.setImageAutoSize(true);
                    SystemTray.getSystemTray().add(icone);
                }
                icone.displayMessage(titulo, texto, TrayIcon.MessageType.INFO);
            } catch (AWTException | RuntimeException e) {
                System.err.println("Sem notificação: " + e.getMessage());
            }
        });
    }

    /** Remove o ícone da bandeja ao fechar o app. */
    static void limpar() {
        if (icone == null) return;
        EventQueue.invokeLater(() -> {
            SystemTray.getSystemTray().remove(icone);
            icone = null;
        });
    }

    private static BufferedImage desenharIcone() {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x7C5CFF));
        g.fillOval(0, 0, 32, 32);
        g.dispose();
        return img;
    }
}

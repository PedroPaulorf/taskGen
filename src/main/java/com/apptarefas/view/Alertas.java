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

/** Som curto e notificação do sistema no fim de uma sessão. Falhas são ignoradas (não são essenciais). */
final class Alertas {

    /** -Dtaskgen.silencioso=true desliga som e notificação (útil em testes automáticos). */
    private static final boolean SILENCIOSO = Boolean.getBoolean("taskgen.silencioso");

    private static TrayIcon icone;

    private Alertas() {
    }

    /** Dois bipes suaves (gerados na hora, sem arquivo de áudio). */
    static void tocarSom() {
        if (SILENCIOSO) return;
        Thread t = new Thread(() -> {
            float taxa = 44_100f;
            try (SourceDataLine linha = AudioSystem.getSourceDataLine(new AudioFormat(taxa, 16, 1, true, false))) {
                linha.open();
                linha.start();
                byte[] a = tom(880, 0.12, taxa);
                byte[] b = tom(1320, 0.18, taxa);
                linha.write(a, 0, a.length);
                linha.write(b, 0, b.length);
                linha.drain();
            } catch (Exception | LinkageError e) {
                System.err.println("Sem som: " + e.getMessage());
            }
        }, "taskgen-som");
        t.setDaemon(true);
        t.start();
    }

    private static byte[] tom(double freq, double segundos, float taxa) {
        int n = (int) (segundos * taxa);
        byte[] buf = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            double envelope = Math.min(1, Math.min(i / (taxa * 0.01), (n - i) / (taxa * 0.04)));
            short v = (short) (Math.sin(2 * Math.PI * freq * i / taxa) * 9000 * envelope);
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

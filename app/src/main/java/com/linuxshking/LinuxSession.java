package com.linuxshking;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Sesi shell interaktif lewat pipe (stdin/stdout). Tanpa PTY, jadi program layar penuh
 * seperti vim/top belum didukung, tetapi perintah biasa dan bash -i berjalan.
 */
public final class LinuxSession {

    /** Penerima output dan kejadian keluar. Dipanggil dari thread pembaca. */
    public interface Listener {
        void onOutput(String text);
        void onExit(int code);
    }

    private final Process process;
    private final BufferedWriter stdin;
    private final Thread reader;

    public LinuxSession(List<String> argv, Map<String, String> extraEnv, File workDir, Listener listener)
            throws IOException {
        ProcessBuilder pb = new ProcessBuilder(argv);
        pb.directory(workDir);
        pb.redirectErrorStream(true);
        if (extraEnv != null) pb.environment().putAll(extraEnv);
        process = pb.start();
        stdin = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        reader = new Thread(() -> pump(listener), "lsk-session-reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void pump(Listener listener) {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            char[] buf = new char[1024];
            AnsiFilter filter = new AnsiFilter();
            int n;
            while ((n = r.read(buf)) != -1) {
                String clean = filter.feed(new String(buf, 0, n));
                if (!clean.isEmpty()) listener.onOutput(clean);
            }
        } catch (IOException ignored) {
            // proses berhenti: EOF atau pipe tertutup
        }
        int code;
        try {
            code = process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            code = -1;
        }
        listener.onExit(code);
    }

    /** Kirim teks mentah (misalnya Ctrl+C) tanpa baris baru. */
    public synchronized void sendRaw(String text) throws IOException {
        stdin.write(text);
        stdin.flush();
    }

    /** Kirim satu baris ke shell. */
    public synchronized void sendLine(String line) throws IOException {
        stdin.write(line);
        stdin.write("\n");
        stdin.flush();
    }

    public boolean isAlive() {
        return process.isAlive();
    }

    public void close() {
        process.destroy();
        if (process.isAlive()) process.destroyForcibly();
    }
}

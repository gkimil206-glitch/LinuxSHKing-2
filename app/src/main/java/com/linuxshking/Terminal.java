package com.linuxshking;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/**
 * Logika terminal LinuxSHKing. Murni Java (tanpa Android) supaya bisa diuji di host.
 * Perintah bawaan ditangani di sini; selain itu dijalankan lewat shell sistem.
 */
public final class Terminal {

    public static final String BANNER =
            "        .--.\n" +
            "       |o_o |       _     ___ _   _ _   ___  __\n" +
            "       |:_/ |      | |   |_ _| \\ | | | | \\ \\/ /\n" +
            "      //   \\ \\     | |    | ||  \\| | | | |\\  / \n" +
            "     (|     | )    | |___ | || |\\  | |_| |/  \\ \n" +
            "    /'\\_   _/`\\    |_____|___|_| \\_|\\___//_/\\_\\\n" +
            "    \\___)=(___/\n" +
            "\n" +
            "  LinuxSHKing - terminal Linux di Android\n" +
            "  Ketik 'help' untuk daftar perintah.\n";

    public static final String HELP =
            "Perintah bawaan:\n" +
            "  help            tampilkan bantuan ini\n" +
            "  clear           bersihkan layar\n" +
            "  pwd             tampilkan folder sekarang\n" +
            "  cd [folder]     pindah folder (tanpa argumen = home)\n" +
            "  whoami          tampilkan user\n" +
            "  uname           tampilkan info sistem\n" +
            "  exit            keluar dari terminal\n" +
            "Perintah lain dijalankan lewat shell sistem.\n";

    private static final long TIMEOUT_SECONDS = 30;
    private static final int MAX_OUTPUT = 200_000;

    /** Hasil satu perintah. */
    public static final class Result {
        public final String output;
        public final boolean clear;
        public final boolean exit;
        Result(String output, boolean clear, boolean exit) {
            this.output = output;
            this.clear = clear;
            this.exit = exit;
        }
    }

    private final File home;
    private File cwd;
    private final String shell;

    public Terminal(File home) {
        this(home, defaultShell());
    }

    public Terminal(File home, String shell) {
        this.home = home.getAbsoluteFile();
        this.home.mkdirs();
        this.cwd = this.home;
        this.shell = shell;
    }

    private static String defaultShell() {
        return new File("/system/bin/sh").exists() ? "/system/bin/sh" : "/bin/sh";
    }

    public File getCwd() {
        return cwd;
    }

    /** Prompt gaya Ubuntu: user@linuxshking:~/folder$ */
    public String prompt() {
        String p = cwd.getAbsolutePath();
        String h = home.getAbsolutePath();
        String shown;
        if (p.equals(h)) shown = "~";
        else if (p.startsWith(h + File.separator)) shown = "~" + p.substring(h.length());
        else shown = p;
        return "user@linuxshking:" + shown + "$ ";
    }

    public Result execute(String line) {
        String cmd = line == null ? "" : line.trim();
        if (cmd.isEmpty()) return new Result("", false, false);

        String[] parts = cmd.split("\\s+", 2);
        String name = parts[0];
        String arg = parts.length > 1 ? parts[1].trim() : "";

        switch (name) {
            case "help":   return new Result(HELP, false, false);
            case "clear":  return new Result("", true, false);
            case "exit":   return new Result("", false, true);
            case "pwd":    return new Result(cwd.getAbsolutePath() + "\n", false, false);
            case "whoami": return new Result("user\n", false, false);
            case "uname":  return new Result(uname(arg), false, false);
            case "cd":     return new Result(changeDir(arg), false, false);
            default:       return new Result(runExternal(cmd), false, false);
        }
    }

    private String uname(String arg) {
        String os = System.getProperty("os.name", "Linux");
        String arch = System.getProperty("os.arch", "aarch64");
        if (arg.equals("-a")) return "Linux linuxshking " + os + " " + arch + " LinuxSHKing\n";
        if (arg.equals("-m")) return arch + "\n";
        return "Linux\n";
    }

    private String changeDir(String arg) {
        File target;
        if (arg.isEmpty() || arg.equals("~")) {
            target = home;
        } else if (arg.startsWith("/")) {
            target = new File(arg);
        } else if (arg.startsWith("~/")) {
            target = new File(home, arg.substring(2));
        } else {
            target = new File(cwd, arg);
        }
        try {
            target = target.getCanonicalFile();
        } catch (IOException e) {
            return "cd: " + arg + ": " + e.getMessage() + "\n";
        }
        if (!target.exists()) return "cd: " + arg + ": No such file or directory\n";
        if (!target.isDirectory()) return "cd: " + arg + ": Not a directory\n";
        cwd = target;
        return "";
    }

    private String runExternal(String cmd) {
        ProcessBuilder pb = new ProcessBuilder(shell, "-c", cmd);
        pb.directory(cwd);
        pb.redirectErrorStream(true);
        pb.environment().put("HOME", home.getAbsolutePath());
        pb.environment().put("PWD", cwd.getAbsolutePath());
        pb.environment().put("TERM", "xterm-256color");
        pb.environment().put("PATH", "/system/bin:/system/xbin:/usr/bin:/bin");
        try {
            Process p = pb.start();
            byte[] data = readAll(p.getInputStream());
            boolean done = p.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!done) {
                p.destroyForcibly();
                return new String(data, "UTF-8") + "\n[dihentikan: melebihi " + TIMEOUT_SECONDS + " detik]\n";
            }
            String out = new String(data, "UTF-8");
            if (p.exitValue() != 0 && out.isEmpty()) {
                return "[exit " + p.exitValue() + "]\n";
            }
            return out;
        } catch (IOException e) {
            return cmd.split("\\s+")[0] + ": " + e.getMessage() + "\n";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "[dibatalkan]\n";
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
            if (bos.size() + n > MAX_OUTPUT) {
                bos.write(buf, 0, Math.max(0, MAX_OUTPUT - bos.size()));
                break;
            }
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }
}

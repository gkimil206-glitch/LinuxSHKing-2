import com.linuxshking.LinuxSession;
import com.linuxshking.ProotCommand;
import com.linuxshking.Distro;
import com.linuxshking.TerminalText;
import java.io.File;
import java.nio.file.Files;
import java.util.*;

public class LinuxSessionTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] args) throws Exception {
        // 1. perintah proot untuk Ubuntu dan Alpine
        List<String> a = ProotCommand.build("/lib/libproot.so", new File("/data/x/ubuntu"), Distro.UBUNTU);
        check(a.get(0).equals("/lib/libproot.so"), "binary proot di awal");
        check(a.contains("-r") && a.get(a.indexOf("-r") + 1).equals("/data/x/ubuntu"), "rootfs lewat -r");
        check(a.contains("-0"), "uid 0 palsu (-0)");
        check(a.subList(a.size() - 3, a.size()).equals(Arrays.asList("/bin/bash", "--login", "-i")), "Ubuntu memakai bash --login -i");
        check(a.contains("PATH=" + ProotCommand.DEFAULT_PATH), "PATH standar");
        List<String> b = ProotCommand.build("p", new File("/r"), Distro.ALPINE);
        check(b.subList(b.size() - 2, b.size()).equals(Arrays.asList("/bin/sh", "-i")), "Alpine memakai /bin/sh -i");
        check(Distro.byId("alpine") == Distro.ALPINE && Distro.byId("ubuntu") == Distro.UBUNTU, "byId");
        check(Distro.UBUNTU.rootfsUrl.startsWith("https://") && Distro.ALPINE.rootfsUrl.startsWith("https://"), "URL rootfs https");
        check(Distro.UBUNTU.installToolsCommand.contains("python3") && Distro.UBUNTU.installToolsCommand.contains("nodejs"), "Ubuntu: python3 dan nodejs");
        check(Distro.ALPINE.installToolsCommand.contains("apk add") && Distro.ALPINE.installToolsCommand.contains("nodejs"), "Alpine: apk add python3 dan nodejs");

        // 2. ANSI
        check(TerminalText.stripAnsi("\u001B[32mhijau\u001B[0m").equals("hijau"), "hapus warna CSI");
        check(TerminalText.stripAnsi("\u001B]0;judul\u0007ok").equals("ok"), "hapus OSC judul");
        check(TerminalText.stripAnsi("a\r\nb\rc").equals("a\nbc"), "CRLF dan CR");

        // 3. sesi shell lewat pipe (memakai /bin/sh sebagai pengganti proot)
        File dir = Files.createTempDirectory("sess").toFile();
        StringBuilder out = new StringBuilder();
        final Object lock = new Object();
        final int[] code = {-99};
        LinuxSession s = new LinuxSession(
                Arrays.asList("/bin/sh", "-i"),
                Collections.singletonMap("PS1", "P$ "),
                dir,
                new LinuxSession.Listener() {
                    public void onOutput(String t) { synchronized (out) { out.append(t); } }
                    public void onExit(int c) { synchronized (lock) { code[0] = c; lock.notifyAll(); } }
                });
        s.sendLine("echo LSK_$((2+3))");
        s.sendLine("pwd");
        s.sendLine("exit 7");
        synchronized (lock) {
            long end = System.currentTimeMillis() + 10000;
            while (code[0] == -99 && System.currentTimeMillis() < end) lock.wait(200);
        }
        String text;
        synchronized (out) { text = out.toString(); }
        check(text.contains("LSK_5"), "perintah dikirim dan output diterima");
        check(text.contains(dir.getCanonicalPath()), "working directory benar");
        check(code[0] == 7, "exit code sesi = 7 (dapat " + code[0] + ")");
        check(!s.isAlive(), "proses selesai setelah exit");

        System.out.println(fails == 0 ? "SEMUA LULUS" : "GAGAL " + fails);
        System.exit(fails);
    }
}

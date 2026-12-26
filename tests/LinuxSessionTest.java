import com.linuxshking.LinuxSession;
import com.linuxshking.ProotCommand;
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
        // 1. perintah proot
        List<String> a = ProotCommand.build("/lib/libproot.so", new File("/data/x/ubuntu"), false);
        check(a.get(0).equals("/lib/libproot.so"), "binary proot di awal");
        check(a.contains("-r") && a.get(a.indexOf("-r") + 1).equals("/data/x/ubuntu"), "rootfs lewat -r");
        check(a.contains("-0"), "uid 0 palsu (-0)");
        check(a.get(a.size() - 1).equals("-i") && a.get(a.size() - 2).equals("--login") && a.get(a.size() - 3).equals("/bin/bash"), "bash --login -i di akhir");
        check(a.contains("PATH=" + ProotCommand.DEFAULT_PATH), "PATH standar Ubuntu");
        check(ProotCommand.build("p", new File("/r"), true).contains("/data/local/tmp:/tmp"), "bind /tmp bila diminta");
        check(!ProotCommand.build("p", new File("/r"), false).contains("/data/local/tmp:/tmp"), "tanpa bind /tmp bila tidak diminta");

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

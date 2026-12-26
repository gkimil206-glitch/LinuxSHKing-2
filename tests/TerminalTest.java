import com.linuxshking.Terminal;
import java.io.File;
import java.nio.file.Files;

public class TerminalTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] args) throws Exception {
        File home = Files.createTempDirectory("lsk-home").toFile();
        Terminal t = new Terminal(home, "/bin/sh");

        check(t.prompt().equals("user@linuxshking:~$ "), "prompt awal = ~");
        check(t.execute("").output.isEmpty(), "baris kosong tidak output");

        Terminal.Result r = t.execute("echo halo-lsk");
        check(r.output.contains("halo-lsk"), "perintah shell dijalankan");

        check(t.execute("help").output.contains("Perintah bawaan"), "help");
        check(t.execute("whoami").output.equals("user\n"), "whoami");
        check(t.execute("uname -a").output.startsWith("Linux linuxshking"), "uname -a");
        check(t.execute("clear").clear, "clear mengirim sinyal bersihkan");
        check(t.execute("exit").exit, "exit mengirim sinyal keluar");

        new File(home, "proyek").mkdir();
        check(t.execute("cd proyek").output.isEmpty(), "cd ke subfolder");
        check(t.prompt().equals("user@linuxshking:~/proyek$ "), "prompt ikut berubah");
        check(t.execute("pwd").output.trim().endsWith("proyek"), "pwd di subfolder");

        check(t.execute("cd ..").output.isEmpty(), "cd ..");
        check(t.prompt().equals("user@linuxshking:~$ "), "kembali ke home");

        check(t.execute("cd tidakada").output.contains("No such file"), "cd folder tidak ada");
        check(t.execute("cd").output.isEmpty() && t.prompt().equals("user@linuxshking:~$ "), "cd tanpa arg = home");

        check(t.execute("cd ~/proyek").output.isEmpty(), "cd ~/proyek");
        check(t.prompt().equals("user@linuxshking:~/proyek$ "), "cd ~/ ke subfolder");
        t.execute("cd");

        Terminal.Result exitCode = t.execute("sh -c 'exit 3'");
        check(exitCode.output.equals("[exit 3]\n"), "exit code non-nol ditampilkan");

        check(t.execute("perintahTidakAda123").output.contains("not found")
              || t.execute("perintahTidakAda123").output.contains("tidak"), "perintah tidak ada");

        check(t.execute("pwd").output.trim().equals(home.getCanonicalPath()), "pwd di home");

        System.out.println(fails == 0 ? "SEMUA LULUS" : "GAGAL " + fails);
        System.exit(fails);
    }
}

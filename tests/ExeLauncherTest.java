import com.linuxshking.ExeLauncher;
import java.io.*;
import java.nio.file.*;

public class ExeLauncherTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] args) throws Exception {
        // nama file
        check("setup.exe".equals(ExeLauncher.safeExeName("setup.exe")), "nama biasa");
        check("GAME.EXE".equals(ExeLauncher.safeExeName("GAME.EXE")), "ekstensi huruf besar diterima");
        check("setup.exe".equals(ExeLauncher.safeExeName("/sdcard/Download/setup.exe")), "ambil nama dari path");
        check("a.exe".equals(ExeLauncher.safeExeName("..\\..\\a.exe")), "path Windows dipangkas");
        check(ExeLauncher.safeExeName("../../etc/passwd") == null, "bukan .exe ditolak");
        check(ExeLauncher.safeExeName("notes.txt") == null, "ekstensi lain ditolak");
        check(ExeLauncher.safeExeName(".exe") == null, "nama kosong ditolak");
        check(ExeLauncher.safeExeName("..") == null, "'..' ditolak");
        check(ExeLauncher.safeExeName("x'; rm -rf /; '.exe") != null
              && !ExeLauncher.safeExeName("x'; rm -rf /; '.exe").contains("'"), "karakter berbahaya dibersihkan");
        check(ExeLauncher.safeExeName("a".repeat(130) + ".exe") == null, "nama terlalu panjang ditolak");

        // salin ke rootfs
        File rootfs = Files.createTempDirectory("rf").toFile();
        String guest = ExeLauncher.copyIntoRootfs(rootfs, "setup.exe",
                new ByteArrayInputStream("MZdata".getBytes("UTF-8")));
        check(guest.equals("/root/Downloads/setup.exe"), "path guest benar");
        check(new File(rootfs, "root/Downloads/setup.exe").isFile(), "file tersalin");
        check(!new File(rootfs, "root/Downloads/setup.exe.part").exists(), "berkas sementara dibersihkan");

        boolean threw = false;
        try { ExeLauncher.copyIntoRootfs(rootfs, "a.txt", new ByteArrayInputStream(new byte[]{1})); }
        catch (IOException e) { threw = true; }
        check(threw, "salin non-exe ditolak");

        threw = false;
        try { ExeLauncher.copyIntoRootfs(rootfs, "kosong.exe", new ByteArrayInputStream(new byte[0])); }
        catch (IOException e) { threw = true; }
        check(threw && !new File(rootfs, "root/Downloads/kosong.exe").exists(), "file kosong ditolak");

        // wine terpasang?
        check(!ExeLauncher.wineInstalled(rootfs), "wine belum terpasang");
        new File(rootfs, "usr/bin").mkdirs();
        Files.write(new File(rootfs, "usr/bin/wine").toPath(), "#!/bin/sh\n".getBytes("UTF-8"));
        check(ExeLauncher.wineInstalled(rootfs), "wine terdeteksi");

        // perintah shell aman: jalankan lewat sh dengan 'wine' palsu, cek argumen literal
        check(ExeLauncher.wineCommand(guest).equals("wine '/root/Downloads/setup.exe'"), "perintah wine ter-quote");
        String weird = "/root/Downloads/it's a 'test'.exe";
        String cmd = ExeLauncher.wineCommand(weird);
        File fakeBin = Files.createTempDirectory("fb").toFile();
        File fakeWine = new File(fakeBin, "wine");
        Files.write(fakeWine.toPath(), "#!/bin/sh\nprintf '%s' \"$1\"\n".getBytes("UTF-8"));
        fakeWine.setExecutable(true);
        Process p = new ProcessBuilder("sh", "-c", cmd.replaceFirst("^wine", fakeWine.getAbsolutePath()))
                .redirectErrorStream(true).start();
        String got = new String(p.getInputStream().readAllBytes(), "UTF-8");
        p.waitFor();
        check(got.equals(weird), "nama dengan tanda kutip diteruskan literal ke wine");

        // injeksi: perintah di dalam nama tidak dieksekusi
        File marker = new File(fakeBin, "PWNED");
        String evil = "/root/Downloads/a'; touch " + marker.getAbsolutePath() + "; '.exe";
        Process p2 = new ProcessBuilder("sh", "-c", ExeLauncher.wineCommand(evil).replaceFirst("^wine", fakeWine.getAbsolutePath()))
                .redirectErrorStream(true).start();
        p2.getInputStream().readAllBytes();
        p2.waitFor();
        check(!marker.exists(), "injeksi shell tidak tereksekusi");

        threw = false;
        try { ExeLauncher.wineCommand("/etc/passwd"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "path di luar Downloads ditolak");

        System.out.println(fails == 0 ? "SEMUA LULUS" : "GAGAL " + fails);
        System.exit(fails);
    }
}

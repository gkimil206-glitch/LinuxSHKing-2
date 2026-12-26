import com.linuxshking.AnsiFilter;
import com.linuxshking.TarExtractor;
import java.io.*;
import java.nio.file.*;

public class SafetyTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] args) throws Exception {
        // ANSI terpotong di tengah
        AnsiFilter f = new AnsiFilter();
        String a = f.feed("ok \u001B[3");
        String b = f.feed("2mhijau\u001B[0m");
        check(a.equals("ok ") && b.equals("hijau"), "CSI terpotong digabung dengan benar");
        AnsiFilter g = new AnsiFilter();
        check(g.feed("\u001B]0;judul").isEmpty() && g.feed("\u0007lanjut").equals("lanjut"), "OSC terpotong");
        AnsiFilter h = new AnsiFilter();
        check(h.feed("tanpa escape").equals("tanpa escape"), "teks biasa lewat utuh");
        AnsiFilter k = new AnsiFilter();
        check(k.feed("\u001B").isEmpty(), "ESC di ujung ditahan");
        check(k.feed("[1mX").equals("X"), "ESC yang ditahan melengkapi potongan berikutnya");

        // symlink keluar dari rootfs harus ditolak
        Path work = Files.createTempDirectory("sf");
        Path outside = Files.createDirectories(work.resolve("outside"));
        // arsip jahat dibuat oleh tests/make_evil_tar.py: symlink x -> /tmp/lsk_outside_target, lalu x/evil.txt
        Path evilTar = Paths.get(args[0]);
        File dest = work.resolve("rootfs").toFile();
        boolean threw = false;
        try (InputStream in = new FileInputStream(evilTar.toFile())) {
            TarExtractor.extract(in, dest, (t, l) -> Files.createSymbolicLink(l.toPath(), Paths.get(t)));
        } catch (IOException e) { threw = true; }
        check(threw, "arsip dengan symlink keluar ditolak");
        check(!Files.exists(Paths.get("/tmp/lsk_outside_target/evil.txt")), "tidak ada tulisan di luar rootfs");

        // metadata berukuran besar ditolak
        byte[] tar = new byte[512];
        byte[] name = "././@LongLink".getBytes("UTF-8");
        System.arraycopy(name, 0, tar, 0, name.length);
        String size = String.format("%011o", 10L * 1024 * 1024);
        System.arraycopy(size.getBytes("UTF-8"), 0, tar, 124, 11);
        tar[156] = 'L';
        System.arraycopy("ustar".getBytes("UTF-8"), 0, tar, 257, 5);
        threw = false;
        try { TarExtractor.extract(new ByteArrayInputStream(tar), work.resolve("big").toFile(), (t, l) -> {}); }
        catch (IOException e) { threw = true; }
        check(threw, "metadata 10 MB ditolak tanpa mengalokasikan memori");

        System.out.println(fails == 0 ? "SEMUA LULUS" : "GAGAL " + fails);
        System.exit(fails);
    }
}

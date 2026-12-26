import com.linuxshking.TarExtractor;
import java.io.*;
import java.nio.file.*;

public class TarExtractorTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    static final TarExtractor.LinkMaker LINKS = (target, link) ->
            Files.createSymbolicLink(link.toPath(), Paths.get(target));

    public static void main(String[] args) throws Exception {
        Path work = Files.createTempDirectory("tartest");
        Path src = work.resolve("src");
        Files.createDirectories(src.resolve("bin"));
        Files.createDirectories(src.resolve("etc/ssl"));
        Files.write(src.resolve("etc/hostname"), "linuxshking\n".getBytes("UTF-8"));
        Files.write(src.resolve("bin/tool"), "#!/bin/sh\necho ok\n".getBytes("UTF-8"));
        new File(src.resolve("bin/tool").toString()).setExecutable(true, false);
        Files.createSymbolicLink(src.resolve("bin/sh"), Paths.get("/bin/dash"));
        Files.createSymbolicLink(src.resolve("bin/rel"), Paths.get("tool"));
        // nama sangat panjang -> GNU longname
        String longName = "deep/" + "a".repeat(120) + "/file.txt";
        Files.createDirectories(src.resolve(longName).getParent());
        Files.write(src.resolve(longName), "panjang\n".getBytes("UTF-8"));

        Path tar = work.resolve("rootfs.tar");
        run(work, "tar", "-cf", tar.toString(), "-C", src.toString(), ".");
        Path tarGz = work.resolve("rootfs.tar.gz");
        run(work, "gzip", "-kf", tar.toString());
        tarGz = work.resolve("rootfs.tar.gz");

        File dest = work.resolve("out").toFile();
        try (InputStream in = new java.util.zip.GZIPInputStream(new FileInputStream(tarGz.toFile()))) {
            TarExtractor.extract(in, dest, LINKS);
        }

        check(Files.readString(dest.toPath().resolve("etc/hostname")).equals("linuxshking\n"), "file biasa diekstrak");
        check(new File(dest, "bin/tool").canExecute(), "mode executable dipertahankan");
        check(Files.isSymbolicLink(dest.toPath().resolve("bin/sh")), "symlink dibuat");
        check(Files.readSymbolicLink(dest.toPath().resolve("bin/sh")).toString().equals("/bin/dash"), "symlink absolut tetap");
        check(Files.readSymbolicLink(dest.toPath().resolve("bin/rel")).toString().equals("tool"), "symlink relatif tetap");
        check(Files.readString(dest.toPath().resolve(longName)).equals("panjang\n"), "GNU longname");
        check(Files.isDirectory(dest.toPath().resolve("etc/ssl")), "direktori kosong dibuat");

        // jalur berbahaya harus ditolak
        check(TarExtractor.normalize("../x") == null, "tolak ..");
        check(TarExtractor.normalize("a/../../b") == null, "tolak .. di tengah");
        check("bin/x".equals(TarExtractor.normalize("./bin/x")), "normalisasi ./");
        check("etc/x".equals(TarExtractor.normalize("/etc/x")), "absolut dijadikan relatif");

        System.out.println(fails == 0 ? "SEMUA LULUS" : "GAGAL " + fails);
        System.exit(fails);
    }

    static void run(Path dir, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).inheritIO().start();
        if (p.waitFor() != 0) throw new IOException("gagal: " + String.join(" ", cmd));
    }
}

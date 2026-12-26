import com.linuxshking.RootfsInstaller;
import com.linuxshking.TarExtractor;
import java.io.*;
import java.nio.file.*;

public class RootfsInstallerTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }
    public static void main(String[] args) throws Exception {
        Path work = Files.createTempDirectory("rfs");
        Path src = work.resolve("src");
        Files.createDirectories(src.resolve("bin"));
        Files.createDirectories(src.resolve("usr/bin"));
        Files.write(src.resolve("usr/bin/hello"), "hi\n".getBytes("UTF-8"));
        Files.createSymbolicLink(src.resolve("bin/sh"), Paths.get("/usr/bin/hello"));
        ProcessBuilder pb = new ProcessBuilder("tar", "-czf", work.resolve("ub.tar.gz").toString(), "-C", src.toString(), ".");
        pb.inheritIO();
        check(pb.start().waitFor() == 0, "buat arsip uji");

        File rootfs = work.resolve("ubuntu").toFile();
        TarExtractor.LinkMaker links = (t, l) -> Files.createSymbolicLink(l.toPath(), Paths.get(t));
        RootfsInstaller.Progress quiet = m -> {};

        RootfsInstaller.install(work.resolve("ub.tar.gz").toFile(), rootfs, links, quiet);
        check(RootfsInstaller.isInstalled(rootfs), "penanda terpasang dibuat");
        check(Files.readString(rootfs.toPath().resolve("usr/bin/hello")).equals("hi\n"), "file rootfs ada");
        check(Files.isSymbolicLink(rootfs.toPath().resolve("bin/sh")), "symlink rootfs ada");
        check(Files.exists(rootfs.toPath().resolve("etc/resolv.conf")), "resolv.conf ditulis");
        check(!new File(rootfs.getParentFile(), "ubuntu.tmp").exists(), "folder sementara dibersihkan");

        // pemasangan ulang tidak mengubah apa-apa
        Files.write(rootfs.toPath().resolve("usr/bin/hello"), "tetap\n".getBytes("UTF-8"));
        RootfsInstaller.install(work.resolve("ub.tar.gz").toFile(), rootfs, links, quiet);
        check(Files.readString(rootfs.toPath().resolve("usr/bin/hello")).equals("tetap\n"), "pasang ulang dilewati bila sudah ada");

        // arsip rusak: rootfs tidak dibuat setengah jadi
        File bad = work.resolve("bad.tar.gz").toFile();
        Files.write(bad.toPath(), "bukan gzip".getBytes("UTF-8"));
        File rootfs2 = work.resolve("ubuntu2").toFile();
        boolean threw = false;
        try { RootfsInstaller.install(bad, rootfs2, links, quiet); } catch (IOException e) { threw = true; }
        check(threw, "arsip rusak melempar error");
        check(!RootfsInstaller.isInstalled(rootfs2), "arsip rusak tidak menandai terpasang");

        // unduhan selain https ditolak
        threw = false;
        try { RootfsInstaller.download("http://x/y.tar.gz", work.resolve("z").toFile(), quiet); } catch (IOException e) { threw = true; }
        check(threw, "tolak http");

        System.out.println(fails == 0 ? "SEMUA LULUS" : "GAGAL " + fails);
        System.exit(fails);
    }
}

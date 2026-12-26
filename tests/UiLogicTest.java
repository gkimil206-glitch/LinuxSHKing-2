import com.linuxshking.CommandHistory;
import com.linuxshking.ControlKeys;
import com.linuxshking.InstanceStore;
import java.io.File;
import java.nio.file.Files;

public class UiLogicTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] args) throws Exception {
        // --- riwayat perintah
        CommandHistory h = new CommandHistory();
        check(h.up("x").equals("x"), "riwayat kosong: panah atas tidak mengubah input");
        h.add("ls");
        h.add("ls");          // duplikat berurutan dilewati
        h.add("   ");         // kosong dilewati
        h.add("pwd");
        check(h.size() == 2, "duplikat dan kosong tidak masuk riwayat");
        check(h.up("ketik").equals("pwd"), "atas: perintah terakhir");
        check(h.up("pwd").equals("ls"), "atas lagi: perintah sebelumnya");
        check(h.up("ls").equals("ls"), "atas di ujung tetap di item pertama");
        check(h.down("ls").equals("pwd"), "bawah: maju satu");
        check(h.down("pwd").equals("ketik"), "bawah setelah terakhir kembali ke draft");
        check(h.down("ketik").equals("ketik"), "bawah di luar riwayat tidak mengubah");
        h.add("whoami");
        check(h.up("").equals("whoami"), "setelah add, riwayat mulai dari yang baru");

        // --- tombol khusus
        check(ControlKeys.sequenceFor("Tab").equals("\t"), "Tab");
        check(ControlKeys.sequenceFor("Esc").equals("\u001B"), "Esc");
        check(ControlKeys.sequenceFor("Ctrl+C").equals("\u0003"), "Ctrl+C = 0x03");
        check(ControlKeys.sequenceFor("Ctrl+D").equals("\u0004"), "Ctrl+D = 0x04");
        boolean threw = false;
        try { ControlKeys.sequenceFor("F9"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "tombol tidak dikenal ditolak");

        // --- instance
        File base = Files.createTempDirectory("inst").toFile();
        InstanceStore s = new InstanceStore(base);
        check(s.list().isEmpty(), "awal kosong");
        InstanceStore.Instance u = s.create("Dev Ubuntu", "ubuntu");
        InstanceStore.Instance a = s.create("", "alpine");
        check(u.id.equals("ubuntu-1") && a.id.equals("alpine-1"), "id dibuat per distro");
        check(a.name.equals("alpine-2"), "nama kosong jadi <distro>-<nomor>");
        check(s.list().size() == 2, "dua instance tersimpan");

        InstanceStore s2 = new InstanceStore(base);
        check(s2.list().size() == 2 && s2.get("ubuntu-1").name.equals("Dev Ubuntu"), "daftar dimuat ulang dari berkas");

        s2.rename(s2.get("ubuntu-1"), "web/../server");
        check(s2.get("ubuntu-1").name.equals("web..server"), "nama dibersihkan dari '/' (hasil: web..server)");
        check(InstanceStore.sanitizeName("").equals("instance"), "nama kosong jadi 'instance'");
        check(InstanceStore.sanitizeName("a".repeat(60)).length() == 40, "nama dipotong 40 karakter");

        File rootA = s2.rootfsOf(s2.get("alpine-1"));
        new File(rootA, "etc").mkdirs();
        Files.write(new File(rootA, "etc/x").toPath(), "x".getBytes());
        s2.delete(s2.get("alpine-1"));
        check(s2.get("alpine-1") == null, "instance dihapus dari daftar");
        check(!new File(base, "alpine-1").exists(), "folder instance dihapus");
        check(new InstanceStore(base).list().size() == 1, "penghapusan tersimpan ke berkas");

        System.out.println(fails == 0 ? "SEMUA LULUS" : "GAGAL " + fails);
        System.exit(fails);
    }
}

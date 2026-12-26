package com.linuxshking;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Menyimpan daftar instance Linux (nama, distro, folder rootfs).
 * Data disimpan di instances.txt: satu baris per instance, format "id|nama|distroId".
 * Setiap instance punya folder sendiri di baseDir/<id>/rootfs.
 */
public final class InstanceStore {

    /** Satu instance Linux. */
    public static final class Instance {
        public final String id;
        public String name;
        public final String distroId;

        public Instance(String id, String name, String distroId) {
            this.id = id;
            this.name = name;
            this.distroId = distroId;
        }
    }

    private final File baseDir;
    private final File indexFile;
    private final List<Instance> items = new ArrayList<>();

    public InstanceStore(File baseDir) throws IOException {
        this.baseDir = baseDir.getAbsoluteFile();
        this.baseDir.mkdirs();
        this.indexFile = new File(this.baseDir, "instances.txt");
        load();
    }

    private void load() throws IOException {
        items.clear();
        if (!indexFile.exists()) return;
        for (String line : Files.readAllLines(indexFile.toPath(), StandardCharsets.UTF_8)) {
            String[] p = line.split("\\|", -1);
            if (p.length == 3 && !p[0].isEmpty()) {
                items.add(new Instance(p[0], p[1], p[2]));
            }
        }
    }

    private void save() throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Instance i : items) {
            sb.append(i.id).append('|').append(sanitizeName(i.name)).append('|').append(i.distroId).append('\n');
        }
        Files.write(indexFile.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    public List<Instance> list() {
        return new ArrayList<>(items);
    }

    public Instance get(String id) {
        for (Instance i : items) if (i.id.equals(id)) return i;
        return null;
    }

    /** Folder rootfs sebuah instance. */
    public File rootfsOf(Instance i) {
        return new File(new File(baseDir, i.id), "rootfs");
    }

    /** Buat instance baru. Nama kosong dipakai sebagai "<distro>-<nomor>". */
    public Instance create(String name, String distroId) throws IOException {
        String id = nextId(distroId);
        String n = sanitizeName(name == null || name.trim().isEmpty() ? distroId + "-" + (items.size() + 1) : name);
        Instance inst = new Instance(id, n, distroId);
        items.add(inst);
        save();
        return inst;
    }

    public void rename(Instance inst, String newName) throws IOException {
        inst.name = sanitizeName(newName);
        save();
    }

    /** Hapus instance dari daftar dan hapus folder-nya. */
    public void delete(Instance inst) throws IOException {
        items.remove(inst);
        save();
        deleteTree(new File(baseDir, inst.id));
    }

    private String nextId(String distroId) {
        int n = 1;
        while (true) {
            String id = distroId + "-" + n;
            if (get(id) == null) return id;
            n++;
        }
    }

    /** Nama hanya huruf, angka, spasi, titik, strip, dan garis bawah. Maks 40 karakter. */
    public static String sanitizeName(String s) {
        String t = s == null ? "" : s.replaceAll("[^A-Za-z0-9 ._-]", "").trim();
        if (t.length() > 40) t = t.substring(0, 40);
        return t.isEmpty() ? "instance" : t;
    }

    static void deleteTree(File f) {
        if (!f.exists()) return;
        if (f.isDirectory() && !Files.isSymbolicLink(f.toPath())) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k);
        }
        f.delete();
    }
}

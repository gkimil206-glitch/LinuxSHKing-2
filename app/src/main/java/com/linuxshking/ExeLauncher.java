package com.linuxshking;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Menyalin file .exe ke dalam rootfs instance dan menyusun perintah Wine untuknya.
 * Catatan: ini hanya lapisan perangkat lunaknya. Wine (arm64 + box64/FEX) harus
 * terpasang di rootfs. Tanpa itu, perintah ditolak dengan pesan yang jelas.
 */
public final class ExeLauncher {

    /** Batas ukuran file: 2 GB. */
    public static final long MAX_BYTES = 2L * 1024 * 1024 * 1024;
    public static final String GUEST_DIR = "/root/Downloads";
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9 ._()\\-]+");

    private ExeLauncher() {}

    /** Nama aman untuk disimpan. Mengembalikan null bila bukan file .exe yang valid. */
    public static String safeExeName(String raw) {
        if (raw == null) return null;
        String name = raw.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        name = name.trim();
        if (name.isEmpty() || name.equals(".") || name.equals("..")) return null;
        if (!name.toLowerCase(Locale.ROOT).endsWith(".exe")) return null;
        if (name.length() <= 4) return null;
        if (!SAFE_NAME.matcher(name).matches()) {
            name = name.replaceAll("[^A-Za-z0-9 ._()\\-]", "_");
            if (!name.toLowerCase(Locale.ROOT).endsWith(".exe")) return null;
        }
        return name.length() > 120 ? null : name;
    }

    /** Salin stream ke rootfs/root/Downloads/<nama>. Mengembalikan path di dalam guest. */
    public static String copyIntoRootfs(File rootfs, String rawName, InputStream in) throws IOException {
        String name = safeExeName(rawName);
        if (name == null) throw new IOException("bukan file .exe yang valid: " + rawName);
        File dir = new File(rootfs, "root/Downloads");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("tidak bisa membuat folder Downloads");
        File dest = new File(dir, name);
        File part = new File(dir, name + ".part");
        long total = 0;
        try (OutputStream os = new java.io.FileOutputStream(part)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > MAX_BYTES) {
                    throw new IOException("file lebih besar dari 2 GB");
                }
                os.write(buf, 0, n);
            }
        } catch (IOException e) {
            part.delete();
            throw e;
        }
        if (total == 0) {
            part.delete();
            throw new IOException("file kosong");
        }
        if (dest.exists()) dest.delete();
        if (!part.renameTo(dest)) throw new IOException("gagal menyimpan " + name);
        return GUEST_DIR + "/" + name;
    }

    /** Apakah Wine sudah ada di rootfs. */
    public static boolean wineInstalled(File rootfs) {
        return new File(rootfs, "usr/bin/wine").exists()
                || new File(rootfs, "usr/bin/wine64").exists()
                || new File(rootfs, "usr/lib/wine").isDirectory();
    }

    /** Perintah shell untuk menjalankan exe di guest. Path di-quote agar aman dari injeksi. */
    public static String wineCommand(String guestPath) {
        if (!guestPath.startsWith(GUEST_DIR + "/")) {
            throw new IllegalArgumentException("path di luar folder Downloads: " + guestPath);
        }
        return "wine " + shellQuote(guestPath);
    }

    /** Quote gaya POSIX: 'x' dengan ' di-escape menjadi '\''. */
    public static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
}

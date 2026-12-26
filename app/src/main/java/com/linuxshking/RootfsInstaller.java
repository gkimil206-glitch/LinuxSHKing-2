package com.linuxshking;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/**
 * Mengunduh dan memasang rootfs Ubuntu base (tar.gz).
 * Ekstraksi dilakukan ke folder sementara lalu dipindah, jadi instalasi yang gagal
 * tidak meninggalkan rootfs setengah jadi.
 */
public final class RootfsInstaller {

    public interface Progress {
        void onMessage(String text);
    }

    private static final String MARKER = ".lsk-installed";

    private RootfsInstaller() {}

    public static boolean isInstalled(File rootfs) {
        return new File(rootfs, MARKER).exists();
    }

    /** Unduh archive ke file tujuan, bila belum ada. Hanya https. */
    @SuppressWarnings("deprecation") // new URL(String) tetap dipakai: API Android 24 belum punya pengganti
    public static void download(String url, File dest, Progress p) throws IOException {
        if (!url.startsWith("https://")) throw new IOException("hanya https yang diizinkan");
        if (dest.exists() && dest.length() > 0) {
            p.onMessage("Arsip sudah ada: " + dest.getName());
            return;
        }
        File part = new File(dest.getParentFile(), dest.getName() + ".part");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        try {
            int code = c.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) throw new IOException("unduh gagal, HTTP " + code);
            long total = c.getContentLengthLong();
            try (InputStream in = new BufferedInputStream(c.getInputStream());
                 OutputStream os = new FileOutputStream(part)) {
                byte[] buf = new byte[65536];
                long done = 0, nextReport = 0;
                int n;
                while ((n = in.read(buf)) != -1) {
                    os.write(buf, 0, n);
                    done += n;
                    if (done >= nextReport) {
                        nextReport = done + 5L * 1024 * 1024;
                        p.onMessage(total > 0
                                ? "Mengunduh " + (done * 100 / total) + "%"
                                : "Mengunduh " + (done / 1024 / 1024) + " MB");
                    }
                }
            }
        } catch (IOException e) {
            part.delete();
            throw e;
        } finally {
            c.disconnect();
        }
        if (dest.exists()) dest.delete();
        if (!part.renameTo(dest)) throw new IOException("gagal memindahkan unduhan");
    }

    /** Ekstrak tar.gz ke folder sementara, lalu pindahkan menjadi rootfs. */
    public static void install(File archive, File rootfs, TarExtractor.LinkMaker links, Progress p)
            throws IOException {
        if (isInstalled(rootfs)) {
            p.onMessage("Ubuntu sudah terpasang.");
            return;
        }
        File tmp = new File(rootfs.getParentFile(), rootfs.getName() + ".tmp");
        deleteTree(tmp);
        p.onMessage("Mengekstrak rootfs (ini bisa beberapa menit)...");
        try (InputStream in = new GZIPInputStream(new BufferedInputStream(new FileInputStream(archive)), 65536)) {
            TarExtractor.extract(in, tmp, links);
        }
        new File(tmp, "etc").mkdirs();
        writeFile(new File(tmp, "etc/resolv.conf"), "nameserver 8.8.8.8\nnameserver 1.1.1.1\n");
        writeFile(new File(tmp, MARKER), "ok\n");
        deleteTree(rootfs);
        if (!tmp.renameTo(rootfs)) throw new IOException("gagal memindahkan rootfs");
        p.onMessage("Ubuntu siap.");
    }

    static void writeFile(File f, String text) throws IOException {
        f.getParentFile().mkdirs();
        try (OutputStream os = new FileOutputStream(f)) {
            os.write(text.getBytes("UTF-8"));
        }
    }

    static void deleteTree(File f) {
        if (!f.exists()) return;
        if (f.isDirectory() && !java.nio.file.Files.isSymbolicLink(f.toPath())) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k);
        }
        f.delete();
    }
}

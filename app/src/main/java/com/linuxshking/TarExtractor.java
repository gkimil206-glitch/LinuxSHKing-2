package com.linuxshking;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Pengekstrak tar (ustar, GNU longname, pax path) untuk rootfs Ubuntu.
 * Murni Java supaya bisa diuji di host. Symlink dibuat lewat LinkMaker
 * (di Android memakai android.system.Os.symlink, karena API java.nio.file belum ada di API 24).
 */
public final class TarExtractor {

    /** Pembuat symlink. */
    public interface LinkMaker {
        void symlink(String target, File link) throws IOException;
    }

    private static final int BLOCK = 512;

    private TarExtractor() {}

    public static void extract(InputStream in, File dest, LinkMaker links) throws IOException {
        dest.mkdirs();
        String longName = null;
        String paxPath = null;
        byte[] header = new byte[BLOCK];
        while (true) {
            if (!readFully(in, header)) break;
            if (isZeroBlock(header)) break;

            String name = str(header, 0, 100);
            long size = octal(header, 124, 12);
            byte type = header[156];
            String linkName = str(header, 157, 100);
            if (isUstar(header)) {
                String prefix = str(header, 345, 155);
                if (!prefix.isEmpty()) name = prefix + "/" + name;
            }

            if (type == 'L') {
                longName = readData(in, size);
                skipPadding(in, size);
                continue;
            }
            if (type == 'x') {
                paxPath = parsePaxPath(readData(in, size));
                skipPadding(in, size);
                continue;
            }
            if (type == 'g') {
                readData(in, size);
                skipPadding(in, size);
                continue;
            }

            String entry = paxPath != null ? paxPath : (longName != null ? longName : name);
            paxPath = null;
            longName = null;
            entry = normalize(entry);

            if (entry == null) {
                // jalur tidak aman atau kosong: lewati datanya
                skipBytes(in, size);
                skipPadding(in, size);
                continue;
            }

            File target = new File(dest, entry);
            ensureInside(dest, target);
            switch (type) {
                case '5':
                    target.mkdirs();
                    skipPadding(in, 0);
                    break;
                case '0':
                case 0:
                    writeFile(in, target, size, mode(header));
                    skipPadding(in, size);
                    break;
                case '2': {
                    skipPadding(in, 0);
                    target.getParentFile().mkdirs();
                    target.delete(); // File.delete juga menghapus symlink yang sudah ada
                    links.symlink(linkName, target);
                    break;
                }
                case '1': {
                    String src = normalize(linkName);
                    skipPadding(in, 0);
                    target.getParentFile().mkdirs();
                    File from = src == null ? null : new File(dest, src);
                    if (from != null && from.isFile()) {
                        copy(from, target);
                    }
                    break;
                }
                default:
                    // device, fifo, dsb: dilewati
                    skipBytes(in, size);
                    skipPadding(in, size);
                    break;
            }
        }
    }

    /** Hanya jalur relatif tanpa ".." dan tanpa awalan "/". Mengembalikan null bila tidak aman. */
    public static String normalize(String name) {
        if (name == null) return null;
        String n = name;
        while (n.startsWith("./")) n = n.substring(2);
        while (n.startsWith("/")) n = n.substring(1);
        if (n.endsWith("/")) n = n.substring(0, n.length() - 1);
        if (n.isEmpty() || n.equals(".")) return null;
        for (String seg : n.split("/")) {
            if (seg.equals("..")) return null;
        }
        return n;
    }

    /**
     * Pastikan induk target (setelah menelusuri symlink) tetap di dalam dest.
     * Mencegah arsip membuat symlink ke luar lalu menulis lewat symlink itu.
     */
    static void ensureInside(File dest, File target) throws IOException {
        String root = dest.getCanonicalPath() + File.separator;
        File parent = target.getAbsoluteFile().getParentFile();
        File probe = parent;
        while (probe != null && !probe.exists()) probe = probe.getParentFile();
        if (probe == null) throw new IOException("jalur tidak valid: " + target);
        String real = probe.getCanonicalPath() + File.separator;
        if (!real.startsWith(root)) {
            throw new IOException("jalur keluar dari rootfs ditolak: " + target);
        }
    }

    private static void copy(File from, File to) throws IOException {
        try (InputStream in = new java.io.FileInputStream(from);
             java.io.OutputStream out = new java.io.FileOutputStream(to)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        }
    }

    private static void writeFile(InputStream in, File target, long size, int mode) throws IOException {
        target.getParentFile().mkdirs();
        if (target.exists()) target.delete();
        try (java.io.OutputStream out = new java.io.FileOutputStream(target)) {
            byte[] buf = new byte[8192];
            long left = size;
            while (left > 0) {
                int want = (int) Math.min(buf.length, left);
                int n = in.read(buf, 0, want);
                if (n < 0) throw new IOException("tar terpotong");
                out.write(buf, 0, n);
                left -= n;
            }
        }
        if ((mode & 0111) != 0) target.setExecutable(true, false);
        target.setReadable(true, false);
        target.setWritable(true, true);
    }

    private static final long MAX_META = 64 * 1024;

    private static String readData(InputStream in, long size) throws IOException {
        if (size < 0 || size > MAX_META) throw new IOException("metadata tar terlalu besar: " + size);
        byte[] data = new byte[(int) size];
        int off = 0;
        while (off < size) {
            int n = in.read(data, off, (int) (size - off));
            if (n < 0) throw new IOException("tar terpotong");
            off += n;
        }
        int end = data.length;
        while (end > 0 && data[end - 1] == 0) end--;
        return new String(data, 0, end, StandardCharsets.UTF_8);
    }

    private static String parsePaxPath(String records) {
        String path = null;
        int i = 0;
        while (i < records.length()) {
            int sp = records.indexOf(' ', i);
            if (sp < 0) break;
            int len;
            try {
                len = Integer.parseInt(records.substring(i, sp));
            } catch (NumberFormatException e) {
                break;
            }
            if (len <= 0 || i + len > records.length()) break;
            String kv = records.substring(sp + 1, i + len - 1);
            if (kv.startsWith("path=")) path = kv.substring(5);
            i += len;
        }
        return path;
    }

    private static void skipPadding(InputStream in, long size) throws IOException {
        long pad = (BLOCK - (size % BLOCK)) % BLOCK;
        skipBytes(in, pad);
    }

    private static void skipBytes(InputStream in, long n) throws IOException {
        long left = n;
        byte[] buf = new byte[BLOCK];
        while (left > 0) {
            int r = in.read(buf, 0, (int) Math.min(buf.length, left));
            if (r < 0) throw new IOException("tar terpotong");
            left -= r;
        }
    }

    private static boolean readFully(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0) {
                if (off == 0) return false;
                throw new IOException("header tar terpotong");
            }
            off += n;
        }
        return true;
    }

    private static boolean isZeroBlock(byte[] b) {
        for (byte x : b) if (x != 0) return false;
        return true;
    }

    private static boolean isUstar(byte[] h) {
        return h[257] == 'u' && h[258] == 's' && h[259] == 't' && h[260] == 'a' && h[261] == 'r';
    }

    private static int mode(byte[] h) {
        return (int) octal(h, 100, 8);
    }

    private static String str(byte[] b, int off, int len) {
        int end = off;
        while (end < off + len && b[end] != 0) end++;
        return new String(b, off, end - off, StandardCharsets.UTF_8);
    }

    private static long octal(byte[] b, int off, int len) {
        long v = 0;
        for (int i = off; i < off + len; i++) {
            byte c = b[i];
            if (c == 0 || c == ' ') {
                if (v != 0) break;
                continue;
            }
            if (c < '0' || c > '7') break;
            v = v * 8 + (c - '0');
        }
        return v;
    }
}

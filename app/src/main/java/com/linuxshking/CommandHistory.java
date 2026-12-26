package com.linuxshking;

import java.util.ArrayList;
import java.util.List;

/** Riwayat perintah dengan navigasi panah atas (mundur) dan bawah (maju). */
public final class CommandHistory {

    private static final int MAX = 500;
    private final List<String> items = new ArrayList<>();
    private int pos = -1;   // -1 = di luar riwayat (baris baru)
    private String draft = "";

    /** Catat perintah yang dikirim. Kosong dan duplikat berurutan dilewati. */
    public void add(String cmd) {
        String c = cmd == null ? "" : cmd.trim();
        if (!c.isEmpty() && (items.isEmpty() || !items.get(items.size() - 1).equals(c))) {
            items.add(c);
            if (items.size() > MAX) items.remove(0);
        }
        pos = -1;
        draft = "";
    }

    /** Panah atas. current adalah isi input saat ini, disimpan sebagai draft. */
    public String up(String current) {
        if (items.isEmpty()) return current;
        if (pos == -1) {
            draft = current;
            pos = items.size() - 1;
        } else if (pos > 0) {
            pos--;
        }
        return items.get(pos);
    }

    /** Panah bawah. Setelah item terakhir kembali ke draft. */
    public String down(String current) {
        if (pos == -1) return current;
        if (pos < items.size() - 1) {
            pos++;
            return items.get(pos);
        }
        pos = -1;
        return draft;
    }

    public int size() {
        return items.size();
    }
}

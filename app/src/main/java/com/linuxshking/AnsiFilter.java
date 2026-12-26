package com.linuxshking;

/**
 * Pembersih ANSI bertahap. Potongan output bisa berhenti di tengah urutan escape,
 * jadi sisa yang belum lengkap disimpan dan digabung dengan potongan berikutnya.
 */
public final class AnsiFilter {

    private final StringBuilder pending = new StringBuilder();

    /** Terima potongan output, kembalikan teks yang sudah bersih dan siap tampil. */
    public String feed(String chunk) {
        pending.append(chunk);
        int cut = completeLength(pending);
        String ready = pending.substring(0, cut);
        pending.delete(0, cut);
        return TerminalText.stripAnsi(ready);
    }

    /** Panjang bagian yang aman diproses: berhenti sebelum escape yang belum selesai. */
    static int completeLength(CharSequence s) {
        int n = s.length();
        int esc = -1;
        for (int i = n - 1; i >= 0 && i >= n - 256; i--) {
            if (s.charAt(i) == '\u001B') { esc = i; break; }
        }
        if (esc < 0) return n;
        // escape di ujung: tunggu potongan berikutnya
        if (esc == n - 1) return esc;
        char next = s.charAt(esc + 1);
        if (next == '[') {
            // CSI selesai bila ada byte final 0x40..0x7E
            for (int i = esc + 2; i < n; i++) {
                char c = s.charAt(i);
                if (c >= 0x40 && c <= 0x7E) return n;
            }
            return esc;
        }
        if (next == ']') {
            // OSC selesai dengan BEL atau ESC \
            for (int i = esc + 2; i < n; i++) {
                char c = s.charAt(i);
                if (c == '\u0007') return n;
                if (c == '\u001B' && i + 1 < n && s.charAt(i + 1) == '\\') return n;
            }
            return esc;
        }
        return n;
    }
}

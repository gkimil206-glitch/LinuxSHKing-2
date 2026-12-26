package com.linuxshking;

/** Pembersih urutan kontrol ANSI sederhana untuk tampilan teks. */
public final class TerminalText {

    private TerminalText() {}

    public static String stripAnsi(String s) {
        String out = s
                .replaceAll("\u001B\\][^\u0007\u001B]*(\u0007|\u001B\\\\)", "")  // OSC
                .replaceAll("\u001B\\[[0-9;?]*[ -/]*[@-~]", "")                   // CSI
                .replaceAll("\u001B[()][A-Za-z0-9]", "")                          // charset
                .replaceAll("\u001B[=>78]", "");
        // hapus CR tanpa LF (kembali ke awal baris), sisakan CRLF menjadi LF
        out = out.replace("\r\n", "\n").replace("\r", "");
        return out;
    }
}

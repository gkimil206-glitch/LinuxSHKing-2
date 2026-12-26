package com.linuxshking;

/** Urutan byte untuk tombol khusus pada baris tombol (Tab, Esc, Ctrl+C, Ctrl+D). */
public final class ControlKeys {

    public static final String TAB = "\t";
    public static final String ESC = "\u001B";
    public static final String CTRL_C = "\u0003";
    public static final String CTRL_D = "\u0004";

    private ControlKeys() {}

    public static String sequenceFor(String label) {
        switch (label) {
            case "Tab":    return TAB;
            case "Esc":    return ESC;
            case "Ctrl+C": return CTRL_C;
            case "Ctrl+D": return CTRL_D;
            default: throw new IllegalArgumentException("tombol tidak dikenal: " + label);
        }
    }
}

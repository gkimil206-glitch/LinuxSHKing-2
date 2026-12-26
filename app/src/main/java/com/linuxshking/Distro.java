package com.linuxshking;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Daftar distro yang bisa dijalankan. Setiap distro punya rootfs tar.gz arm64,
 * shell bawaan, dan perintah pasang alat (Python, Node.js, git, compiler).
 */
public final class Distro {

    public final String id;
    public final String name;
    public final String rootfsUrl;
    public final List<String> shellArgv;
    public final String installToolsCommand;

    private Distro(String id, String name, String rootfsUrl, List<String> shellArgv, String installToolsCommand) {
        this.id = id;
        this.name = name;
        this.rootfsUrl = rootfsUrl;
        this.shellArgv = Collections.unmodifiableList(shellArgv);
        this.installToolsCommand = installToolsCommand;
    }

    /**
     * Ubuntu 24.04 base arm64. Bila nama berkas berubah di server, ganti URL di sini.
     * Sumber: https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/
     */
    public static final Distro UBUNTU = new Distro(
            "ubuntu",
            "Ubuntu 24.04",
            "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.3-base-arm64.tar.gz",
            Arrays.asList("/bin/bash", "--login", "-i"),
            "apt-get update && apt-get install -y python3 python3-pip python3-venv nodejs npm git build-essential curl");

    /**
     * Alpine minirootfs arm64. Sumber: https://alpinelinux.org/downloads/
     * Pastikan versi/patch di URL masih tersedia di dl-cdn.alpinelinux.org.
     */
    public static final Distro ALPINE = new Distro(
            "alpine",
            "Alpine 3.21",
            "https://dl-cdn.alpinelinux.org/alpine/v3.21/releases/aarch64/alpine-minirootfs-3.21.3-aarch64.tar.gz",
            Arrays.asList("/bin/sh", "-i"),
            "apk update && apk add python3 py3-pip nodejs npm git build-base curl");

    public static final List<Distro> ALL = Collections.unmodifiableList(Arrays.asList(UBUNTU, ALPINE));

    public static Distro byId(String id) {
        for (Distro d : ALL) if (d.id.equals(id)) return d;
        throw new IllegalArgumentException("distro tidak dikenal: " + id);
    }
}

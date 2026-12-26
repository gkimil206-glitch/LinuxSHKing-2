package com.linuxshking;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Menyusun perintah proot untuk menjalankan rootfs sebuah distro.
 * proot berjalan di user space (tanpa root): -0 memalsukan uid 0 di dalam rootfs.
 */
public final class ProotCommand {

    public static final String HOME = "/root";
    public static final String DEFAULT_PATH =
            "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin";

    private ProotCommand() {}

    public static List<String> build(String prootBinary, File rootfs, Distro distro) {
        List<String> a = new ArrayList<>(Arrays.asList(
                prootBinary,
                "-0",
                "--link2symlink",
                "-r", rootfs.getAbsolutePath(),
                "-b", "/dev",
                "-b", "/proc",
                "-b", "/sys",
                "-w", HOME));
        a.addAll(Arrays.asList(
                "/usr/bin/env", "-i",
                "HOME=" + HOME,
                "USER=root",
                "LOGNAME=root",
                "TERM=xterm-256color",
                "LANG=C.UTF-8",
                "PATH=" + DEFAULT_PATH));
        a.addAll(distro.shellArgv);
        return a;
    }
}

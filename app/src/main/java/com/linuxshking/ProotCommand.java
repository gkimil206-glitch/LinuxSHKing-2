package com.linuxshking;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Menyusun perintah proot untuk menjalankan rootfs Ubuntu.
 * proot berjalan di user space (tanpa root): -0 memalsukan uid 0 di dalam rootfs.
 */
public final class ProotCommand {

    public static final String UBUNTU_PATH = "/root";
    public static final String DEFAULT_PATH =
            "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin";

    private ProotCommand() {}

    /** argv lengkap: proot ... /usr/bin/env -i ... /bin/bash --login */
    public static List<String> build(String prootBinary, File rootfs, boolean useTmpBind) {
        List<String> a = new ArrayList<>(Arrays.asList(
                prootBinary,
                "-0",
                "--link2symlink",
                "-r", rootfs.getAbsolutePath(),
                "-b", "/dev",
                "-b", "/proc",
                "-b", "/sys",
                "-w", UBUNTU_PATH));
        if (useTmpBind) {
            a.add("-b");
            a.add("/data/local/tmp:/tmp");
        }
        a.addAll(Arrays.asList(
                "/usr/bin/env", "-i",
                "HOME=" + UBUNTU_PATH,
                "USER=root",
                "LOGNAME=root",
                "SHELL=/bin/bash",
                "TERM=xterm-256color",
                "LANG=C.UTF-8",
                "PATH=" + DEFAULT_PATH,
                "/bin/bash", "--login", "-i"));
        return a;
    }
}

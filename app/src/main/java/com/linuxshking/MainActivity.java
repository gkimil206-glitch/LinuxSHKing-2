package com.linuxshking;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.system.ErrnoException;
import android.system.Os;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {

    /**
     * Rootfs Ubuntu base arm64 (resmi). Jika nama berkas berubah di server Ubuntu,
     * ganti URL ini ke versi terbaru dari https://cdimage.ubuntu.com/ubuntu-base/releases/
     */
    static final String ROOTFS_URL =
            "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.3-base-arm64.tar.gz";

    private static final int BG = 0xFF000000;
    private static final int FG = 0xFF33FF33;

    private TextView output;
    private EditText input;
    private ScrollView scroll;
    private Button restartBtn;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile LinuxSession session;

    private final TarExtractor.LinkMaker links = (target, link) -> {
        try {
            Os.symlink(target, link.getPath());
        } catch (ErrnoException e) {
            throw new IOException("symlink gagal: " + e.getMessage(), e);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(8), dp(8), dp(8), dp(8));

        output = new TextView(this);
        styleText(output);
        output.setTextIsSelectable(true);
        scroll = new ScrollView(this);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        input = new EditText(this);
        styleText(input);
        input.setBackgroundColor(BG);
        input.setSingleLine(true);
        input.setHint("ketik perintah lalu Enter");
        input.setHintTextColor(0xFF226622);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE || enter) {
                sendInput();
                return true;
            }
            return false;
        });
        row.addView(input, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button send = new Button(this);
        send.setText("Kirim");
        send.setOnClickListener(v -> sendInput());
        row.addView(send);

        restartBtn = new Button(this);
        restartBtn.setText("Mulai ulang");
        restartBtn.setVisibility(View.GONE);
        restartBtn.setOnClickListener(v -> {
            restartBtn.setVisibility(View.GONE);
            startAll();
        });
        row.addView(restartBtn);

        root.addView(row);
        setContentView(root);

        append("LinuxSHKing - Ubuntu di Android\n\n");
        startAll();
    }

    /** Pasang rootfs bila perlu, lalu jalankan sesi shell. Berjalan di background. */
    private void startAll() {
        new Thread(() -> {
            try {
                File rootfs = new File(getFilesDir(), "ubuntu");
                File archive = new File(getCacheDir(), "ubuntu-base.tar.gz");
                RootfsInstaller.Progress p = this::postLine;

                if (!RootfsInstaller.isInstalled(rootfs)) {
                    RootfsInstaller.download(ROOTFS_URL, archive, p);
                    RootfsInstaller.install(archive, rootfs, links, p);
                }

                File prootBin = new File(getApplicationInfo().nativeLibraryDir, "libproot.so");
                if (!prootBin.exists()) {
                    postLine("libproot.so tidak ditemukan di " + prootBin.getParent() + "\n"
                            + "Taruh libproot.so (arm64) di app/src/main/jniLibs/arm64-v8a/ lalu build ulang.\n");
                    postFailed();
                    return;
                }

                File tmp = new File(getFilesDir(), "tmp");
                tmp.mkdirs();
                Map<String, String> env = new HashMap<>();
                env.put("PROOT_TMP_DIR", tmp.getAbsolutePath());
                File loader = new File(getApplicationInfo().nativeLibraryDir, "libproot-loader.so");
                if (loader.exists()) env.put("PROOT_LOADER", loader.getAbsolutePath());

                LinuxSession s = new LinuxSession(
                        ProotCommand.build(prootBin.getAbsolutePath(), rootfs, false),
                        env,
                        rootfs,
                        new LinuxSession.Listener() {
                            @Override
                            public void onOutput(String text) {
                                postLine(text);
                            }

                            @Override
                            public void onExit(int code) {
                                ui.post(() -> {
                                    append("\n[sesi selesai, kode " + code + "]\n");
                                    restartBtn.setVisibility(View.VISIBLE);
                                });
                            }
                        });
                session = s;
                ui.post(() -> input.requestFocus());
            } catch (IOException e) {
                postLine("Gagal: " + e.getMessage() + "\n");
                postFailed();
            }
        }, "lsk-setup").start();
    }

    private void sendInput() {
        LinuxSession s = session;
        String line = input.getText().toString();
        input.setText("");
        if (s == null || !s.isAlive()) {
            append("[belum tersambung]\n");
            return;
        }
        append(line + "\n");
        try {
            s.sendLine(line);
        } catch (IOException e) {
            append("[gagal mengirim: " + e.getMessage() + "]\n");
        }
    }

    private void postFailed() {
        ui.post(() -> restartBtn.setVisibility(View.VISIBLE));
    }

    private void postLine(String text) {
        ui.post(() -> append(text));
    }

    private void append(String text) {
        output.append(text);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    @Override
    protected void onDestroy() {
        LinuxSession s = session;
        if (s != null) s.close();
        super.onDestroy();
    }

    private void styleText(TextView tv) {
        tv.setTextColor(FG);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}

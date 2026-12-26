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
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int BG = 0xFF000000;
    private static final int FG = 0xFF33FF33;

    private Spinner distroPicker;
    private TextView output;
    private EditText input;
    private ScrollView scroll;
    private Button startBtn;
    private Button toolsBtn;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile LinuxSession session;
    private volatile Distro current;
    private volatile boolean setupRunning = false;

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

        // baris atas: pilih distro, mulai
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        List<String> names = new ArrayList<>();
        for (Distro d : Distro.ALL) names.add(d.name);
        distroPicker = new Spinner(this);
        distroPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        top.addView(distroPicker, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        startBtn = new Button(this);
        startBtn.setText("Mulai");
        startBtn.setOnClickListener(v -> startSelected());
        top.addView(startBtn);
        root.addView(top);

        output = new TextView(this);
        styleText(output);
        output.setTextIsSelectable(true);
        scroll = new ScrollView(this);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // baris bawah: input, kirim, pasang alat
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

        toolsBtn = new Button(this);
        toolsBtn.setText("Pasang alat");
        toolsBtn.setOnClickListener(v -> installTools());
        row.addView(toolsBtn);

        root.addView(row);
        setContentView(root);

        append("LinuxSHKing - Linux di Android\n");
        append("Pilih distro lalu tekan Mulai. Setelah terbuka, tekan 'Pasang alat'\n");
        append("untuk Python, Node.js, git, dan compiler.\n\n");
    }

    private Distro selected() {
        int pos = distroPicker.getSelectedItemPosition();
        return Distro.ALL.get(pos < 0 ? 0 : pos);
    }

    private void startSelected() {
        if (setupRunning) return;
        Distro d = selected();
        closeSession();
        current = d;
        setupRunning = true;
        startBtn.setEnabled(false);
        new Thread(() -> {
            try {
                File rootfs = new File(getFilesDir(), "distro-" + d.id);
                File archive = new File(getCacheDir(), d.id + "-base.tar.gz");
                RootfsInstaller.Progress p = this::postLine;

                if (!RootfsInstaller.isInstalled(rootfs)) {
                    RootfsInstaller.download(d.rootfsUrl, archive, p);
                    RootfsInstaller.install(archive, rootfs, links, p);
                }

                File prootBin = new File(getApplicationInfo().nativeLibraryDir, "libproot.so");
                if (!prootBin.exists()) {
                    postLine("libproot.so tidak ditemukan di " + prootBin.getParent() + "\n"
                            + "Taruh libproot.so (arm64) di app/src/main/jniLibs/arm64-v8a/ lalu build ulang.\n");
                    return;
                }

                File tmp = new File(getFilesDir(), "tmp");
                tmp.mkdirs();
                Map<String, String> env = new HashMap<>();
                env.put("PROOT_TMP_DIR", tmp.getAbsolutePath());
                File loader = new File(getApplicationInfo().nativeLibraryDir, "libproot-loader.so");
                if (loader.exists()) env.put("PROOT_LOADER", loader.getAbsolutePath());

                LinuxSession s = new LinuxSession(
                        ProotCommand.build(prootBin.getAbsolutePath(), rootfs, d),
                        env,
                        rootfs,
                        new LinuxSession.Listener() {
                            @Override
                            public void onOutput(String text) {
                                postLine(text);
                            }

                            @Override
                            public void onExit(int code) {
                                ui.post(() -> append("\n[sesi " + d.name + " selesai, kode " + code + "]\n"));
                            }
                        });
                session = s;
                postLine("[" + d.name + " siap]\n");
            } catch (IOException e) {
                postLine("Gagal: " + e.getMessage() + "\n");
            } finally {
                setupRunning = false;
                ui.post(() -> startBtn.setEnabled(true));
            }
        }, "lsk-setup").start();
    }

    private void installTools() {
        Distro d = current;
        if (d == null || !isAlive()) {
            append("[pilih distro dan tekan Mulai dulu]\n");
            return;
        }
        sendRaw(d.installToolsCommand);
    }

    private void sendInput() {
        String line = input.getText().toString();
        input.setText("");
        sendRaw(line);
    }

    /** Tampilkan baris di layar lalu kirim ke shell. */
    private void sendRaw(String line) {
        if (!isAlive()) {
            append("[belum tersambung, tekan Mulai]\n");
            return;
        }
        append(line + "\n");
        try {
            session.sendLine(line);
        } catch (IOException e) {
            append("[gagal mengirim: " + e.getMessage() + "]\n");
        }
    }

    private boolean isAlive() {
        LinuxSession s = session;
        return s != null && s.isAlive();
    }

    private void closeSession() {
        LinuxSession s = session;
        if (s != null) s.close();
        session = null;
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
        closeSession();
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

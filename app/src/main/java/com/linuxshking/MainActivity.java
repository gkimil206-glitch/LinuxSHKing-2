package com.linuxshking;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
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
import android.widget.HorizontalScrollView;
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


    private Spinner instancePicker;
    private Spinner distroPicker;
    private TextView output;
    private TextView statusView;
    private EditText input;
    private ScrollView scroll;
    private Button startBtn;
    private Button toolsBtn;
    private static final int REQ_PICK_EXE = 42;
    private final CommandHistory history = new CommandHistory();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private InstanceStore store;
    private final List<InstanceStore.Instance> instances = new ArrayList<>();
    private ArrayAdapter<String> instanceAdapter;
    private volatile LinuxSession session;
    private volatile InstanceStore.Instance running;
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
        try {
            store = new InstanceStore(new File(getFilesDir(), "instances"));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 8));

        // status bar
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.label(this, "LinuxSHKing", Ui.TEXT, 16);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        statusRow.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        statusView = Ui.label(this, "● Berhenti", Ui.MUTED, 12);
        statusRow.addView(statusView);
        root.addView(statusRow);

        // baris 1: pilih instance, Mulai, Ganti nama, Hapus
        LinearLayout row1 = new LinearLayout(this);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        instancePicker = new Spinner(this);
        instanceAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>());
        instancePicker.setAdapter(instanceAdapter);
        instancePicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        row1.addView(instancePicker, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        startBtn = smallButton("Mulai", v -> startSelected());
        row1.addView(startBtn);
        row1.addView(smallButton("Nama", v -> renameSelected()));
        row1.addView(smallButton("Hapus", v -> deleteSelected()));
        root.addView(row1);

        // baris 2: distro untuk instance baru, buat instance
        LinearLayout row2 = new LinearLayout(this);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        List<String> distroNames = new ArrayList<>();
        for (Distro d : Distro.ALL) distroNames.add(d.name);
        distroPicker = new Spinner(this);
        distroPicker.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, distroNames));
        row2.addView(distroPicker, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(smallButton("Baru", v -> createInstance()));
        root.addView(row2);

        output = Ui.terminalText(this);
        output.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        output.setBackground(Ui.rounded(this, 0xFF010409, 12, Ui.BORDER));
        scroll = new ScrollView(this);
        scroll.addView(output);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.setMargins(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        root.addView(scroll, sp);

        // baris tombol khusus
        HorizontalScrollView keysScroll = new HorizontalScrollView(this);
        LinearLayout keys = new LinearLayout(this);
        keys.setOrientation(LinearLayout.HORIZONTAL);
        keys.addView(smallButton("Tab", v -> sendControl(ControlKeys.TAB)));
        keys.addView(smallButton("Esc", v -> sendControl(ControlKeys.ESC)));
        keys.addView(smallButton("Ctrl+C", v -> sendControl(ControlKeys.CTRL_C)));
        keys.addView(smallButton("Ctrl+D", v -> sendControl(ControlKeys.CTRL_D)));
        keys.addView(smallButton("Atas", v -> input.setText(history.up(input.getText().toString()))));
        keys.addView(smallButton("Bawah", v -> input.setText(history.down(input.getText().toString()))));
        keysScroll.addView(keys);
        root.addView(keysScroll);

        // baris input
        LinearLayout row3 = new LinearLayout(this);
        row3.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this);
        input.setTextColor(Ui.TERM);
        input.setTypeface(android.graphics.Typeface.MONOSPACE);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        input.setBackground(Ui.rounded(this, Ui.SURFACE, 10, Ui.BORDER));
        input.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        input.setMinHeight(Ui.dp(this, 40));
        input.setSingleLine(true);
        input.setHint("ketik perintah lalu Enter");
        input.setHintTextColor(Ui.MUTED);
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
        row3.addView(input, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row3.addView(smallButton("Kirim", v -> sendInput()));
        toolsBtn = smallButton("Pasang alat", v -> installTools());
        row3.addView(toolsBtn);
        row3.addView(smallButton("Jalankan .exe", v -> pickExe()));
        root.addView(row3);

        setContentView(root);
        refreshInstances();

        append("LinuxSHKing - Linux di Android\n");
        append("Pilih instance (atau tekan Baru), lalu Mulai.\n");
        append("Tekan 'Pasang alat' untuk Python, Node.js, git, dan compiler.\n\n");
    }

    private Button smallButton(String text, View.OnClickListener l) {
        String variant = "Mulai".equals(text) || "Kirim".equals(text) || "Baru".equals(text) ? "primary"
                : "Hapus".equals(text) ? "danger" : "secondary";
        Button b = Ui.button(this, text, variant);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 4), 0, 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void setStatus(String text, int color) {
        ui.post(() -> {
            statusView.setText("● " + text);
            statusView.setTextColor(color);
        });
    }

    // ----- instance -----

    private void refreshInstances() {
        instances.clear();
        instances.addAll(store.list());
        instanceAdapter.clear();
        for (InstanceStore.Instance i : instances) {
            Distro d = Distro.byId(i.distroId);
            instanceAdapter.add(i.name + "  (" + d.name + ")");
        }
        instanceAdapter.notifyDataSetChanged();
    }

    private InstanceStore.Instance selectedInstance() {
        int pos = instancePicker.getSelectedItemPosition();
        if (pos < 0 || pos >= instances.size()) return null;
        return instances.get(pos);
    }

    private void createInstance() {
        Distro d = Distro.ALL.get(Math.max(0, distroPicker.getSelectedItemPosition()));
        try {
            InstanceStore.Instance inst = store.create("", d.id);
            refreshInstances();
            instancePicker.setSelection(instances.indexOf(inst));
            append("[instance baru: " + inst.name + "]\n");
        } catch (IOException e) {
            append("Gagal membuat instance: " + e.getMessage() + "\n");
        }
    }

    private void renameSelected() {
        InstanceStore.Instance inst = selectedInstance();
        if (inst == null) return;
        EditText field = new EditText(this);
        field.setText(inst.name);
        new AlertDialog.Builder(this)
                .setTitle("Ganti nama instance")
                .setView(field)
                .setPositiveButton("Simpan", (d, w) -> {
                    try {
                        store.rename(inst, field.getText().toString());
                        refreshInstances();
                    } catch (IOException e) {
                        append("Gagal mengganti nama: " + e.getMessage() + "\n");
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void deleteSelected() {
        InstanceStore.Instance inst = selectedInstance();
        if (inst == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Hapus " + inst.name + "?")
                .setMessage("Semua file di dalam instance ini akan dihapus.")
                .setPositiveButton("Hapus", (d, w) -> {
                    if (running != null && running.id.equals(inst.id)) closeSession();
                    try {
                        store.delete(inst);
                        refreshInstances();
                        append("[instance " + inst.name + " dihapus]\n");
                    } catch (IOException e) {
                        append("Gagal menghapus: " + e.getMessage() + "\n");
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ----- sesi -----

    private void startSelected() {
        if (setupRunning) return;
        InstanceStore.Instance inst = selectedInstance();
        if (inst == null) {
            append("[buat instance dulu dengan tombol Baru]\n");
            return;
        }
        Distro d = Distro.byId(inst.distroId);
        closeSession();
        running = inst;
        setupRunning = true;
        setStatus("Menyiapkan " + inst.name + "...", Ui.WARN);
        startBtn.setEnabled(false);
        new Thread(() -> {
            try {
                File rootfs = store.rootfsOf(inst);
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
                                setStatus("Berhenti", Ui.MUTED);
                                ui.post(() -> append("\n[sesi " + inst.name + " selesai, kode " + code + "]\n"));
                            }
                        });
                session = s;
                setStatus("Berjalan: " + inst.name, Ui.OK);
                postLine("[" + inst.name + " (" + d.name + ") siap]\n");
            } catch (IOException e) {
                postLine("Gagal: " + e.getMessage() + "\n");
            } finally {
                setupRunning = false;
                ui.post(() -> startBtn.setEnabled(true));
            }
        }, "lsk-setup").start();
    }

    private void installTools() {
        InstanceStore.Instance inst = running;
        if (inst == null || !isAlive()) {
            append("[pilih instance dan tekan Mulai dulu]\n");
            return;
        }
        sendRaw(Distro.byId(inst.distroId).installToolsCommand);
    }

    /** Buka pemilih file Android (tanpa izin penyimpanan khusus). */
    private void pickExe() {
        if (!isAlive()) {
            append("[pilih instance dan tekan Mulai dulu]\n");
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK_EXE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK_EXE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        InstanceStore.Instance inst = running;
        if (inst == null || !isAlive()) {
            append("[instance sudah berhenti, tekan Mulai lagi]\n");
            return;
        }
        String name = displayName(uri);
        new Thread(() -> {
            try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("tidak bisa membuka file");
                File rootfs = store.rootfsOf(inst);
                String guest = ExeLauncher.copyIntoRootfs(rootfs, name, in);
                postLine("[disalin ke " + guest + "]\n");
                if (!ExeLauncher.wineInstalled(rootfs)) {
                    postLine("Wine belum terpasang di " + inst.name + ".\n"
                            + "File sudah disalin. Pasang Wine dulu (lihat README), lalu jalankan ulang.\n");
                    return;
                }
                LinuxSession s = session;
                if (s == null || !s.isAlive()) {
                    postLine("[sesi sudah berhenti]\n");
                    return;
                }
                String cmd = ExeLauncher.wineCommand(guest);
                ui.post(() -> append(cmd + "\n"));
                s.sendLine(cmd);
            } catch (IOException | IllegalArgumentException e) {
                postLine("Gagal menjalankan .exe: " + e.getMessage() + "\n");
            }
        }, "lsk-exe").start();
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (RuntimeException ignored) {
            // fallback di bawah
        }
        return uri.getLastPathSegment() == null ? "" : uri.getLastPathSegment();
    }

    private void sendInput() {
        String line = input.getText().toString();
        input.setText("");
        history.add(line);
        sendRaw(line);
    }

    private void sendControl(String seq) {
        if (!isAlive()) {
            append("[belum tersambung, tekan Mulai]\n");
            return;
        }
        try {
            session.sendRaw(seq);
        } catch (IOException e) {
            append("[gagal mengirim: " + e.getMessage() + "]\n");
        }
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
        running = null;
        setStatus("Berhenti", Ui.MUTED);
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

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}

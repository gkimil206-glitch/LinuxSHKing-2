package com.linuxshking;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

public class MainActivity extends Activity {

    private static final int BG = 0xFF000000;
    private static final int FG = 0xFF33FF33;

    private Terminal terminal;
    private TextView output;
    private TextView promptView;
    private EditText input;
    private ScrollView scroll;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        File home = new File(getFilesDir(), "home");
        terminal = new Terminal(home);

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

        promptView = new TextView(this);
        styleText(promptView);

        input = new EditText(this);
        styleText(input);
        input.setBackgroundColor(BG);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || enter) {
                submit();
                return true;
            }
            return false;
        });

        row.addView(promptView);
        row.addView(input, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);

        setContentView(root);
        append(Terminal.BANNER + "\n");
        refreshPrompt();
        input.requestFocus();
    }

    private void submit() {
        if (busy) return;
        String line = input.getText().toString();
        input.setText("");
        append(terminal.prompt() + line + "\n");
        busy = true;
        new Thread(() -> {
            Terminal.Result r = terminal.execute(line);
            ui.post(() -> {
                if (r.clear) {
                    output.setText("");
                } else if (!r.output.isEmpty()) {
                    append(r.output);
                }
                busy = false;
                if (r.exit) {
                    finish();
                    return;
                }
                refreshPrompt();
            });
        }, "lsk-shell").start();
    }

    private void refreshPrompt() {
        promptView.setText(terminal.prompt());
    }

    private void append(String text) {
        output.append(text);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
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

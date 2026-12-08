package ru.evgeniy.multiki;

import android.app.Activity;
import android.text.InputType;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.Random;

public class ParentGate {
    public interface Done { void ok(); }

    public static void ask(Activity a, Done done) {
        Random r = new Random();
        int x = 2 + r.nextInt(8);
        int y = 2 + r.nextInt(8);
        int answer = x * y;
        EditText input = new EditText(a);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_NORMAL);
        input.setSingleLine(true);
        input.setMaxLines(1);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setSelectAllOnFocus(false);
        input.setTextSize(22);
        input.setHint("Ответ");
        input.setContentDescription("Ответ на вопрос для родителя");
        AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle(R.string.parent_gate_title)
                .setMessage(a.getString(R.string.parent_gate_question, x, y))
                .setView(input)
                .setPositiveButton(R.string.parent_gate_ok, null)
                .setNegativeButton(R.string.parent_gate_cancel, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Runnable verify = () -> {
                    String t = input.getText() == null ? "" : input.getText().toString().trim();
                    if (TextUtils.isEmpty(t)) {
                        input.setError("Введите ответ");
                        input.requestFocus();
                        return;
                    }
                    try {
                        if (Integer.parseInt(t) == answer) {
                            dialog.dismiss();
                            done.ok();
                        } else {
                            Toast.makeText(a, R.string.parent_gate_wrong, Toast.LENGTH_SHORT).show();
                            input.selectAll();
                            input.requestFocus();
                        }
                    } catch (Exception e) {
                        Toast.makeText(a, R.string.parent_gate_wrong, Toast.LENGTH_SHORT).show();
                        input.selectAll();
                        input.requestFocus();
                    }
            };
            ok.setOnClickListener(v -> verify.run());
            input.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    verify.run();
                    return true;
                }
                return false;
            });
            input.requestFocus();
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });
        dialog.show();
    }
}

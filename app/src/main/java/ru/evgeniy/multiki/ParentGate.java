package ru.evgeniy.multiki;

import android.app.Activity;
import android.text.InputType;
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
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextSize(22);
        input.setHint("Ответ");
        AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle(R.string.parent_gate_title)
                .setMessage(a.getString(R.string.parent_gate_question, x, y))
                .setView(input)
                .setPositiveButton(R.string.parent_gate_ok, null)
                .setNegativeButton(R.string.parent_gate_cancel, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setOnClickListener(v -> {
                    String t = input.getText() == null ? "" : input.getText().toString().trim();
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
            });
            input.requestFocus();
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });
        dialog.show();
    }
}

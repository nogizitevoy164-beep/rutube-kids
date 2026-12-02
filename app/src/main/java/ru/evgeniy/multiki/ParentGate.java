package ru.evgeniy.multiki;

import android.app.Activity;
import android.text.InputType;
import android.widget.EditText;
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
        new AlertDialog.Builder(a)
                .setTitle(R.string.parent_gate_title)
                .setMessage(a.getString(R.string.parent_gate_question, x, y))
                .setView(input)
                .setPositiveButton(R.string.parent_gate_ok, (d, w) -> {
                    String t = input.getText() == null ? "" : input.getText().toString().trim();
                    try {
                        if (Integer.parseInt(t) == answer) {
                            done.ok();
                        } else {
                            Toast.makeText(a, R.string.parent_gate_wrong, Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(a, R.string.parent_gate_wrong, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.parent_gate_cancel, null)
                .show();
    }
}

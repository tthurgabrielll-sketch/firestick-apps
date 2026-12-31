package tv.updates;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.Locale;

public final class Sources {
    static final String DEFAULT = "tthurgabrielll-sketch/firestick-apps";

    static String normalize(String input) {
        String value = input.trim().toLowerCase(Locale.ROOT)
            .replaceFirst("^https://github[.]com/", "")
            .replaceFirst("/$", "").replaceFirst("[.]git$", "");
        if (!value.matches("[a-z0-9](?:[a-z0-9-]{0,37}[a-z0-9])?/[a-z0-9_.-]{1,100}")
                || value.endsWith("/.") || value.endsWith("/..")) {
            throw new IllegalArgumentException();
        }
        return value;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("update_sources", 0);
    }

    public static String[] all(Context context) {
        SharedPreferences p = prefs(context);
        String first = p.getString("primary", DEFAULT);
        String second = p.getString("backup", "");
        return second.isEmpty() ? new String[]{first} : new String[]{first, second};
    }

    private static EditText field(Activity a, LinearLayout box, String hint, String value) {
        EditText edit = new EditText(a);
        edit.setSingleLine(true);
        edit.setHint(hint);
        edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        edit.setText(value);
        edit.setSelectAllOnFocus(true);
        box.addView(edit);
        return edit;
    }

    public static void edit(Activity a, Runnable check) {
        String[] current = all(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(36, 0, 36, 0);
        EditText first = field(a, box, "Principal", current[0]);
        EditText second = field(a, box, "Reserva (opcional)", current.length > 1 ? current[1] : "");
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("GitHub • Principal e reserva")
            .setMessage("Use conta/repositório ou o link do GitHub. Se o primeiro falhar, tentaremos o segundo.")
            .setView(box).setPositiveButton("Salvar e verificar", null)
            .setNeutralButton("Restaurar", null).setNegativeButton("Cancelar", null).show();
        dialog.getButton(-3).setOnClickListener(v -> {
            first.setText(DEFAULT);
            second.setText("");
        });
        dialog.getButton(-1).setOnClickListener(v -> {
            String main, backup;
            try { main = normalize(first.getText().toString()); }
            catch (IllegalArgumentException e) { first.setError("Use conta/repositório"); first.requestFocus(); return; }
            String raw = second.getText().toString().trim();
            try { backup = raw.isEmpty() ? "" : normalize(raw); }
            catch (IllegalArgumentException e) { second.setError("Use conta/repositório"); second.requestFocus(); return; }
            if (main.equals(backup)) { second.setError("Escolha outro repositório"); second.requestFocus(); return; }
            prefs(a).edit().putString("primary", main).putString("backup", backup).apply();
            dialog.dismiss();
            check.run();
        });
    }
}

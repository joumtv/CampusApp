package com.example.campusapp2;

import android.content.Context;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/** Builds a Material form dialog from a list of fields, so we don't need one XML per form. */
public class FormDialog {
    public static final int TEXT = 0, NUMBER = 1, PHONE = 2, EMAIL = 3, PASSWORD = 4, CHOICE = 5;

    public static class Field {
        final String label;
        int type;
        String value = "";
        String[] options;
        boolean enabled = true;

        public Field(String label, int type) { this.label = label; this.type = type; }
        public Field value(String v) { value = v == null ? "" : v; return this; }
        public Field options(String... o) { options = o; type = CHOICE; return this; }
        public Field locked() { enabled = false; return this; }
    }

    public interface Callback {
        /** Validate and save. Call close.run() only when the save succeeded. */
        void onSubmit(String[] values, Runnable close);
    }

    public static void show(Context c, String title, List<Field> fields, Callback cb) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(c, 20);
        box.setPadding(pad, Ui.dp(c, 8), pad, 0);

        List<EditText> inputs = new ArrayList<>();
        for (Field f : fields) {
            TextInputLayout til;
            EditText et;
            if (f.type == CHOICE) {
                til = new TextInputLayout(c, null, com.google.android.material.R.attr.textInputOutlinedExposedDropdownMenuStyle);
                MaterialAutoCompleteTextView ac = new MaterialAutoCompleteTextView(til.getContext());
                ac.setSimpleItems(f.options);
                ac.setText(f.value.isEmpty() ? f.options[0] : f.value, false);
                et = ac;
            } else {
                til = new TextInputLayout(c, null, com.google.android.material.R.attr.textInputOutlinedStyle);
                et = new TextInputEditText(til.getContext());
                et.setText(f.value);
                switch (f.type) {
                    case NUMBER: et.setInputType(InputType.TYPE_CLASS_NUMBER); break;
                    case PHONE: et.setInputType(InputType.TYPE_CLASS_PHONE); break;
                    case EMAIL: et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS); break;
                    case PASSWORD: et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); break;
                    default: et.setInputType(InputType.TYPE_CLASS_TEXT);
                }
            }
            til.setHint(f.label);
            et.setEnabled(f.enabled);
            til.addView(et, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(c, 10);
            box.addView(til, lp);
            inputs.add(et);
        }

        ScrollView sv = new ScrollView(c);
        sv.addView(box);
        AlertDialog d = new MaterialAlertDialogBuilder(c)
                .setTitle(title).setView(sv)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String[] vals = new String[inputs.size()];
            for (int i = 0; i < vals.length; i++) {
                String raw = inputs.get(i).getText().toString();
                vals[i] = fields.get(i).type == PASSWORD ? raw : raw.trim();   // keep spaces inside passwords
            }
            cb.onSubmit(vals, d::dismiss);
        }));
        d.show();
    }
}

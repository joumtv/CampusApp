package com.example.campusapp2;

import android.content.Context;
import android.net.Uri;

import androidx.activity.result.ActivityResultCaller;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Asks "Excel or CSV?", then opens Android's "save file" screen.
 * Create it as a field of a Fragment/Activity:  new ExportPicker(this, (uri, xlsx) -> ...)
 */
public class ExportPicker {
    public interface Writer { void write(Uri uri, boolean xlsx); }

    private final ActivityResultLauncher<String> csvLauncher, xlsxLauncher;

    public ExportPicker(ActivityResultCaller caller, Writer writer) {
        csvLauncher = caller.registerForActivityResult(
                new ActivityResultContracts.CreateDocument(TableIO.MIME_CSV),
                uri -> { if (uri != null) writer.write(uri, false); });
        xlsxLauncher = caller.registerForActivityResult(
                new ActivityResultContracts.CreateDocument(TableIO.MIME_XLSX),
                uri -> { if (uri != null) writer.write(uri, true); });
    }

    /** baseName has no extension, e.g. "students". */
    public void launch(Context c, String baseName) {
        new MaterialAlertDialogBuilder(c)
                .setTitle("Export as")
                .setItems(new String[]{"Excel (.xlsx)", "CSV (.csv)"}, (d, which) -> {
                    if (which == 0) xlsxLauncher.launch(baseName + ".xlsx");
                    else csvLauncher.launch(baseName + ".csv");
                }).show();
    }
}

package com.example.campusapp2;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.firebase.firestore.FirebaseFirestore;

public class ImportExportFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private boolean students = true;
    private TextView tvReady;
    private MaterialButton btnExport;

    private final ExportPicker exportPicker = new ExportPicker(this, (uri, xlsx) -> export(uri, xlsx));

    private final ExportPicker templatePicker = new ExportPicker(this,
            (uri, xlsx) -> DataTransfer.writeTemplate(requireContext(), uri, students, xlsx));

    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                Context c = requireContext();
                DataTransfer.Done done = msg -> Ui.toast(c, msg);
                if (students) DataTransfer.importStudents(c, uri, done);
                else DataTransfer.importCertificates(c, uri, null, done);
            });

    private void export(Uri uri, boolean xlsx) {
        Context c = requireContext();
        if (students) db.collection("students").get()
                .addOnSuccessListener(q -> DataTransfer.exportStudents(c, uri, q.toObjects(Student.class), xlsx))
                .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
        else db.collection("certificates").get()
                .addOnSuccessListener(q -> DataTransfer.exportCertificates(c, uri, q.toObjects(Certificate.class), xlsx))
                .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        View v = inflater.inflate(R.layout.fragment_import_export, container, false);
        tvReady = v.findViewById(R.id.tvReady);
        btnExport = v.findViewById(R.id.btnExport);

        v.findViewById(R.id.importCard).setVisibility(Session.canEditStudents() ? View.VISIBLE : View.GONE);

        MaterialButtonToggleGroup toggle = v.findViewById(R.id.toggle);
        toggle.check(R.id.btnStudents);
        toggle.addOnButtonCheckedListener((g, id, checked) -> {
            if (!checked) return;
            students = id == R.id.btnStudents;
            refreshCount();
        });

        btnExport.setOnClickListener(x -> exportPicker.launch(requireContext(), students ? "students" : "certificates"));
        v.findViewById(R.id.btnTemplate).setOnClickListener(x ->
                templatePicker.launch(requireContext(), students ? "students_template" : "certificates_template"));
        v.findViewById(R.id.btnChoose).setOnClickListener(x -> importLauncher.launch(new String[]{"*/*"}));
        refreshCount();
        return v;
    }

    private void refreshCount() {
        btnExport.setText(students ? "Export students" : "Export certificates");
        tvReady.setText("Counting…");
        db.collection(students ? "students" : "certificates").get().addOnSuccessListener(q -> {
            if (getView() != null) tvReady.setText(q.size() + " records ready to export");
        }).addOnFailureListener(e -> {
            if (getView() != null) tvReady.setText("Could not load the record count");
        });
    }
}

package com.example.campusapp2;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Full student information + that student's certificates (view / add / edit / delete / import / export). */
public class StudentDetailActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "student_id";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private String id;
    private Student student;
    private List<Certificate> certs = new ArrayList<>();
    private ListenerRegistration regStudent, regCerts;
    private GenericAdapter<Certificate> adapter;
    private TextView tvAvatar, tvName, tvEmail, tvStatus, tvCertCount;
    private LinearLayout info;

    private final ExportPicker exportPicker = new ExportPicker(this,
            (uri, xlsx) -> DataTransfer.exportCertificates(this, uri, certs, xlsx));

    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> { if (uri != null) DataTransfer.importCertificates(this, uri, id, msg -> Ui.toast(this, msg)); });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_detail);
        id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null) { finish(); return; }   // opened without a student

        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setNavigationIcon(R.drawable.ic_arrow_back);
        tb.setNavigationOnClickListener(v -> finish());

        tvAvatar = findViewById(R.id.tvAvatar);
        tvName = findViewById(R.id.tvName);
        tvEmail = findViewById(R.id.tvEmail);
        tvStatus = findViewById(R.id.tvStatus);
        tvCertCount = findViewById(R.id.tvCertCount);
        info = findViewById(R.id.info);

        LinearLayout studentButtons = findViewById(R.id.studentButtons);
        LinearLayout certButtons = findViewById(R.id.certButtons);
        certButtons.addView(Ui.button(this, "Export", R.drawable.ic_download, false,
                x -> exportPicker.launch(this, "certificates_" + id)));
        if (Session.canEditStudents()) {
            studentButtons.addView(Ui.button(this, "Edit student", R.drawable.ic_edit, false, x -> {
                if (student != null) Actions.studentForm(this, student);
            }));
            studentButtons.addView(Ui.button(this, "Delete", R.drawable.ic_delete, false, x -> {
                if (student != null) Actions.deleteStudent(this, student);
            }));
            certButtons.addView(Ui.button(this, "Import", R.drawable.ic_upload, false, x -> importLauncher.launch(new String[]{"*/*"})));
            certButtons.addView(Ui.button(this, "Add certificate", R.drawable.ic_add, true, x -> Actions.certificateForm(this, null, id)));
        }

        adapter = new GenericAdapter<>(R.layout.item_certificate, (row, k) -> Actions.bindCertificate(this, row, k, false));
        RecyclerView rv = findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        regStudent = db.collection("students").document(id).addSnapshotListener((d, e) -> {
            if (e != null) { Ui.toast(this, "Could not load data: " + e.getMessage()); return; }
            if (d == null) return;
            if (!d.exists()) { finish(); return; }   // deleted
            student = d.toObject(Student.class);
            bind();
        });
        regCerts = db.collection("certificates").whereEqualTo("studentId", id).addSnapshotListener((q, e) -> {
            if (e != null) { Ui.toast(this, "Could not load data: " + e.getMessage()); return; }
            if (q == null) return;
            certs = q.toObjects(Certificate.class);
            Collections.sort(certs, (a, z) -> z.issueDate.compareTo(a.issueDate));
            tvCertCount.setText(certs.size() + " certificates");
            adapter.submit(certs);
        });
    }

    private void bind() {
        Ui.avatar(tvAvatar, student.name);
        tvName.setText(student.name);
        tvEmail.setText(student.email);
        Ui.chip(tvStatus, student.status, "Active".equals(student.status));
        info.removeAllViews();
        addRow("Student ID", student.studentId);
        addRow("Program", student.program);
        addRow("Year", "Year " + student.year);
        addRow("Status", student.status);
        addRow("Enrollment date", student.enrollmentDate);
        addRow("Email", student.email);
    }

    private void addRow(String label, String value) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_info_row, info, false);
        ((TextView) row.findViewById(R.id.label)).setText(label);
        ((TextView) row.findViewById(R.id.value)).setText(value);
        info.addView(row);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (regStudent != null) regStudent.remove();
        if (regCerts != null) regCerts.remove();
    }
}

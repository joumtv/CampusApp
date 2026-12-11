package com.example.campusapp2;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Add / edit / delete dialogs for students and certificates, shared by several screens. */
public class Actions {

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    // ---------------- students ----------------
    public static void studentForm(Context c, Student s) {
        final boolean edit = s != null;
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        FormDialog.Field idField = new FormDialog.Field("Student ID (e.g. ST-2024009)", FormDialog.TEXT).value(edit ? s.studentId : "");
        if (edit) idField.locked();

        List<FormDialog.Field> f = new ArrayList<>();
        f.add(idField);
        f.add(new FormDialog.Field("Full name", FormDialog.TEXT).value(edit ? s.name : ""));
        f.add(new FormDialog.Field("Email", FormDialog.EMAIL).value(edit ? s.email : ""));
        f.add(new FormDialog.Field("Program", FormDialog.TEXT).value(edit ? s.program : ""));
        f.add(new FormDialog.Field("Year (1-4)", FormDialog.NUMBER).value(edit ? String.valueOf(s.year) : "1"));
        f.add(new FormDialog.Field("Status", FormDialog.CHOICE).options("Active", "Inactive").value(edit ? s.status : "Active"));
        f.add(new FormDialog.Field("Enrollment date (yyyy-MM-dd)", FormDialog.TEXT).value(edit ? s.enrollmentDate : today()));

        FormDialog.show(c, edit ? "Edit student" : "Add student", f, (v, close) -> {
            if (v[0].isEmpty() || v[1].isEmpty()) { Ui.toast(c, "Student ID and name are required"); return; }
            if (v[0].contains("/")) { Ui.toast(c, "Student ID cannot contain '/'"); return; }
            Student n = new Student();
            n.studentId = v[0]; n.name = v[1]; n.email = v[2]; n.program = v[3];
            try { n.year = Integer.parseInt(v[4]); } catch (NumberFormatException e) { n.year = 1; }
            n.status = v[5]; n.enrollmentDate = v[6];

            DocumentReference ref = db.collection("students").document(n.studentId);
            if (edit) {
                ref.set(n).addOnSuccessListener(x -> { Ui.toast(c, "Student updated"); close.run(); })
                        .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
            } else {
                ref.get().addOnSuccessListener(d -> {
                    if (d.exists()) { Ui.toast(c, "That student ID already exists"); return; }
                    ref.set(n).addOnSuccessListener(x -> { Ui.toast(c, "Student added"); close.run(); })
                            .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
                }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
            }
        });
    }

    public static void deleteStudent(Context c, Student s) {
        new MaterialAlertDialogBuilder(c)
                .setTitle("Delete student?")
                .setMessage("This also deletes all certificates of " + s.name + ".")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    db.collection("certificates").whereEqualTo("studentId", s.studentId).get().addOnSuccessListener(q -> {
                        WriteBatch b = db.batch();
                        for (com.google.firebase.firestore.DocumentSnapshot doc : q.getDocuments()) b.delete(doc.getReference());
                        b.delete(db.collection("students").document(s.studentId));
                        b.commit().addOnSuccessListener(x -> Ui.toast(c, "Student deleted"))
                                .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
                    }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
                }).show();
    }

    // ---------------- certificates ----------------
    /**
     * cert == null  -> add.  forcedStudentId != null -> student is fixed (student details page).
     * When adding from the Certificates screen you may type SEVERAL student IDs separated by commas:
     * the app creates one certificate record per student (code becomes CODE-STUDENTID).
     */
    public static void certificateForm(Context c, Certificate cert, String forcedStudentId) {
        final boolean edit = cert != null;
        final boolean many = !edit && forcedStudentId == null;
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        FormDialog.Field code = new FormDialog.Field("Certificate code (e.g. PY-101)", FormDialog.TEXT).value(edit ? cert.code : "");
        if (edit) code.locked();
        FormDialog.Field sid = new FormDialog.Field(many ? "Student ID(s), separated by commas" : "Student ID", FormDialog.TEXT)
                .value(edit ? cert.studentId : (forcedStudentId != null ? forcedStudentId : ""));
        if (edit || forcedStudentId != null) sid.locked();

        List<FormDialog.Field> f = new ArrayList<>();
        f.add(code);
        f.add(new FormDialog.Field("Title", FormDialog.TEXT).value(edit ? cert.title : ""));
        f.add(sid);
        f.add(new FormDialog.Field("Issued by", FormDialog.TEXT).value(edit ? cert.issuedBy : ""));
        f.add(new FormDialog.Field("Issue date (yyyy-MM-dd)", FormDialog.TEXT).value(edit ? cert.issueDate : today()));

        FormDialog.show(c, edit ? "Edit certificate" : "Add certificate", f, (v, close) -> {
            if (v[0].isEmpty() || v[1].isEmpty() || v[2].isEmpty()) { Ui.toast(c, "Code, title and student ID are required"); return; }
            if (v[0].contains("/")) { Ui.toast(c, "Code cannot contain '/'"); return; }
            if (many) { addForMany(c, db, v, close); return; }

            db.collection("students").document(v[2]).get().addOnSuccessListener(sd -> {
                if (!sd.exists()) { Ui.toast(c, "No student with ID " + v[2]); return; }
                Certificate n = new Certificate();
                n.code = v[0]; n.title = v[1]; n.studentId = v[2];
                n.studentName = sd.getString("name") == null ? "" : sd.getString("name");
                n.issuedBy = v[3]; n.issueDate = v[4];
                DocumentReference ref = db.collection("certificates").document(n.code);
                if (edit) {
                    ref.set(n).addOnSuccessListener(x -> { Ui.toast(c, "Certificate updated"); close.run(); })
                            .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
                } else {
                    ref.get().addOnSuccessListener(d -> {
                        if (d.exists()) { Ui.toast(c, "That certificate code already exists"); return; }
                        ref.set(n).addOnSuccessListener(x -> { Ui.toast(c, "Certificate added"); close.run(); })
                                .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
                    });
                }
            }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
        });
    }

    /** One certificate record per student ID typed in the form (max 15 at once; use Import for more). */
    private static void addForMany(Context c, FirebaseFirestore db, String[] v, Runnable close) {
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String s : v[2].split("[,;\\s]+")) if (!s.isEmpty()) ids.add(s);
        if (ids.isEmpty()) { Ui.toast(c, "Enter at least one student ID"); return; }
        if (ids.size() > 15) { Ui.toast(c, "Maximum 15 students at once. Use Import for more."); return; }

        db.collection("students").get().addOnSuccessListener(sq -> {
            Map<String, String> names = new HashMap<>();
            for (DocumentSnapshot d : sq) names.put(d.getId(), d.getString("name") == null ? "" : d.getString("name"));

            List<String> missing = new ArrayList<>();
            List<Certificate> certs = new ArrayList<>();
            List<DocumentReference> refs = new ArrayList<>();
            List<Task<DocumentSnapshot>> checks = new ArrayList<>();
            for (String id : ids) {
                if (!names.containsKey(id)) { missing.add(id); continue; }
                Certificate n = new Certificate();
                n.code = ids.size() == 1 ? v[0] : v[0] + "-" + id;     // codes must be unique per record
                n.title = v[1]; n.studentId = id; n.studentName = names.get(id);
                n.issuedBy = v[3]; n.issueDate = v[4];
                DocumentReference ref = db.collection("certificates").document(n.code);
                certs.add(n); refs.add(ref); checks.add(ref.get());
            }
            if (certs.isEmpty()) { Ui.toast(c, "No student found for: " + TextUtils.join(", ", missing)); return; }

            Tasks.whenAllSuccess(checks).addOnSuccessListener(results -> {
                WriteBatch b = db.batch();
                int added = 0, existed = 0;
                for (int i = 0; i < certs.size(); i++) {
                    if (((DocumentSnapshot) results.get(i)).exists()) { existed++; continue; }
                    b.set(refs.get(i), certs.get(i));
                    added++;
                }
                if (added == 0) { Ui.toast(c, "Nothing added: those certificate codes already exist"); return; }
                String msg = "Certificate given to " + added + " student(s)";
                if (existed > 0) msg += ", " + existed + " already had it";
                if (!missing.isEmpty()) msg += ". Not found: " + TextUtils.join(", ", missing);
                final String done = msg;
                b.commit().addOnSuccessListener(x -> { Ui.toast(c, done); close.run(); })
                        .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
            }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
        }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
    }

    public static void deleteCertificate(Context c, Certificate k) {
        new MaterialAlertDialogBuilder(c)
                .setTitle("Delete certificate?")
                .setMessage(k.title + " (" + k.code + ")")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) ->
                        FirebaseFirestore.getInstance().collection("certificates").document(k.id).delete()
                                .addOnSuccessListener(x -> Ui.toast(c, "Certificate deleted"))
                                .addOnFailureListener(e -> Ui.toast(c, e.getMessage())))
                .show();
    }

    /** Fills an item_certificate row. */
    public static void bindCertificate(Context c, View v, Certificate k, boolean showStudent) {
        ((TextView) v.findViewById(R.id.title)).setText(k.title);
        ((TextView) v.findViewById(R.id.sub1)).setText(k.code + (showStudent ? " · " + k.studentName + " (" + k.studentId + ")" : ""));
        ((TextView) v.findViewById(R.id.sub2)).setText(k.issuedBy + " · " + k.issueDate);
        View edit = v.findViewById(R.id.edit), del = v.findViewById(R.id.delete);
        int vis = Session.canEditStudents() ? View.VISIBLE : View.GONE;
        edit.setVisibility(vis);
        del.setVisibility(vis);
        edit.setOnClickListener(x -> certificateForm(c, k, null));
        del.setOnClickListener(x -> deleteCertificate(c, k));
    }
}
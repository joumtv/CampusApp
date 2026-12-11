package com.example.campusapp2;

import android.content.Context;
import android.net.Uri;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Excel (.xlsx) and CSV import/export for students and certificates. */
public class DataTransfer {
    public static final String[] STUDENT_HEADER = {"studentId", "name", "email", "program", "year", "status", "enrollmentDate"};
    public static final String[] CERT_HEADER = {"code", "title", "studentId", "issuedBy", "issueDate"};

    public interface Done { void done(String message); }

    // ---------- export ----------
    public static void exportStudents(Context c, Uri uri, List<Student> list, boolean xlsx) {
        List<String[]> rows = new ArrayList<>();
        for (Student s : list)
            rows.add(new String[]{s.studentId, s.name, s.email, s.program, String.valueOf(s.year), s.status, s.enrollmentDate});
        write(c, uri, STUDENT_HEADER, rows, list.size() + " students exported", xlsx);
    }

    public static void exportCertificates(Context c, Uri uri, List<Certificate> list, boolean xlsx) {
        List<String[]> rows = new ArrayList<>();
        for (Certificate k : list)
            rows.add(new String[]{k.code, k.title, k.studentId, k.issuedBy, k.issueDate});
        write(c, uri, CERT_HEADER, rows, list.size() + " certificates exported", xlsx);
    }

    public static void writeTemplate(Context c, Uri uri, boolean students, boolean xlsx) {
        write(c, uri, students ? STUDENT_HEADER : CERT_HEADER, new ArrayList<>(), "Template saved", xlsx);
    }

    private static void write(Context c, Uri uri, String[] header, List<String[]> rows, String ok, boolean xlsx) {
        try {
            TableIO.write(c, uri, header, rows, xlsx);
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(c)
                    .setTitle("Export successful")
                    .setMessage(ok + ".\n\nWould you like to open the file now?")
                    .setNegativeButton("Close", null)
                    .setPositiveButton("Open file", (d, w) -> openFile(c, uri, xlsx))
                    .show();
        } catch (IOException e) {
            Ui.toast(c, "Export failed: " + e.getMessage());
        }
    }

    public static void openFile(Context c, Uri uri, boolean xlsx) {
        try {
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW);
            intent.setDataAndType(uri, xlsx ? TableIO.MIME_XLSX : TableIO.MIME_CSV);
            intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(android.content.Intent.createChooser(intent, "Open file with"));
        } catch (Exception e) {
            Ui.toast(c, "No app available to open this file");
        }
    }

    // ---------- import ----------
    // Batches are limited to 15 writes because Firestore security rules may use only 20 lookups per batched write.
    // The row checks below mirror the security rules, so one bad row cannot make a whole batch fail.
    public static void importStudents(Context c, Uri uri, Done done) {
        final List<String[]> rows = read(c, uri, done);
        if (rows == null) return;
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        List<Task<Void>> tasks = new ArrayList<>();
        WriteBatch batch = db.batch();
        int inBatch = 0, ok = 0, skipped = 0;
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (i == 0 && r[0].equalsIgnoreCase("studentId")) continue; // header
            int year = ImportRules.parseYear(cell(r, 4));
            if (r.length < 3 || r[0].isEmpty() || r[1].isEmpty() || r[0].contains("/") || year == 0) { skipped++; continue; }
            Student s = new Student();
            s.studentId = r[0]; s.name = r[1]; s.email = r[2];
            s.program = cell(r, 3);
            s.year = year;
            s.status = "inactive".equalsIgnoreCase(cell(r, 5)) ? "Inactive" : "Active";
            s.enrollmentDate = ImportRules.normalizeDate(cell(r, 6));
            batch.set(db.collection("students").document(s.studentId), s);   // an existing ID is updated
            ok++;
            if (++inBatch == 15) { tasks.add(batch.commit()); batch = db.batch(); inBatch = 0; }
        }
        if (inBatch > 0) tasks.add(batch.commit());
        final int imported = ok, skip = skipped;
        Tasks.whenAll(tasks)
                .addOnSuccessListener(x -> done.done("Imported " + imported + " students"
                        + (skip > 0 ? " (" + skip + " rows skipped: missing ID or name, or year not between 1 and 10)" : "")))
                .addOnFailureListener(e -> done.done("Import failed: " + e.getMessage()));
    }

    /** forcedStudentId != null → every row is attached to that student (used on the student details page). */
    public static void importCertificates(Context c, Uri uri, String forcedStudentId, Done done) {
        final List<String[]> rows = read(c, uri, done);
        if (rows == null) return;
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("students").get().addOnSuccessListener(sq ->
                db.collection("certificates").get().addOnSuccessListener(cq -> {
                    Map<String, String> names = new HashMap<>();   // studentId -> name
                    for (DocumentSnapshot d : sq) names.put(d.getId(), d.getString("name") == null ? "" : d.getString("name"));
                    Map<String, String> owner = new HashMap<>();   // existing certificate code -> studentId
                    for (DocumentSnapshot d : cq) owner.put(d.getId(), String.valueOf(d.getString("studentId")));
                    saveCertificates(db, rows, forcedStudentId, names, owner, done);
                }).addOnFailureListener(e -> done.done("Import failed: " + e.getMessage()))
        ).addOnFailureListener(e -> done.done("Import failed: " + e.getMessage()));
    }

    private static void saveCertificates(FirebaseFirestore db, List<String[]> rows, String forcedStudentId,
                                         Map<String, String> names, Map<String, String> owner, Done done) {
        List<Task<Void>> tasks = new ArrayList<>();
        WriteBatch batch = db.batch();
        int inBatch = 0, ok = 0, skipped = 0;
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (i == 0 && r[0].equalsIgnoreCase("code")) continue;
            String sid = forcedStudentId != null ? forcedStudentId : cell(r, 2);
            if (r.length < 2 || r[0].isEmpty() || r[1].isEmpty() || r[0].contains("/") || !names.containsKey(sid)) { skipped++; continue; }
            String other = owner.get(r[0]);
            if (other != null && !other.equals(sid)) { skipped++; continue; }   // never overwrite another student's certificate
            Certificate k = new Certificate();
            k.code = r[0]; k.title = r[1]; k.studentId = sid; k.studentName = names.get(sid);
            k.issuedBy = cell(r, 3); k.issueDate = ImportRules.normalizeDate(cell(r, 4));
            batch.set(db.collection("certificates").document(k.code), k);
            owner.put(k.code, sid);
            ok++;
            if (++inBatch == 15) { tasks.add(batch.commit()); batch = db.batch(); inBatch = 0; }
        }
        if (inBatch > 0) tasks.add(batch.commit());
        final int imported = ok, skip = skipped;
        Tasks.whenAll(tasks)
                .addOnSuccessListener(x -> done.done("Imported " + imported + " certificates"
                        + (skip > 0 ? " (" + skip + " rows skipped: unknown student ID, missing title, or a code used by another student)" : "")))
                .addOnFailureListener(e -> done.done("Import failed: " + e.getMessage()));
    }

    private static List<String[]> read(Context c, Uri uri, Done done) {
        try {
            return TableIO.read(c, uri);
        } catch (IOException e) {
            done.done("Could not read file: " + e.getMessage());
            return null;
        }
    }

    private static String cell(String[] r, int i) { return i < r.length ? r[i] : ""; }
}

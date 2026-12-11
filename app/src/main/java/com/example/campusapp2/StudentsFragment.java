package com.example.campusapp2;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** Student directory: stats, tabs, search, filters, sorting, realtime list. */
public class StudentsFragment extends Fragment {
    private static final String[] SORTS = {"Name A–Z", "Name Z–A", "Student ID", "Year", "Newest enrolled"};

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private List<Student> all = new ArrayList<>();
    private int tab = 0, sortMode = 0;
    private String query = "", program = "All programs", year = "All years";

    private GenericAdapter<Student> adapter;
    private ListenerRegistration regStudents, regCerts;
    private TabLayout tabs;
    private TextView statTotal, statActive, statCerts, statPrograms, tvCount;
    private MaterialButton btnSort;
    private MaterialAutoCompleteTextView ddProgram;

    private final ExportPicker exportPicker = new ExportPicker(this,
            (uri, xlsx) -> DataTransfer.exportStudents(requireContext(), uri, filtered(), xlsx));

    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    Context c = requireContext();
                    DataTransfer.importStudents(c, uri, msg -> Ui.toast(c, msg));
                }
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        View v = inflater.inflate(R.layout.fragment_students, container, false);
        Context c = requireContext();

        statTotal = v.findViewById(R.id.statTotal);
        statActive = v.findViewById(R.id.statActive);
        statCerts = v.findViewById(R.id.statCerts);
        statPrograms = v.findViewById(R.id.statPrograms);
        tvCount = v.findViewById(R.id.tvCount);
        btnSort = v.findViewById(R.id.btnSort);
        tabs = v.findViewById(R.id.tabs);
        ddProgram = v.findViewById(R.id.ddProgram);

        // action buttons (role based)
        LinearLayout buttons = v.findViewById(R.id.buttons);
        buttons.addView(Ui.button(c, "Export", R.drawable.ic_download, false, x -> exportPicker.launch(c, "students")));
        if (Session.canEditStudents()) {
            buttons.addView(Ui.button(c, "Import", R.drawable.ic_upload, false, x -> importLauncher.launch(new String[]{"*/*"})));
            buttons.addView(Ui.button(c, "Add student", R.drawable.ic_add, true, x -> Actions.studentForm(c, null)));
        }

        // tabs
        for (String t : new String[]{"All students", "Active", "Inactive"}) tabs.addTab(tabs.newTab().setText(t));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab t) { tab = t.getPosition(); apply(); }
            @Override public void onTabUnselected(TabLayout.Tab t) {}
            @Override public void onTabReselected(TabLayout.Tab t) {}
        });

        // search + filters + sort
        ((EditText) v.findViewById(R.id.etSearch)).addTextChangedListener(Ui.watcher(() -> {
            query = ((EditText) v.findViewById(R.id.etSearch)).getText().toString().trim();
            apply();
        }));
        MaterialAutoCompleteTextView ddYear = v.findViewById(R.id.ddYear);
        ddYear.setSimpleItems(new String[]{"All years", "Year 1", "Year 2", "Year 3", "Year 4"});
        ddYear.setText("All years", false);
        ddYear.setOnItemClickListener((p, view, pos, id) -> { year = (String) p.getItemAtPosition(pos); apply(); });
        ddProgram.setSimpleItems(new String[]{"All programs"});
        ddProgram.setText("All programs", false);
        ddProgram.setOnItemClickListener((p, view, pos, id) -> { program = (String) p.getItemAtPosition(pos); apply(); });
        btnSort.setOnClickListener(x -> {
            PopupMenu pm = new PopupMenu(c, x);
            for (int i = 0; i < SORTS.length; i++) pm.getMenu().add(0, i, i, SORTS[i]);
            pm.setOnMenuItemClickListener(mi -> { sortMode = mi.getItemId(); apply(); return true; });
            pm.show();
        });

        // list
        adapter = new GenericAdapter<>(R.layout.item_student, this::bindStudent);
        RecyclerView rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(c));
        rv.setAdapter(adapter);

        // realtime listeners
        regStudents = db.collection("students").addSnapshotListener((snap, e) -> {
            if (e != null) { Ui.toast(getContext(), "Could not load data: " + e.getMessage()); return; }
            if (snap == null || getView() == null) return;
            all = snap.toObjects(Student.class);
            refreshPrograms();
            apply();
        });
        regCerts = db.collection("certificates").addSnapshotListener((snap, e) -> {
            if (e != null) { Ui.toast(getContext(), "Could not load data: " + e.getMessage()); return; }
            if (snap != null && getView() != null) statCerts.setText(String.valueOf(snap.size()));
        });
        return v;
    }

    private void refreshPrograms() {
        TreeSet<String> set = new TreeSet<>();
        for (Student s : all) if (!s.program.isEmpty()) set.add(s.program);
        if (!set.contains(program)) program = "All programs";
        List<String> items = new ArrayList<>();
        items.add("All programs");
        items.addAll(set);
        ddProgram.setSimpleItems(items.toArray(new String[0]));
        ddProgram.setText(program, false);
        statPrograms.setText(String.valueOf(set.size()));
    }

    private List<Student> filtered() {
        String q = query.toLowerCase(Locale.ROOT);
        List<Student> out = new ArrayList<>();
        for (Student s : all) {
            if (tab == 1 && !"Active".equals(s.status)) continue;
            if (tab == 2 && !"Inactive".equals(s.status)) continue;
            if (!"All programs".equals(program) && !program.equals(s.program)) continue;
            if (!"All years".equals(year) && !year.equals("Year " + s.year)) continue;
            if (!q.isEmpty() && !(s.name.toLowerCase(Locale.ROOT).contains(q)
                    || s.email.toLowerCase(Locale.ROOT).contains(q)
                    || s.studentId.toLowerCase(Locale.ROOT).contains(q))) continue;
            out.add(s);
        }
        switch (sortMode) {
            case 1: Collections.sort(out, (a, b) -> b.name.compareToIgnoreCase(a.name)); break;
            case 2: Collections.sort(out, (a, b) -> a.studentId.compareToIgnoreCase(b.studentId)); break;
            case 3: Collections.sort(out, (a, b) -> a.year != b.year ? a.year - b.year : a.name.compareToIgnoreCase(b.name)); break;
            case 4: Collections.sort(out, (a, b) -> b.enrollmentDate.compareTo(a.enrollmentDate)); break;
            default: Collections.sort(out, (a, b) -> a.name.compareToIgnoreCase(b.name));
        }
        return out;
    }

    private void apply() {
        if (getView() == null) return;
        int active = 0;
        for (Student s : all) if ("Active".equals(s.status)) active++;
        statTotal.setText(String.valueOf(all.size()));
        statActive.setText(String.valueOf(active));
        tabs.getTabAt(0).setText("All students  " + all.size());
        tabs.getTabAt(1).setText("Active  " + active);
        tabs.getTabAt(2).setText("Inactive  " + (all.size() - active));
        btnSort.setText("Sort: " + SORTS[sortMode]);
        List<Student> list = filtered();
        tvCount.setText("Showing " + list.size() + " of " + all.size() + " students");
        adapter.submit(list);
    }

    private void bindStudent(View v, Student s) {
        Context c = requireContext();
        Ui.avatar(v.findViewById(R.id.avatar), s.name);
        ((TextView) v.findViewById(R.id.name)).setText(s.name);
        ((TextView) v.findViewById(R.id.email)).setText(s.email);
        ((TextView) v.findViewById(R.id.meta)).setText(s.studentId + " · " + s.program + " · Year " + s.year);
        Ui.chip(v.findViewById(R.id.status), s.status, "Active".equals(s.status));
        v.setOnClickListener(x -> startActivity(new Intent(c, StudentDetailActivity.class)
                .putExtra(StudentDetailActivity.EXTRA_ID, s.studentId)));

        ImageButton more = v.findViewById(R.id.more);
        more.setVisibility(Session.canEditStudents() ? View.VISIBLE : View.GONE);
        more.setOnClickListener(x -> {
            PopupMenu pm = new PopupMenu(c, x);
            pm.getMenu().add("Edit");
            pm.getMenu().add("Delete");
            pm.setOnMenuItemClickListener(mi -> {
                if ("Edit".contentEquals(mi.getTitle())) Actions.studentForm(c, s);
                else Actions.deleteStudent(c, s);
                return true;
            });
            pm.show();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (regStudents != null) regStudents.remove();
        if (regCerts != null) regCerts.remove();
    }
}

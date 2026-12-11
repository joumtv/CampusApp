package com.example.campusapp2;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class CertificatesFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private List<Certificate> all = new ArrayList<>();
    private String query = "";
    private GenericAdapter<Certificate> adapter;
    private ListenerRegistration reg;
    private TextView tvCount;

    private final ExportPicker exportPicker = new ExportPicker(this,
            (uri, xlsx) -> DataTransfer.exportCertificates(requireContext(), uri, all, xlsx));

    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    Context c = requireContext();
                    DataTransfer.importCertificates(c, uri, null, msg -> Ui.toast(c, msg));
                }
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        View v = inflater.inflate(R.layout.fragment_list, container, false);
        Context c = requireContext();
        ((TextView) v.findViewById(R.id.tvTitle)).setText("Certificates");
        ((TextView) v.findViewById(R.id.tvSubtitle)).setText("Every achievement deserves a place.");
        ((com.google.android.material.textfield.TextInputLayout) v.findViewById(R.id.tilSearch)).setHint("Search certificates…");
        tvCount = v.findViewById(R.id.tvCount);

        LinearLayout buttons = v.findViewById(R.id.buttons);
        buttons.addView(Ui.button(c, "Export", R.drawable.ic_download, false, x -> exportPicker.launch(c, "certificates")));
        if (Session.canEditStudents()) {
            buttons.addView(Ui.button(c, "Import", R.drawable.ic_upload, false, x -> importLauncher.launch(new String[]{"*/*"})));
            buttons.addView(Ui.button(c, "Add certificate", R.drawable.ic_add, true, x -> Actions.certificateForm(c, null, null)));
        }

        ((EditText) v.findViewById(R.id.etSearch)).addTextChangedListener(Ui.watcher(() -> {
            query = ((EditText) v.findViewById(R.id.etSearch)).getText().toString().trim();
            apply();
        }));

        adapter = new GenericAdapter<>(R.layout.item_certificate, (row, k) -> Actions.bindCertificate(c, row, k, true));
        RecyclerView rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(c));
        rv.setAdapter(adapter);

        reg = db.collection("certificates").addSnapshotListener((snap, e) -> {
            if (e != null) { Ui.toast(getContext(), "Could not load data: " + e.getMessage()); return; }
            if (snap == null || getView() == null) return;
            all = snap.toObjects(Certificate.class);
            Collections.sort(all, (a, z) -> z.issueDate.compareTo(a.issueDate));
            apply();
        });
        return v;
    }

    private void apply() {
        if (getView() == null) return;
        String q = query.toLowerCase(Locale.ROOT);
        List<Certificate> out = new ArrayList<>();
        for (Certificate k : all) {
            if (q.isEmpty() || k.title.toLowerCase(Locale.ROOT).contains(q) || k.code.toLowerCase(Locale.ROOT).contains(q)
                    || k.studentName.toLowerCase(Locale.ROOT).contains(q) || k.issuedBy.toLowerCase(Locale.ROOT).contains(q))
                out.add(k);
        }
        tvCount.setText(out.size() + " certificates");
        adapter.submit(out);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (reg != null) reg.remove();
    }
}

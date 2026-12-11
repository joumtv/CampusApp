package com.example.campusapp2;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** System users: everyone can view; only admins can add / edit / delete / see login history. */
public class UsersFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private List<AppUser> all = new ArrayList<>();
    private String query = "";
    private GenericAdapter<AppUser> adapter;
    private ListenerRegistration reg;
    private TextView tvCount;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        View v = inflater.inflate(R.layout.fragment_list, container, false);
        Context c = requireContext();
        ((TextView) v.findViewById(R.id.tvTitle)).setText("System users");
        ((TextView) v.findViewById(R.id.tvSubtitle)).setText("Manage your team and their workspace access.");
        ((com.google.android.material.textfield.TextInputLayout) v.findViewById(R.id.tilSearch)).setHint("Search users…");
        tvCount = v.findViewById(R.id.tvCount);

        LinearLayout buttons = v.findViewById(R.id.buttons);
        if (Session.isAdmin())
            buttons.addView(Ui.button(c, "Add user", R.drawable.ic_add, true, x -> userForm(c, null)));

        ((EditText) v.findViewById(R.id.etSearch)).addTextChangedListener(Ui.watcher(() -> {
            query = ((EditText) v.findViewById(R.id.etSearch)).getText().toString().trim();
            apply();
        }));

        adapter = new GenericAdapter<>(R.layout.item_user, (row, u) -> bindUser(c, row, u));
        RecyclerView rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(c));
        rv.setAdapter(adapter);

        reg = db.collection("users").addSnapshotListener((snap, e) -> {
            if (e != null) { Ui.toast(getContext(), "Could not load data: " + e.getMessage()); return; }
            if (snap == null || getView() == null) return;
            all = snap.toObjects(AppUser.class);
            Collections.sort(all, (a, z) -> a.role.equals(z.role) ? a.name.compareToIgnoreCase(z.name) : roleRank(a.role) - roleRank(z.role));
            apply();
        });
        return v;
    }

    private int roleRank(String r) { return "admin".equals(r) ? 0 : "manager".equals(r) ? 1 : 2; }

    private void apply() {
        if (getView() == null) return;
        String q = query.toLowerCase(Locale.ROOT);
        List<AppUser> out = new ArrayList<>();
        for (AppUser u : all)
            if (q.isEmpty() || u.name.toLowerCase(Locale.ROOT).contains(q) || u.email.toLowerCase(Locale.ROOT).contains(q)
                    || u.phone.contains(q)) out.add(u);
        tvCount.setText(out.size() + " users");
        adapter.submit(out);
    }

    private void bindUser(Context c, View v, AppUser u) {
        Ui.avatar(v.findViewById(R.id.avatar), u.name);
        ((TextView) v.findViewById(R.id.name)).setText(u.name);
        ((TextView) v.findViewById(R.id.email)).setText(u.email);
        ((TextView) v.findViewById(R.id.meta)).setText(Ui.cap(u.role) + " · Age " + u.age + " · " + u.phone);
        Ui.chip(v.findViewById(R.id.status), u.status, "Normal".equals(u.status));

        boolean admin = Session.isAdmin();
        View hist = v.findViewById(R.id.history), edit = v.findViewById(R.id.edit), del = v.findViewById(R.id.delete);
        hist.setVisibility(admin ? View.VISIBLE : View.GONE);
        edit.setVisibility(admin ? View.VISIBLE : View.GONE);
        del.setVisibility(admin && !"admin".equals(u.role) ? View.VISIBLE : View.GONE); // built-in admin can't be deleted
        hist.setOnClickListener(x -> showHistory(c, u));
        edit.setOnClickListener(x -> userForm(c, u));
        del.setOnClickListener(x -> new MaterialAlertDialogBuilder(c)
                .setTitle("Delete user?")
                .setMessage(u.name + " will no longer be able to sign in.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> db.collection("users").document(u.id).delete()
                        .addOnSuccessListener(r -> Ui.toast(c, "User deleted"))
                        .addOnFailureListener(e -> Ui.toast(c, e.getMessage())))
                .show());
    }

    private void showHistory(Context c, AppUser u) {
        db.collection("users").document(u.id).collection("loginHistory")
                .orderBy("time", Query.Direction.DESCENDING).limit(50).get().addOnSuccessListener(q -> {
                    SimpleDateFormat f = new SimpleDateFormat("MMM dd, yyyy  HH:mm", Locale.getDefault());
                    List<String> lines = new ArrayList<>();
                    for (DocumentSnapshot d : q) {
                        Date t = d.getDate("time");
                        lines.add((t == null ? "just now" : f.format(t)) + "  ·  " + d.getString("device"));
                    }
                    if (lines.isEmpty()) lines.add("No logins recorded yet");
                    new MaterialAlertDialogBuilder(c).setTitle("Login history · " + u.name)
                            .setItems(lines.toArray(new String[0]), null)
                            .setPositiveButton("Close", null).show();
                }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
    }

    private void userForm(Context c, AppUser u) {
        final boolean edit = u != null;
        final boolean isAdminAccount = edit && "admin".equals(u.role);

        List<FormDialog.Field> f = new ArrayList<>();
        f.add(new FormDialog.Field("Full name", FormDialog.TEXT).value(edit ? u.name : ""));
        if (!edit) {
            f.add(new FormDialog.Field("Email", FormDialog.EMAIL));
            f.add(new FormDialog.Field("Password (min 6 characters)", FormDialog.PASSWORD));
        }
        f.add(new FormDialog.Field("Age", FormDialog.NUMBER).value(edit ? String.valueOf(u.age) : ""));
        f.add(new FormDialog.Field("Phone number", FormDialog.PHONE).value(edit ? u.phone : ""));
        if (!isAdminAccount) {
            f.add(new FormDialog.Field("Role", FormDialog.CHOICE).options("Manager", "Employee").value(edit ? Ui.cap(u.role) : "Employee"));
            f.add(new FormDialog.Field("Status", FormDialog.CHOICE).options("Normal", "Locked").value(edit ? u.status : "Normal"));
        }
        // field positions
        final int iAge = edit ? 1 : 3, iPhone = iAge + 1, iRole = iAge + 2, iStatus = iAge + 3;

        FormDialog.show(c, edit ? "Edit user" : "Add user", f, (v, close) -> {
            if (v[0].isEmpty()) { Ui.toast(c, "Name is required"); return; }
            int age;
            try { age = Integer.parseInt(v[iAge]); } catch (NumberFormatException e) { age = 0; }

            if (edit) {
                Map<String, Object> m = new HashMap<>();
                m.put("name", v[0]); m.put("age", age); m.put("phone", v[iPhone]);
                if (!isAdminAccount) { m.put("role", v[iRole].toLowerCase(Locale.ROOT)); m.put("status", v[iStatus]); }
                db.collection("users").document(u.id).update(m)
                        .addOnSuccessListener(x -> { Ui.toast(c, "User updated"); close.run(); })
                        .addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
                return;
            }

            String email = v[1], pass = v[2];
            if (email.isEmpty() || pass.length() < 6) { Ui.toast(c, "Valid email and a password of 6+ characters are required"); return; }
            AppUser n = new AppUser();
            n.name = v[0]; n.email = email; n.age = age; n.phone = v[iPhone];
            n.role = v[iRole].toLowerCase(Locale.ROOT); n.status = v[iStatus];

            // A second FirebaseApp lets us create the account without signing the admin out.
            FirebaseAuth sAuth = FirebaseAuth.getInstance(secondaryApp(c));
            sAuth.createUserWithEmailAndPassword(email, pass).addOnSuccessListener(r -> {
                FirebaseUser created = r.getUser();
                db.collection("users").document(created.getUid()).set(n)
                        .addOnSuccessListener(x -> { sAuth.signOut(); Ui.toast(c, "User created"); close.run(); })
                        .addOnFailureListener(e -> {
                            // Roll back: an account without a profile could not sign in and its email could not be reused.
                            created.delete().addOnCompleteListener(t -> sAuth.signOut());
                            Ui.toast(c, "Could not save the profile: " + e.getMessage());
                        });
            }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
        });
    }

    private static FirebaseApp secondaryApp(Context c) {
        try {
            return FirebaseApp.getInstance("secondary");
        } catch (IllegalStateException e) {
            return FirebaseApp.initializeApp(c.getApplicationContext(), FirebaseApp.getInstance().getOptions(), "secondary");
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (reg != null) reg.remove();
    }
}

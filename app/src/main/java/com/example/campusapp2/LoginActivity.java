package com.example.campusapp2;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class LoginActivity extends AppCompatActivity {
    /** Built-in admin: created automatically the first time these credentials are used. */
    public static final String ADMIN_EMAIL = "admin@campus.edu";
    public static final String ADMIN_PASSWORD = "Admin@123";
    /** Optional text shown on the login screen (for example after an administrator locks the account). */
    public static final String EXTRA_MESSAGE = "message";

    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private TextInputEditText etEmail, etPassword;
    private MaterialButton btn;
    private ProgressBar progress;
    private TextView tvError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btn = findViewById(R.id.btnLogin);
        progress = findViewById(R.id.progress);
        tvError = findViewById(R.id.tvError);
        btn.setOnClickListener(v -> attempt());
        etPassword.setOnEditorActionListener((tv, actionId, event) -> {   // keyboard "Done" signs in
            if (actionId == EditorInfo.IME_ACTION_DONE) { attempt(); return true; }
            return false;
        });
        String message = getIntent().getStringExtra(EXTRA_MESSAGE);
        if (message != null) showError(message);

        FirebaseUser existing = auth.getCurrentUser();
        if (existing != null) { setLoading(true); afterAuth(existing); } // already signed in
    }

    private void attempt() {
        String email = String.valueOf(etEmail.getText()).trim();
        String pass = String.valueOf(etPassword.getText());
        if (email.isEmpty() || pass.isEmpty()) { reject("Enter your email and password."); return; }
        setLoading(true);
        auth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener(r -> afterAuth(r.getUser()))
                .addOnFailureListener(e -> {
                    if (isNetworkProblem(e)) { reject(friendly(e)); return; }
                    if (email.equalsIgnoreCase(ADMIN_EMAIL) && pass.equals(ADMIN_PASSWORD)) {
                        auth.createUserWithEmailAndPassword(email, pass)   // first run: create the built-in admin
                                .addOnSuccessListener(r -> afterAuth(r.getUser()))
                                .addOnFailureListener(e2 -> reject(isNetworkProblem(e2) ? friendly(e2) : "Wrong email or password."));
                    } else reject(friendly(e));
                });
    }

    private void afterAuth(FirebaseUser fu) {
        db.collection("users").document(fu.getUid()).get().addOnSuccessListener(doc -> {
            if (!doc.exists()) {
                if (ADMIN_EMAIL.equalsIgnoreCase(fu.getEmail())) {
                    AppUser a = new AppUser();
                    a.name = "Administrator"; a.email = ADMIN_EMAIL; a.role = "admin"; a.status = "Normal";
                    doc.getReference().set(a).addOnSuccessListener(x -> afterAuth(fu))
                            .addOnFailureListener(e -> reject("Could not create admin profile: " + e.getMessage()));
                } else reject("This account has no profile. Ask an administrator.");
                return;
            }
            AppUser u = doc.toObject(AppUser.class);
            if (u == null) { reject("Could not read your profile."); return; }
            if ("Locked".equalsIgnoreCase(u.status)) { reject("This account is locked."); return; }

            Map<String, Object> h = new HashMap<>();
            h.put("time", FieldValue.serverTimestamp());
            h.put("device", Build.MANUFACTURER + " " + Build.MODEL);
            doc.getReference().collection("loginHistory").add(h);

            Session.current = u;
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }).addOnFailureListener(e -> reject("Could not load profile: " + e.getMessage()));
    }

    private static boolean isNetworkProblem(Exception e) {
        return e instanceof FirebaseNetworkException || e instanceof FirebaseTooManyRequestsException;
    }

    /** A wrong password and a missing internet connection need different messages. */
    private static String friendly(Exception e) {
        if (e instanceof FirebaseNetworkException) return "No internet connection. Check your network and try again.";
        if (e instanceof FirebaseTooManyRequestsException) return "Too many attempts. Please wait a moment and try again.";
        return "Wrong email or password.";
    }

    private void reject(String msg) {
        auth.signOut();
        Session.current = null;
        setLoading(false);
        showError(msg);
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }

    private void setLoading(boolean on) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        btn.setEnabled(!on);
        if (on) tvError.setVisibility(View.GONE);
    }
}

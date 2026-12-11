package com.example.campusapp2;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

public class MainActivity extends AppCompatActivity {
    private static final String STATE_TITLE = "title";

    private DrawerLayout drawer;
    private NavigationView nav;
    private MaterialToolbar toolbar;
    private ListenerRegistration profileReg;
    private String title = "Students";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Session.current == null || FirebaseAuth.getInstance().getCurrentUser() == null) {
            goToLogin(null);
            return;
        }
        setContentView(R.layout.activity_main);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        drawer = findViewById(R.id.drawer);
        nav = findViewById(R.id.nav);

        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(this, drawer, toolbar, R.string.open, R.string.close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();
        nav.setNavigationItemSelectedListener(this::onNavSelected);
        refreshHeader();

        // Back closes the drawer first; otherwise it leaves the app as before.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) drawer.closeDrawer(GravityCompat.START);
                else finish();
            }
        });

        if (savedInstanceState == null) {
            nav.setCheckedItem(R.id.nav_students);
            show(new StudentsFragment(), "Students");
        } else {
            title = savedInstanceState.getString(STATE_TITLE, "Students");   // keep the title after rotation
            toolbar.setTitle(title);
        }
        watchProfile();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TITLE, title);
    }

    /**
     * Keeps the signed-in profile up to date. If an administrator changes this user's role, the screens are
     * rebuilt so the buttons match; if the account is locked or deleted, the user is signed out at once.
     */
    private void watchProfile() {
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        profileReg = FirebaseFirestore.getInstance().collection("users").document(uid)
                .addSnapshotListener((d, e) -> {
                    if (e != null || d == null || Session.current == null) return;
                    if (!d.exists()) {
                        if (!d.getMetadata().isFromCache()) forceLogout("Your account was removed by an administrator.");
                        return;
                    }
                    AppUser u = d.toObject(AppUser.class);
                    if (u == null) return;
                    if ("Locked".equalsIgnoreCase(u.status)) {
                        forceLogout("Your account was locked by an administrator.");
                        return;
                    }
                    boolean roleChanged = !u.role.equals(Session.current.role);
                    Session.current = u;
                    refreshHeader();
                    if (roleChanged) recreate();
                });
    }

    private void forceLogout(String message) {
        if (profileReg != null) profileReg.remove();
        FirebaseAuth.getInstance().signOut();
        Session.current = null;
        goToLogin(message);
    }

    private boolean onNavSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.nav_logout) {
            if (profileReg != null) profileReg.remove();
            FirebaseAuth.getInstance().signOut();
            Session.current = null;
            goToLogin(null);
            return false;
        }
        Fragment f;
        String newTitle = String.valueOf(item.getTitle());
        if (id == R.id.nav_students) f = new StudentsFragment();
        else if (id == R.id.nav_certificates) f = new CertificatesFragment();
        else if (id == R.id.nav_users) f = new UsersFragment();
        else if (id == R.id.nav_import_export) f = new ImportExportFragment();
        else if (id == R.id.nav_settings) f = new SettingsFragment();
        else f = new HelpFragment();
        show(f, newTitle);
        drawer.closeDrawers();
        return true;
    }

    private void show(Fragment f, String newTitle) {
        title = newTitle;
        toolbar.setTitle(newTitle);
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
    }

    /** Called again after the profile picture or the role changes. */
    public void refreshHeader() {
        View h = nav.getHeaderView(0);
        ((TextView) h.findViewById(R.id.hdrName)).setText(Session.current.name);
        ((TextView) h.findViewById(R.id.hdrRole)).setText(Ui.cap(Session.current.role) + " account");
        Ui.bindAvatar((ImageView) h.findViewById(R.id.hdrPhoto), (TextView) h.findViewById(R.id.hdrInitials), Session.current);
    }

    private void goToLogin(String message) {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (message != null) i.putExtra(LoginActivity.EXTRA_MESSAGE, message);
        startActivity(i);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (profileReg != null) profileReg.remove();
    }
}

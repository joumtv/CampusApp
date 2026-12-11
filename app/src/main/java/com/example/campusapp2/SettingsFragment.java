package com.example.campusapp2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Profile + role info. The picture is shrunk to 256px, JPEG-compressed and stored as Base64 inside
 * users/{uid}.photo (about 20 KB) so no Firebase Storage (paid plan) is needed.
 */
public class SettingsFragment extends Fragment {
    private ImageView photo;
    private TextView initials;

    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> { if (uri != null) upload(uri); });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        View v = inflater.inflate(R.layout.fragment_settings, container, false);
        AppUser u = Session.current;
        photo = v.findViewById(R.id.photo);
        initials = v.findViewById(R.id.initials);
        Ui.bindAvatar(photo, initials, u);
        ((TextView) v.findViewById(R.id.tvName)).setText(u.name);
        ((TextView) v.findViewById(R.id.tvEmail)).setText(u.email);
        ((TextView) v.findViewById(R.id.tvRole)).setText(Ui.cap(u.role));
        ((TextView) v.findViewById(R.id.tvAccess)).setText(
                "admin".equals(u.role) ? "Full workspace management"
                        : "manager".equals(u.role) ? "Manage students and certificates" : "View-only access");
        Ui.chip(v.findViewById(R.id.tvStatus), u.status, "Normal".equals(u.status));
        v.findViewById(R.id.btnPhoto).setOnClickListener(x -> picker.launch("image/*"));
        return v;
    }

    private void upload(Uri uri) {
        Context c = requireContext();
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
            int sample = 1;
            while (o.outWidth / sample > 512 || o.outHeight / sample > 512) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap src;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) { src = BitmapFactory.decodeStream(in, null, o); }
            if (src == null) { Ui.toast(c, "Could not read that image"); return; }

            float scale = 256f / Math.max(src.getWidth(), src.getHeight());
            Bitmap small = scale < 1 ? Bitmap.createScaledBitmap(src, Math.round(src.getWidth() * scale),
                    Math.round(src.getHeight() * scale), true) : src;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            small.compress(Bitmap.CompressFormat.JPEG, 80, bos);
            String b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);

            FirebaseFirestore.getInstance().collection("users").document(Session.current.id)
                    .update("photo", b64).addOnSuccessListener(x -> {
                        Session.current.photo = b64;
                        if (getView() != null) Ui.bindAvatar(photo, initials, Session.current);
                        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshHeader();
                        Ui.toast(c, "Profile picture updated");
                    }).addOnFailureListener(e -> Ui.toast(c, e.getMessage()));
        } catch (Exception e) {
            Ui.toast(c, "Upload failed: " + e.getMessage());
        }
    }
}

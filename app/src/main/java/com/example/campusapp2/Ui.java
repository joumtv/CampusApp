package com.example.campusapp2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;

public class Ui {
    private static final int[][] PALETTE = {
            {0xFFDDEFE3, 0xFF1E5B43}, {0xFFE0ECFB, 0xFF2F5D9E}, {0xFFFBEFD3, 0xFFB07A1F},
            {0xFFFBE3E3, 0xFFB04A4A}, {0xFFEEF0EF, 0xFF6B736E}};

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void toast(Context c, String m) {
        if (c != null) Toast.makeText(c, String.valueOf(m), Toast.LENGTH_LONG).show();
    }

    public static String cap(String s) {
        return (s == null || s.isEmpty()) ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] p = name.trim().split("\\s+");
        String s = p[0].substring(0, 1);
        if (p.length > 1) s += p[p.length - 1].substring(0, 1);
        return s.toUpperCase();
    }

    /** Pastel circle with initials, like the design. */
    public static void avatar(TextView tv, String name) {
        int[] p = PALETTE[(name == null ? 0 : name.hashCode() & 0x7fffffff) % PALETTE.length];
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(p[0]);
        tv.setBackground(g);
        tv.setTextColor(p[1]);
        tv.setText(initials(name));
    }

    /** Small rounded status pill (Active / Inactive / Normal / Locked). */
    public static void chip(TextView tv, String text, boolean positive) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(tv.getContext(), 6));
        g.setColor(positive ? 0xFFDDEFE3 : 0xFFEEF0EF);
        tv.setBackground(g);
        tv.setTextColor(positive ? 0xFF1E5B43 : 0xFF6B736E);
        tv.setText(text);
    }

    public static Bitmap decode(String b64) {
        if (b64 == null || b64.isEmpty()) return null;
        try {
            byte[] d = Base64.decode(b64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(d, 0, d.length);
        } catch (Exception e) {
            return null;
        }
    }

    /** Shows the profile photo if there is one, otherwise the initials circle. */
    public static void bindAvatar(ImageView iv, TextView fallback, AppUser u) {
        Bitmap b = decode(u.photo);
        if (b != null) {
            iv.setImageBitmap(b);
            iv.setVisibility(View.VISIBLE);
            fallback.setVisibility(View.GONE);
        } else {
            iv.setVisibility(View.GONE);
            fallback.setVisibility(View.VISIBLE);
            avatar(fallback, u.name);
        }
    }

    public static MaterialButton button(Context c, String text, int icon, boolean filled, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(c, null, filled
                ? com.google.android.material.R.attr.materialButtonStyle
                : com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setIcon(ContextCompat.getDrawable(c, icon));
        b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        b.setCornerRadius(dp(c, 10));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8));
        b.setIconPadding(dp(c, 6));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(c, 8));
        b.setLayoutParams(lp);
        return b;
    }

    public static TextWatcher watcher(Runnable r) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { r.run(); }
        };
    }
}

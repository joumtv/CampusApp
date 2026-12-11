package com.example.campusapp2;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class HelpFragment extends Fragment {
    private static final String[][] FAQ = {
            {"Who can add new users?", "Only administrators. There is no public sign-up: admins create every manager and employee account."},
            {"What can managers do?", "Everything related to students and certificates: add, edit, delete, search, sort, import and export."},
            {"What can employees do?", "View-only access. The only thing an employee can change is their own profile picture."},
            {"Which files can I import?", "Excel (.xlsx) or CSV (.csv) files. Use \"Download template\" on the Import & export screen to get the right columns. Old .xls files: open in Excel and Save As .xlsx first."},
    };

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        View v = inflater.inflate(R.layout.fragment_help, container, false);
        LinearLayout faq = v.findViewById(R.id.faq);
        int pad = Ui.dp(requireContext(), 14);
        for (String[] qa : FAQ) {
            TextView q = new TextView(requireContext());
            q.setText("▸  " + qa[0]);
            q.setTextSize(16);
            q.setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
            q.setPadding(0, pad, 0, pad);
            TextView a = new TextView(requireContext());
            a.setText(qa[1]);
            a.setTextColor(ContextCompat.getColor(requireContext(), R.color.muted));
            a.setPadding(Ui.dp(requireContext(), 20), 0, 0, pad);
            a.setVisibility(View.GONE);
            q.setOnClickListener(x -> {
                boolean open = a.getVisibility() == View.VISIBLE;
                a.setVisibility(open ? View.GONE : View.VISIBLE);
                q.setText((open ? "▸  " : "▾  ") + qa[0]);
            });
            faq.addView(q);
            faq.addView(a);
        }
        return v;
    }
}

package com.example.campusapp2;

/** Holds the signed-in user's profile + role checks used by every screen. */
public class Session {
    public static AppUser current;

    public static boolean isAdmin() {
        return current != null && "admin".equals(current.role);
    }

    /** Admin and manager may create/edit/delete students, certificates and import data. */
    public static boolean canEditStudents() {
        return current != null && ("admin".equals(current.role) || "manager".equals(current.role));
    }
}

package com.example.campusapp2;

import com.google.firebase.firestore.DocumentId;

/** Document in "users/{uid}". role = admin | manager | employee, status = Normal | Locked. */
public class AppUser {
    @DocumentId public String id;
    public String name = "", email = "", role = "employee", phone = "", status = "Normal", photo = "";
    public int age;

    public AppUser() {}
}
//admin@campus.edu / Admin@123
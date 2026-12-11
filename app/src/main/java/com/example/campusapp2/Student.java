package com.example.campusapp2;

import com.google.firebase.firestore.DocumentId;

/** Document in "students/{studentId}" (the document id IS the student ID, e.g. ST-2024001). */
public class Student {
    @DocumentId public String id;
    public String name = "", email = "", studentId = "", program = "", status = "Active", enrollmentDate = "";
    public int year = 1;

    public Student() {}
}

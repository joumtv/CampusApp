package com.example.campusapp2;

import com.google.firebase.firestore.DocumentId;

/** Document in "certificates/{code}". studentId points to students/{studentId}. */
public class Certificate {
    @DocumentId public String id;
    public String code = "", title = "", studentId = "", studentName = "", issuedBy = "", issueDate = "";

    public Certificate() {}
}

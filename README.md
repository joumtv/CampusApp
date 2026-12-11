# CampusApp – Student Management (Android, Java + Firebase)

Realtime student, certificate and user management with three roles (admin, manager, employee),
built with **Java**, **Firebase Authentication** and **Cloud Firestore**.
Course: Mobile Apps Development (503074), Ton Duc Thang University.

## Features
- Sign in with email and password; locked accounts are refused; every sign-in is recorded (login history).
- Built-in administrator account (created automatically on first use).
- System users: add, edit, delete, lock, view login history (admin only); everyone can view the list.
- Students: realtime list, statistics, tabs, search, program/year filters, five sort options, details page.
- Certificates: per student and global; give one certificate to several students (IDs separated by commas).
- Import and export students and certificates as **Excel (.xlsx)** or **CSV**; templates can be downloaded.
- Profile picture (stored as a small Base64 JPEG in the user's profile).
- Roles are enforced in the interface **and** by Firestore security rules (`firestore.rules`).

## Admin account (for the grader)
| Email | Password |
|---|---|
| `admin@campus.edu` | `Admin@123` |

Sign in with it **once right after publishing the rules**: the account and its profile are created automatically.
Then add a manager and an employee from *System users* to try the other roles.

## How to run
1. Open this folder in **Android Studio** and wait for the Gradle sync to finish.
2. `app/google-services.json` (the Firebase project settings) is already in the project.
   To use your own Firebase project: create it, add an Android app with package `com.example.campusapp2`,
   and replace that file.
3. In the Firebase console:
   - **Authentication → Sign-in method:** enable *Email/Password*.
   - **Firestore Database:** create the database.
   - **Firestore → Rules:** paste the content of `firestore.rules` and publish.
4. Run on an emulator or phone (Android 7.0 / API 24 or newer). A stable emulator image (API 34 or 35) is recommended.

## Firestore data model
| Path | Fields |
|---|---|
| `users/{uid}` | name, email, role (admin / manager / employee), status (Normal / Locked), age, phone, photo |
| `users/{uid}/loginHistory/{auto}` | time (server timestamp), device |
| `students/{studentId}` | studentId, name, email, program, year, status (Active / Inactive), enrollmentDate |
| `certificates/{code}` | code, title, studentId, studentName, issuedBy, issueDate |

## Import / export files
- Students: `studentId, name, email, program, year, status, enrollmentDate`
- Certificates: `code, title, studentId, issuedBy, issueDate`

Use *Import & export → Download template* to get the header row. Rows with missing data, a year outside 1–10,
an unknown student ID, or a certificate code that belongs to another student are skipped and counted.
Imports are written in batches of 15 documents because Firestore security rules may use only 20 lookups per batched write.

## Tests
`./gradlew test` runs the local unit tests (import rules, CSV parsing, role checks). No emulator is needed.

## Limitations
- Deleting a user removes the Firestore profile (the user can no longer sign in) but not the Firebase Authentication account;
  that needs the Admin SDK or a Cloud Function.
- Search and sorting run on the phone over the loaded list; very large datasets would need paging.
- The built-in administrator password is stored in `LoginActivity`; change the admin password in the Firebase console
  after the demonstration.

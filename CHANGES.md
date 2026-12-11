# Changes in version 2

## Fixes
- **Locked or deleted users are signed out at once.** `MainActivity` now listens to the user's own profile.
  If an administrator locks or deletes the account, the user returns to the login screen with a message.
  If the role changes, the screens are rebuilt so the buttons match the new role.
- **Import no longer fails halfway.** Rows are now checked against the same rules as the security rules
  (year 1–10, non-empty title), so one bad row cannot make a whole batch fail after other batches were saved.
- **Import can no longer overwrite another student's certificate** that has the same code.
- **No orphan accounts.** If saving the profile of a new user fails, the new Authentication account is deleted again.
- **Login screen shows the real reason**: no internet, too many attempts, or wrong password (before, everything said "wrong password").
- **Passwords are no longer trimmed** in the Add user form.
- **Errors are visible.** A failed data load (for example permission denied) now shows a message instead of an empty screen.

## Improvements
- Back button closes the navigation drawer first; the toolbar title survives screen rotation.
- Keyboard "Done" signs in on the login screen.
- CSV import supports quoted fields with line breaks; dates written as day/month/year are converted to yyyy-MM-dd.
- Local unit tests (`./gradlew test`): import rules, CSV parsing, role checks (16 tests).
- `README.md` (run instructions and admin account) and `firestore.rules` added to the project.
- `allowBackup` turned off; unused night theme, `src/main.zip` and `local.properties` removed.

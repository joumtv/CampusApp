package com.example.campusapp2;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

/** The role rules that decide which buttons every screen shows. */
public class SessionTest {

    private static AppUser withRole(String role) {
        AppUser u = new AppUser();
        u.role = role;
        return u;
    }

    @After
    public void clear() {
        Session.current = null;
    }

    @Test
    public void nobodySignedIn_hasNoRights() {
        Session.current = null;
        assertFalse(Session.isAdmin());
        assertFalse(Session.canEditStudents());
    }

    @Test
    public void admin_canDoEverything() {
        Session.current = withRole("admin");
        assertTrue(Session.isAdmin());
        assertTrue(Session.canEditStudents());
    }

    @Test
    public void manager_editsStudentsButIsNotAdmin() {
        Session.current = withRole("manager");
        assertFalse(Session.isAdmin());
        assertTrue(Session.canEditStudents());
    }

    @Test
    public void employee_isViewOnly() {
        Session.current = withRole("employee");
        assertFalse(Session.isAdmin());
        assertFalse(Session.canEditStudents());
    }
}

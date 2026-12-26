package com.ibm.security.appscan.altoromutual.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import com.ibm.security.appscan.altoromutual.model.Account;
import com.ibm.security.appscan.altoromutual.model.User;
import com.ibm.security.appscan.altoromutual.util.DBUtil;

class AdminServletTest {
    static final String OK = "Requested operation has completed successfully.";
    static final String ERROR = "Error: An error has occurred. Please try again later.";

    // Calls the servlet without a web server and returns the message it leaves for admin.jsp.
    static String post(String action, String... params) throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getSession()).thenReturn(session);
        when(request.getRequestURL()).thenReturn(new StringBuffer("http://localhost/admin/" + action));
        for (int i = 0; i < params.length; i += 2)
            when(request.getParameter(params[i])).thenReturn(params[i + 1]);

        new AdminServlet().doPost(request, response);

        verify(response).sendRedirect("admin.jsp");
        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(session).setAttribute(eq("message"), message.capture());
        return (String) message.getValue();
    }

    static String newUser() throws Exception {
        String name = "user" + System.nanoTime(); // the database survives between runs
        assertEquals(OK, post("addUser", "username", name, "password1", "first", "password2", "first", "firstname", "Ada"));
        return name;
    }

    @Test
    void addsAUserWhoCanLogIn() throws Exception {
        String name = newUser();
        assertTrue(DBUtil.isValidUser(name, "first"));
        User user = DBUtil.getUserInfo(name);
        assertEquals("Ada", user.getFirstName());
        assertEquals("", user.getLastName()); // left out of the form
        assertEquals(User.Role.User, user.getRole());
    }

    @Test
    void showsTheRawDatabaseError() throws Exception { // a bug, pinned on purpose
        String tooLong = String.join("", Collections.nCopies(200, "x"));
        for (String message : new String[] {
                post("addUser", "username", "admin", "password1", "x", "password2", "x"), // already exists
                post("addAccount", "username", tooLong, "accttypes", "Savings"),
                post("changePassword", "username", "admin", "password1", tooLong, "password2", tooLong)})
            assertTrue(message.startsWith("Error: java.sql."), message);
    }

    @Test
    void addsAnEmptyAccount() throws Exception {
        String name = newUser();
        assertEquals(OK, post("addAccount", "username", name, "accttypes", "Savings"));
        Account[] accounts = DBUtil.getAccounts(name);
        assertEquals(1, accounts.length);
        assertEquals("Savings", accounts[0].getAccountName());
        assertEquals(0, accounts[0].getBalance());
    }

    @Test
    void changesAPassword() throws Exception {
        String name = newUser();
        assertEquals(OK, post("changePassword", "username", name, "password1", "second", "password2", "second"));
        assertFalse(DBUtil.isValidUser(name, "first"));
        assertTrue(DBUtil.isValidUser(name, "second"));
    }

    @Test
    void reportsSuccessForAnUnknownUser() throws Exception { // a bug, pinned on purpose
        assertEquals(OK, post("changePassword", "username", "nobody", "password1", "x", "password2", "x"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"addUser", "changePassword"})
    void refusesTwoDifferentPasswords(String action) throws Exception {
        assertEquals("Error: Entered passwords did not match.",
                post(action, "username", "someone", "password1", "x", "password2", "y"));
    }

    @ParameterizedTest
    @CsvSource({
        "addAccount, username accttypes",
        "addUser, username password1 password2",
        "changePassword, username password1 password2"})
    void refusesAMissingOrBlankField(String action, String required) throws Exception {
        String[] fields = required.split(" ");
        for (String missing : fields)
            for (String value : new String[] {null, " "}) {
                List<String> params = new ArrayList<>();
                for (String field : fields)
                    Collections.addAll(params, field, field.equals(missing) ? value : "x");
                assertEquals(ERROR, post(action, params.toArray(new String[0])), action + " without " + missing);
            }
    }

    @Test
    void refusesAnUnknownAction() throws Exception {
        assertEquals(ERROR, post("somethingElse"));
    }
}

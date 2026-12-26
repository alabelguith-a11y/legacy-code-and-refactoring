package com.ibm.security.appscan.altoromutual.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class LoginCharacterizationTest {
    @Test
    void acceptsTheRightPassword() throws SQLException {
        assertTrue(DBUtil.isValidUser("admin", "admin"));
    }

    @Test
    void refusesAWrongPasswordOrAnUnknownUser() throws SQLException {
        assertFalse(DBUtil.isValidUser("admin", "wrong"));
        assertFalse(DBUtil.isValidUser("nobody", "admin"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void refusesAnEmptyNameOrPassword(String empty) throws SQLException {
        assertFalse(DBUtil.isValidUser(empty, "admin"));
        assertFalse(DBUtil.isValidUser("admin", empty));
    }

    @Test
    void theDemoLoginWorksEvenAfterItsPasswordChanged() throws SQLException {
        assertNull(DBUtil.changePassword("jsmith", "changed"));
        try {
            assertTrue(DBUtil.isValidUser("jsmith", "demo1234"));
        } finally {
            DBUtil.changePassword("jsmith", "demo1234");
        }
    }

    @Test
    void anApostropheInTheNameCausesADatabaseError() { // a bug, pinned on purpose
        assertThrows(SQLException.class, () -> DBUtil.isValidUser("o'brien", "secret"));
    }
}

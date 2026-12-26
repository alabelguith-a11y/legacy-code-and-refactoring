package com.ibm.security.appscan.altoromutual.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Comparator;

import org.junit.jupiter.api.Test;

import com.ibm.security.appscan.altoromutual.model.Account;
import com.ibm.security.appscan.altoromutual.model.Transaction;

// transferFunds takes (user, TO, FROM, amount) and returns null when it succeeds.
class TransferCharacterizationTest {
    // jsmith's accounts, seeded by DBUtil.initDB. A credit card's balance is the amount owed.
    static final long SAVINGS = 800002, CHECKING = 800003, CREDIT_CARD = 4539082039396288L;

    static double balance(long id) throws SQLException {
        return DBUtil.getAccount(id).getBalance();
    }

    static String lastHistoryLine(long id) throws SQLException {
        Transaction last = Arrays.stream(DBUtil.getTransactions(null, null, new Account[] {DBUtil.getAccount(id)}, -1))
                .max(Comparator.comparing(Transaction::getTransactionId)).get();
        return last.getTransactionType() + " " + last.getAmount();
    }

    @Test
    void movesTheAmountBetweenAccounts() throws SQLException {
        double savings = balance(SAVINGS), checking = balance(CHECKING);
        assertNull(DBUtil.transferFunds("jsmith", CHECKING, SAVINGS, 10));
        assertEquals(savings - 10, balance(SAVINGS), 0.001);
        assertEquals(checking + 10, balance(CHECKING), 0.001);
    }

    @Test
    void addsALineToTheHistoryOfBothAccounts() throws SQLException {
        assertNull(DBUtil.transferFunds("jsmith", CHECKING, SAVINGS, 10));
        assertEquals("Withdrawal -10.0", lastHistoryLine(SAVINGS));
        assertEquals("Deposit 10.0", lastHistoryLine(CHECKING));
    }

    @Test
    void refusesAnUnknownAccount() throws SQLException {
        double savings = balance(SAVINGS);
        assertEquals("Originating account is invalid", DBUtil.transferFunds("jsmith", SAVINGS, 1, 10));
        assertEquals("Destination account is invalid", DBUtil.transferFunds("jsmith", 1, SAVINGS, 10));
        assertEquals(savings, balance(SAVINGS), 0.001);
    }

    @Test
    void payingFromACreditCardAddsAFee() throws SQLException {
        double owed = balance(CREDIT_CARD), checking = balance(CHECKING);
        assertNull(DBUtil.transferFunds("jsmith", CHECKING, CREDIT_CARD, 10));
        assertEquals(owed + 10 + 2.50, balance(CREDIT_CARD), 0.001);
        assertEquals(checking + 10, balance(CHECKING), 0.001);
        assertEquals("Cash Advance Fee 2.5", lastHistoryLine(CREDIT_CARD));
    }

    @Test
    void payingOffACreditCardLowersTheDebt() throws SQLException {
        double owed = balance(CREDIT_CARD), checking = balance(CHECKING);
        assertNull(DBUtil.transferFunds("jsmith", CREDIT_CARD, CHECKING, 10));
        assertEquals(owed - 10, balance(CREDIT_CARD), 0.001);
        assertEquals(checking - 10, balance(CHECKING), 0.001);
        assertEquals("Payment 10.0", lastHistoryLine(CREDIT_CARD));
    }

    @Test
    void allowsAnOverdraft() throws SQLException { // a bug, pinned on purpose
        double savings = balance(SAVINGS);
        assertNull(DBUtil.transferFunds("jsmith", CHECKING, SAVINGS, savings + 1));
        assertTrue(balance(SAVINGS) < 0);
        assertNull(DBUtil.transferFunds("jsmith", SAVINGS, CHECKING, savings + 1)); // put it back
    }

    @Test
    void aTransferToTheSameAccountCreatesMoney() throws SQLException { // a bug, pinned on purpose
        double savings = balance(SAVINGS);
        assertNull(DBUtil.transferFunds("jsmith", SAVINGS, SAVINGS, 10));
        assertEquals(savings + 10, balance(SAVINGS), 0.001);
    }

    @Test
    void aFailureHalfwayLosesTheMoney() throws SQLException { // a bug, pinned on purpose
        double savings = balance(SAVINGS), checking = balance(CHECKING);
        // Make the database refuse the second update, the one that adds the money.
        try (Connection db = DriverManager.getConnection("jdbc:derby:altoro"); Statement sql = db.createStatement()) {
            sql.execute("ALTER TABLE ACCOUNTS ADD CONSTRAINT NO_DEPOSIT CHECK (ACCOUNT_ID <> " + CHECKING
                    + " OR BALANCE <= " + checking + ")");
            try {
                assertEquals("Transaction failed. Please try again later.",
                        DBUtil.transferFunds("jsmith", CHECKING, SAVINGS, 10));
            } finally {
                sql.execute("ALTER TABLE ACCOUNTS DROP CONSTRAINT NO_DEPOSIT");
            }
        }
        assertEquals(savings - 10, balance(SAVINGS), 0.001); // the money left one account
        assertEquals(checking, balance(CHECKING), 0.001); // and never reached the other
    }
}

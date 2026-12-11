package com.knowprogram.accounts;

import org.junit.jupiter.api.Test;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;

// Replace the MySQL datasource with an in-memory H2 database, so the test needs no running MySQL.
@AutoConfigureTestDatabase
@SpringBootTest
class AccountsApplicationTests {

    @Test
    void contextLoads() {
    }

}

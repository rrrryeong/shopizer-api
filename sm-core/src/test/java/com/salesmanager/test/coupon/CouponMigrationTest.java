package com.salesmanager.test.coupon;

import java.sql.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouponMigrationTest {
    @Test void appliesSchemaAndEnforcesDatabaseUniqueness() throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:coupon_migration;MODE=MySQL", "sa", "");
             Statement s = c.createStatement()) {
            s.execute("CREATE TABLE SHOPPING_CART (SHP_CART_ID BIGINT PRIMARY KEY)");
            s.execute("CREATE TABLE ORDER_PRODUCT (ORDER_PRODUCT_ID BIGINT PRIMARY KEY)");
            String sql;
            try (java.io.InputStream input = getClass().getResourceAsStream("/db/20261206-member-coupons.sql")) {
                assertNotNull(input); sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            for (String command : sql.replaceAll("(?m)--.*$", "").split(";")) if (!command.trim().isEmpty()) s.execute(command);
            s.execute("INSERT INTO COUPON_POLICY (ID,STORE_ID,NAME,DISCOUNT_AMOUNT,MINIMUM_AMOUNT,VALID_DAYS,STARTS_AT,ENDS_AT,ACTIVE,ACTIVE_STORE_ID,CURRENCY,VERSION) VALUES ('one',1,'Welcome',5,10,7,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,TRUE,1,'USD',0)");
            s.execute("INSERT INTO CUSTOMER_COUPON (ID,STORE_ID,CUSTOMER_ID,POLICY_ID,ISSUE_REASON,NAME,DISCOUNT_AMOUNT,MINIMUM_AMOUNT,CURRENCY,ISSUED_AT,EXPIRES_AT,STATUS,VERSION) VALUES ('coupon',1,10,'one','SIGNUP','Welcome',5,10,'USD',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'AVAILABLE',0)");
            try (java.io.InputStream input = getClass().getResourceAsStream("/db/20261207-signup-coupon-bundle-h2-postgresql.sql")) {
                assertNotNull(input); sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            for (String command : sql.replaceAll("(?m)--.*$", "").split(";")) if (!command.trim().isEmpty()) s.execute(command);
            try (ResultSet preserved = s.executeQuery("SELECT DISCOUNT_AMOUNT FROM CUSTOMER_COUPON WHERE ID='coupon'")) {
                assertTrue(preserved.next()); assertEquals(0, preserved.getBigDecimal(1).compareTo(new java.math.BigDecimal("5")));
            }
            s.execute("INSERT INTO COUPON_POLICY SELECT 'two',STORE_ID,NAME,DISCOUNT_AMOUNT,MINIMUM_AMOUNT,VALID_DAYS,STARTS_AT,ENDS_AT,ACTIVE,ACTIVE_STORE_ID,CURRENCY,VERSION FROM COUPON_POLICY WHERE ID='one'");
            assertThrows(SQLException.class, () -> s.execute("INSERT INTO CUSTOMER_COUPON SELECT 'duplicate',STORE_ID,CUSTOMER_ID,POLICY_ID,ISSUE_REASON,NAME,DISCOUNT_AMOUNT,MINIMUM_AMOUNT,CURRENCY,ISSUED_AT,EXPIRES_AT,STATUS,ATTEMPT_ID,VERSION FROM CUSTOMER_COUPON WHERE ID='coupon'"));
            s.execute("INSERT INTO CUSTOMER_COUPON SELECT 'second-policy',STORE_ID,CUSTOMER_ID,'two',ISSUE_REASON,NAME,DISCOUNT_AMOUNT,MINIMUM_AMOUNT,CURRENCY,ISSUED_AT,EXPIRES_AT,STATUS,ATTEMPT_ID,VERSION FROM CUSTOMER_COUPON WHERE ID='coupon'");
            s.execute("INSERT INTO COUPON_ATTEMPT (ID,STORE_ID,CUSTOMER_ID,COUPON_ID,CART_CODE,REQUEST_KEY,STATUS,CREATED_AT) VALUES ('attempt',1,10,'coupon','cart','key','RESERVED',CURRENT_TIMESTAMP)");
            assertThrows(SQLException.class, () -> s.execute("INSERT INTO COUPON_ATTEMPT SELECT 'duplicate',STORE_ID,CUSTOMER_ID,COUPON_ID,CART_CODE,REQUEST_KEY,STATUS,CREATED_AT,ORDER_ID,NOTE FROM COUPON_ATTEMPT WHERE ID='attempt'"));
        }
    }
}

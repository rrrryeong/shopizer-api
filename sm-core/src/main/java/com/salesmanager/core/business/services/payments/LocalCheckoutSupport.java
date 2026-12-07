package com.salesmanager.core.business.services.payments;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Local H2 checkout records payment as complete without contacting a payment provider. */
@Component
public class LocalCheckoutSupport {
    public static final String MODULE = "assumed-paid";
    private final DataSource dataSource;
    private final boolean assumePaid;
    private volatile Boolean h2;

    public LocalCheckoutSupport(DataSource dataSource,
            @Value("${checkout.assume-paid:true}") boolean assumePaid) {
        this.dataSource = dataSource;
        this.assumePaid = assumePaid;
    }

    public boolean isH2() {
        if (h2 == null) {
            try (Connection connection = dataSource.getConnection()) {
                h2 = "H2".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName());
            } catch (SQLException e) {
                throw new IllegalStateException("Cannot determine local checkout database", e);
            }
        }
        return h2;
    }

    public boolean isAssumedPaidEnabled() { return assumePaid && isH2(); }
}

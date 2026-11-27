package com.finora.banking.adapter.out.persistence;

import com.finora.banking.application.port.out.AccountNumberGenerator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PostgresAccountNumberGenerator implements AccountNumberGenerator {
    private final JdbcTemplate jdbc;

    public PostgresAccountNumberGenerator(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public String nextNumber() {
        Long number = jdbc.queryForObject("SELECT nextval('banking.account_number_seq')", Long.class);
        return number.toString();
    }
}

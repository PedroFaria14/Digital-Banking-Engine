CREATE SEQUENCE banking.account_number_seq
    AS BIGINT START WITH 100000000001 MINVALUE 100000000001 MAXVALUE 999999999999 NO CYCLE;

-- Preserve existing numbers, including any imported 12-digit accounts.
DO $$
BEGIN
    PERFORM setval('banking.account_number_seq',
        GREATEST(100000000001,
            COALESCE((SELECT max(number::bigint) FROM banking.accounts WHERE length(number) = 12), 100000000000) + 1), false);
END;
$$;

CREATE TABLE banking.transaction_idempotency (
    user_id BIGINT NOT NULL REFERENCES banking.users(id),
    request_key UUID NOT NULL,
    transaction_id BIGINT NOT NULL UNIQUE REFERENCES banking.transactions(id),
    PRIMARY KEY (user_id, request_key)
);

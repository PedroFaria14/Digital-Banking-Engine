package com.finora.banking.adapter.in.web.controller;

import com.finora.banking.adapter.in.web.dto.TransactionRequest;
import com.finora.banking.adapter.in.web.dto.TransactionResponse;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.model.ProcessTransactionCommand;
import com.finora.banking.application.port.in.ProcessTransactionUseCase;
import com.finora.banking.domain.model.Money;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/transactions", produces = MediaType.APPLICATION_JSON_VALUE)
public class TransactionController {
    private final ProcessTransactionUseCase operations;

    public TransactionController(ProcessTransactionUseCase operations) { this.operations = operations; }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TransactionResponse> process(@Valid @RequestBody TransactionRequest request,
                                                      @RequestHeader("Idempotency-Key") String idempotencyKey) {
        var command = new ProcessTransactionCommand(request.type(), request.sourceAccountId(), request.destinationAccountId(),
                new Money(request.amount()), parseKey(idempotencyKey));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(TransactionResponse.from(operations.process(command)));
    }

    private UUID parseKey(String value) {
        if (!value.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")) {
            throw new InvalidInputException("idempotencyKey");
        }
        return UUID.fromString(value);
    }
}

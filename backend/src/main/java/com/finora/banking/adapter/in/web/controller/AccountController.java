package com.finora.banking.adapter.in.web.controller;

import com.finora.banking.adapter.in.web.dto.AccountPageResponse;
import com.finora.banking.adapter.in.web.dto.AccountResponse;
import com.finora.banking.adapter.in.web.dto.CreateAccountRequest;
import com.finora.banking.adapter.in.web.dto.PageQueryRequest;
import com.finora.banking.adapter.in.web.dto.StatementFiltersRequest;
import com.finora.banking.adapter.in.web.dto.TransactionPageResponse;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.StatementQuery;
import com.finora.banking.application.port.in.CreateAccountUseCase;
import com.finora.banking.application.port.in.GetAccountUseCase;
import com.finora.banking.application.port.in.ListAccountsUseCase;
import com.finora.banking.application.port.in.GetStatementUseCase;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/accounts", produces = MediaType.APPLICATION_JSON_VALUE)
public class AccountController {
    private final CreateAccountUseCase creation;
    private final GetAccountUseCase query;
    private final ListAccountsUseCase listing;
    private final GetStatementUseCase statements;

    public AccountController(CreateAccountUseCase creation, GetAccountUseCase query, ListAccountsUseCase listing,
                              GetStatementUseCase statements) {
        this.creation = creation;
        this.query = query;
        this.listing = listing;
        this.statements = statements;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AccountResponse> create(@RequestBody CreateAccountRequest request) {
        var account = creation.createOwnAccount();
        return ResponseEntity.created(URI.create("/api/accounts/" + account.id())).cacheControl(CacheControl.noStore())
                .body(AccountResponse.from(account));
    }

    @GetMapping
    public ResponseEntity<AccountPageResponse> list(@Valid @ModelAttribute PageQueryRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(AccountPageResponse.from(listing.listOwnAccounts(new PageQuery(request.page(), request.size()))));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> get(@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AccountResponse.from(query.getOwnAccount(id)));
    }

    @GetMapping("/{id}/transactions")
    public ResponseEntity<TransactionPageResponse> statement(@PathVariable long id,
                                                            @Valid @ModelAttribute PageQueryRequest page,
                                                            @Valid @ModelAttribute StatementFiltersRequest filters) {
        var query = new StatementQuery(new PageQuery(page.page(), page.size()), filters.from(), filters.to(), filters.type());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(TransactionPageResponse.from(statements.getOwnAccountStatement(id, query)));
    }
}

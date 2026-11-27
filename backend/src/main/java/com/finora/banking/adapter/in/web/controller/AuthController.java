package com.finora.banking.adapter.in.web.controller;

import com.finora.banking.adapter.in.web.dto.LoginRequest;
import com.finora.banking.adapter.in.web.dto.RegisterRequest;
import com.finora.banking.adapter.in.web.dto.TokenResponse;
import com.finora.banking.adapter.in.web.dto.UserProfileResponse;
import com.finora.banking.application.model.LoginCommand;
import com.finora.banking.application.model.RegisterUserCommand;
import com.finora.banking.application.port.in.LoginUseCase;
import com.finora.banking.application.port.in.RegisterUserUseCase;
import com.finora.banking.domain.model.EmailAddress;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthController {

    private final RegisterUserUseCase registration;
    private final LoginUseCase login;

    public AuthController(RegisterUserUseCase registration, LoginUseCase login) {
        this.registration = registration;
        this.login = login;
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserProfileResponse> register(@Valid @RequestBody RegisterRequest request) {
        var profile = registration.register(new RegisterUserCommand(
                request.name(), new EmailAddress(request.email()), request.password()));
        return ResponseEntity.created(URI.create("/api/users/me")).cacheControl(CacheControl.noStore())
                .body(UserProfileResponse.from(profile));
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        var token = login.login(new LoginCommand(new EmailAddress(request.email()), request.password()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TokenResponse.from(token));
    }
}

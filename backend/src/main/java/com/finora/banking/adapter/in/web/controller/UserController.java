package com.finora.banking.adapter.in.web.controller;

import com.finora.banking.adapter.in.web.dto.UserProfileResponse;
import com.finora.banking.application.port.in.GetCurrentUserUseCase;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/users", produces = MediaType.APPLICATION_JSON_VALUE)
public class UserController {

    private final GetCurrentUserUseCase currentUser;

    public UserController(GetCurrentUserUseCase currentUser) {
        this.currentUser = currentUser;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(UserProfileResponse.from(currentUser.getCurrentUser()));
    }
}

package com.finora.banking.infrastructure.config;

import com.finora.banking.application.port.in.GetCurrentUserUseCase;
import com.finora.banking.application.port.in.LoginUseCase;
import com.finora.banking.application.port.in.RegisterUserUseCase;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.PasswordHasher;
import com.finora.banking.application.port.out.TokenIssuer;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.application.usecase.GetCurrentUserService;
import com.finora.banking.application.usecase.LoginService;
import com.finora.banking.application.usecase.RegisterUserService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AuthenticationUseCaseConfiguration {

    @Bean
    RegisterUserUseCase registerUserUseCase(UserRepository users, PasswordHasher passwords, Clock clock) {
        return new RegisterUserService(users, passwords, clock);
    }

    @Bean
    LoginUseCase loginUseCase(UserRepository users, PasswordHasher passwords, TokenIssuer tokens) {
        return new LoginService(users, passwords, tokens);
    }

    @Bean
    GetCurrentUserUseCase getCurrentUserUseCase(UserRepository users, CurrentUserIdentity identity) {
        return new GetCurrentUserService(users, identity);
    }
}

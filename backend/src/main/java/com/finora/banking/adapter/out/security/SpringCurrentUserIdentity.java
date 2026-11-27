package com.finora.banking.adapter.out.security;

import com.finora.banking.application.exception.AuthenticationRequiredException;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class SpringCurrentUserIdentity implements CurrentUserIdentity {

    @Override
    public long requireUserId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt && jwt.isAuthenticated()) {
            try {
                long id = Long.parseLong(jwt.getToken().getSubject());
                if (id > 0) {
                    return id;
                }
            } catch (NumberFormatException exception) {
                throw new AuthenticationRequiredException();
            }
        }
        throw new AuthenticationRequiredException();
    }
}

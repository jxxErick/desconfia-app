package br.dev.erick.scamradar.identity.controller;

import br.dev.erick.scamradar.identity.dto.AuthStatus;
import br.dev.erick.scamradar.identity.dto.Credentials;
import br.dev.erick.scamradar.identity.dto.MemberResponse;
import br.dev.erick.scamradar.identity.dto.SetupRequest;
import br.dev.erick.scamradar.identity.service.AccountService;
import br.dev.erick.scamradar.identity.service.LoginAttempts;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import br.dev.erick.scamradar.shared.security.CurrentUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AccountService accounts;
    private final LoginAttempts attempts;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contexts;
    private final TokenBasedRememberMeServices rememberMe;

    AuthController(
            AccountService accounts,
            LoginAttempts attempts,
            AuthenticationManager authenticationManager,
            SecurityContextRepository contexts,
            TokenBasedRememberMeServices rememberMe) {
        this.accounts = accounts;
        this.attempts = attempts;
        this.authenticationManager = authenticationManager;
        this.contexts = contexts;
        this.rememberMe = rememberMe;
    }

    /** Boot call of the front; also makes Spring issue the XSRF-TOKEN cookie. */
    @GetMapping("/status")
    AuthStatus status(CsrfToken csrf, @Nullable Authentication authentication) {
        csrf.getToken();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUserPrincipal principal) {
            return AuthStatus.signedIn(
                    MemberResponse.of(accounts.member(principal.currentUser().id())));
        }
        return AuthStatus.anonymous(accounts.setupRequired());
    }

    @PostMapping("/setup")
    @ResponseStatus(HttpStatus.CREATED)
    AuthStatus setup(@Valid @RequestBody SetupRequest body, HttpServletRequest request, HttpServletResponse response) {
        var guardian = accounts.createFirstGuardian(body);
        signIn(guardian.username(), body.password(), request, response);
        return AuthStatus.signedIn(MemberResponse.of(guardian));
    }

    @PostMapping("/login")
    AuthStatus login(@Valid @RequestBody Credentials body, HttpServletRequest request, HttpServletResponse response) {
        String username = body.username().trim();
        attempts.check(username);
        try {
            var principal = signIn(username, body.password(), request, response);
            attempts.succeeded(username);
            return AuthStatus.signedIn(MemberResponse.of(accounts.member(principal.id())));
        } catch (AuthenticationException e) {
            attempts.failed(username);
            throw e;
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request, HttpServletResponse response, @Nullable Authentication authentication) {
        rememberMe.logout(request, response, authentication);
        new SecurityContextLogoutHandler().logout(request, response, authentication);
    }

    @GetMapping("/me")
    MemberResponse me(CurrentUser user) {
        return MemberResponse.of(accounts.member(user.id()));
    }

    private CurrentUser signIn(
            String username, String password, HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        if (request.getSession(false) != null) {
            request.changeSessionId(); // no session fixation
        }
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        rememberMe.loginSuccess(request, response, authentication);
        if (authentication.getPrincipal() instanceof CurrentUserPrincipal principal) {
            return principal.currentUser();
        }
        throw new IllegalStateException("unexpected principal type");
    }
}

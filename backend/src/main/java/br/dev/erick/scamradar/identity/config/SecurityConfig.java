package br.dev.erick.scamradar.identity.config;

import br.dev.erick.scamradar.identity.service.FamilyUserDetailsService;
import br.dev.erick.scamradar.shared.service.SettingService;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.RememberMeAuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices.RememberMeTokenAlgorithm;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * Session cookie + SPA-style CSRF (XSRF-TOKEN cookie), JSON login, and a signed remember-me cookie so the phone stays
 * signed in across restarts (docs/02-design.md §15).
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    static final String REMEMBER_ME_COOKIE = "DS_REMEMBER";
    static final String REMEMBER_ME_KEY_SETTING = "identity.remember-me-key";

    private static final String[] PUBLIC_PATHS = {
        "/api/auth/status",
        "/api/auth/setup",
        "/api/auth/login",
        "/api/auth/logout",
        "/api/auth/invites/**",
        "/api/actuator/health",
        "/api/actuator/health/**"
    };

    @Bean
    SecurityFilterChain api(
            HttpSecurity http, SecurityContextRepository contexts, TokenBasedRememberMeServices rememberMe) {
        http.csrf(csrf -> csrf.spa())
                .securityContext(context -> context.securityContextRepository(contexts))
                .rememberMe(remember -> remember.rememberMeServices(rememberMe).key(rememberMe.getKey()))
                .authorizeHttpRequests(auth -> auth.requestMatchers(PUBLIC_PATHS)
                        .permitAll()
                        .requestMatchers("/api/admin/**", "/api/actuator/**")
                        .hasRole("GUARDIAN")
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                .exceptionHandling(
                        errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    TokenBasedRememberMeServices rememberMeServices(
            FamilyUserDetailsService users, SettingService settings, IdentityProperties properties) {
        String key = settings.getOrCreate(REMEMBER_ME_KEY_SETTING, SecurityConfig::randomKey);
        var services = new TokenBasedRememberMeServices(key, users, RememberMeTokenAlgorithm.SHA256);
        services.setCookieName(REMEMBER_ME_COOKIE);
        services.setAlwaysRemember(true);
        services.setUseSecureCookie(properties.secureCookies());
        services.setTokenValiditySeconds(
                (int) Duration.ofDays(properties.rememberMeDays()).toSeconds());
        return services;
    }

    @Bean
    AuthenticationManager authenticationManager(
            FamilyUserDetailsService users, PasswordEncoder encoder, TokenBasedRememberMeServices rememberMe) {
        var passwords = new DaoAuthenticationProvider(users);
        passwords.setPasswordEncoder(encoder);
        return new ProviderManager(passwords, new RememberMeAuthenticationProvider(rememberMe.getKey()));
    }

    /** Signing key created on first start and kept in the database, so cookies survive restarts. */
    private static String randomKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}

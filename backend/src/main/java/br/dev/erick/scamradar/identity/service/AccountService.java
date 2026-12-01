package br.dev.erick.scamradar.identity.service;

import br.dev.erick.scamradar.identity.dto.SetupRequest;
import br.dev.erick.scamradar.identity.model.AppUser;
import br.dev.erick.scamradar.identity.repository.AppUserRepository;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.exception.ConflictException;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AccountService(AppUserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public boolean setupRequired() {
        return users.count() == 0;
    }

    @Transactional(readOnly = true)
    public AppUser member(long id) {
        return users.findById(id).orElseThrow(() -> NotFoundException.of("Usuário"));
    }

    /** The very first access creates the guardian (RF31). */
    @Transactional
    public AppUser createFirstGuardian(SetupRequest request) {
        if (!setupRequired()) {
            throw new ConflictException("O Desconfia já foi configurado. Faça login.");
        }
        if (!request.password().equals(request.confirmation())) {
            throw new BusinessException("As senhas não conferem.");
        }
        var guardian = AppUser.guardian(
                request.username().trim(),
                request.name().trim(),
                blankToNull(request.email()),
                passwordEncoder.encode(request.password()),
                clock.instant());
        return users.save(guardian);
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

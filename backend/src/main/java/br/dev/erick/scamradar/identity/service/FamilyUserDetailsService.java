package br.dev.erick.scamradar.identity.service;

import br.dev.erick.scamradar.identity.repository.AppUserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FamilyUserDetailsService implements UserDetailsService {

    private final AppUserRepository users;

    public FamilyUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        return users.findByUsernameIgnoreCase(username.trim())
                .map(FamilyUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("unknown user"));
    }
}

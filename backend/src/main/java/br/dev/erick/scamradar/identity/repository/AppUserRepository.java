package br.dev.erick.scamradar.identity.repository;

import br.dev.erick.scamradar.identity.model.AppUser;
import br.dev.erick.scamradar.identity.model.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    List<AppUser> findByActiveTrueOrderByRoleAscNameAsc();

    List<AppUser> findByRoleAndActiveTrueOrderByName(Role role);
}

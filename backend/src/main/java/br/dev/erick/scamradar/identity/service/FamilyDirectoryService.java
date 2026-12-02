package br.dev.erick.scamradar.identity.service;

import br.dev.erick.scamradar.identity.FamilyDirectory;
import br.dev.erick.scamradar.identity.FamilyMember;
import br.dev.erick.scamradar.identity.model.AppUser;
import br.dev.erick.scamradar.identity.model.Role;
import br.dev.erick.scamradar.identity.repository.AppUserRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FamilyDirectoryService implements FamilyDirectory {

    private final AppUserRepository users;

    public FamilyDirectoryService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FamilyMember> member(long id) {
        return users.findById(id).filter(AppUser::isActive).map(FamilyDirectoryService::toMember);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FamilyMember> guardians() {
        return users.findByRoleAndActiveTrueOrderByName(Role.GUARDIAN).stream()
                .map(FamilyDirectoryService::toMember)
                .toList();
    }

    private static FamilyMember toMember(AppUser user) {
        return new FamilyMember(
                user.id(),
                user.name(),
                user.isGuardian(),
                user.autoHelp(),
                user.notifyByEmail() ? user.email().orElse(null) : null);
    }
}

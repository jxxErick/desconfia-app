package br.dev.erick.scamradar.identity.service;

import br.dev.erick.scamradar.identity.dto.MemberResponse;
import br.dev.erick.scamradar.identity.dto.MemberUpdateRequest;
import br.dev.erick.scamradar.identity.dto.PreferencesRequest;
import br.dev.erick.scamradar.identity.model.AppUser;
import br.dev.erick.scamradar.identity.repository.AppUserRepository;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The family as the guardian manages it, and the preferences each member sets for themselves. */
@Service
public class MemberService {

    private final AppUserRepository users;

    public MemberService(AppUserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> members() {
        List<AppUser> active = users.findByActiveTrueOrderByRoleAscNameAsc();
        Map<Long, String> names = active.stream().collect(Collectors.toMap(AppUser::id, AppUser::name));
        return active.stream()
                .map(user -> MemberResponse.of(
                        user, user.guardianId().map(names::get).orElse(null)))
                .toList();
    }

    @Transactional
    public MemberResponse update(long id, MemberUpdateRequest request) {
        AppUser member = active(id);
        member.changeAutoHelp(request.autoHelp());
        return describe(member);
    }

    @Transactional
    public void deactivate(CurrentUser guardian, long id) {
        if (guardian.id() == id) {
            throw new BusinessException("Você não pode tirar a si mesmo da família.");
        }
        active(id).deactivate();
    }

    @Transactional
    public MemberResponse changePreferences(CurrentUser user, PreferencesRequest request) {
        AppUser member = active(user.id());
        member.changeDisplay(request.largeText(), request.highContrast());
        member.changeEmail(blankToNull(request.email()), request.notifyByEmail());
        return describe(member);
    }

    @Transactional(readOnly = true)
    public MemberResponse describe(long id) {
        return describe(active(id));
    }

    private MemberResponse describe(AppUser member) {
        String guardianName =
                member.guardianId().flatMap(users::findById).map(AppUser::name).orElse(null);
        return MemberResponse.of(member, guardianName);
    }

    private AppUser active(long id) {
        return users.findById(id).filter(AppUser::isActive).orElseThrow(() -> NotFoundException.of("o membro"));
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

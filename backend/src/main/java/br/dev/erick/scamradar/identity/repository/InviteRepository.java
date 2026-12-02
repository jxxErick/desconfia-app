package br.dev.erick.scamradar.identity.repository;

import br.dev.erick.scamradar.identity.model.Invite;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InviteRepository extends JpaRepository<Invite, Long> {

    Optional<Invite> findByTokenHash(String tokenHash);

    /** Locked while it is being used, so two people cannot spend the same link at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invite i where i.tokenHash = :tokenHash")
    Optional<Invite> lockByTokenHash(String tokenHash);

    @Query("select i from Invite i where i.usedAt is null and i.expiresAt > :now order by i.createdAt desc")
    List<Invite> pending(Instant now);
}

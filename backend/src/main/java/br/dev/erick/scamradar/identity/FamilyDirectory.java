package br.dev.erick.scamradar.identity;

import java.util.List;
import java.util.Optional;

/** Who is in the family, for the modules that ask for help and send notices (public API of identity). */
public interface FamilyDirectory {

    Optional<FamilyMember> member(long id);

    /** The active guardians: they answer help requests. */
    List<FamilyMember> guardians();
}

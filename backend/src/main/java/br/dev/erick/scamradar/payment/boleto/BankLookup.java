package br.dev.erick.scamradar.payment.boleto;

import java.util.Optional;

/** Bank name by its 3-digit COMPE code (implemented by the BCB participants directory). */
@FunctionalInterface
public interface BankLookup {

    Optional<String> nameOf(String code);
}

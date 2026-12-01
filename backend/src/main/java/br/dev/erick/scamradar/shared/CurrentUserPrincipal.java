package br.dev.erick.scamradar.shared;

/** Implemented by the security principal of the identity module, so other modules never depend on it. */
public interface CurrentUserPrincipal {

    CurrentUser currentUser();
}

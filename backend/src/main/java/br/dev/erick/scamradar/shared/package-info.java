/**
 * Shared kernel: problem details, exceptions, the current user, settings, files, text folding and the SSRF-safe HTTP
 * client. Open module: every module may use any of its packages.
 */
@ApplicationModule(
        type = ApplicationModule.Type.OPEN,
        allowedDependencies = {})
@NullMarked
package br.dev.erick.scamradar.shared;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

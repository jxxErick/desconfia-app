/** Shared kernel: problem details, text normalization, clock, files and the SSRF-safe HTTP client. */
@ApplicationModule(allowedDependencies = {})
@NullMarked
package br.dev.erick.scamradar.shared;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

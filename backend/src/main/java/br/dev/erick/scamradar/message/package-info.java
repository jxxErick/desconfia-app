/** Message detectors: language patterns and phone numbers. */
@ApplicationModule(allowedDependencies = {"analysis::spi", "brand", "shared"})
@NullMarked
package br.dev.erick.scamradar.message;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

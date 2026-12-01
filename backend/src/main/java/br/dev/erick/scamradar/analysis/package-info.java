/** Analysis pipeline: SPI, combination rules, scoring, verdict, history and live events. */
@ApplicationModule(allowedDependencies = {"shared"})
@NullMarked
package br.dev.erick.scamradar.analysis;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

/** Help requests between protected people and the guardian, plus the dashboard. */
@ApplicationModule(allowedDependencies = {"analysis", "analysis::spi", "identity", "notification", "shared"})
@NullMarked
package br.dev.erick.scamradar.family;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

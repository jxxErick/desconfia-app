/** Optional Claude integration: context detector and plain-language explanation. */
@ApplicationModule(allowedDependencies = {"analysis", "analysis::spi", "shared"})
@NullMarked
package br.dev.erick.scamradar.ai;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

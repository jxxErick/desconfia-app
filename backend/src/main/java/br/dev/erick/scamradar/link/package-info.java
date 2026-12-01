/** Link detectors: registrable domain, RDAP age, brand lookalikes and reputation. */
@ApplicationModule(allowedDependencies = {"analysis::spi", "brand", "shared"})
@NullMarked
package br.dev.erick.scamradar.link;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

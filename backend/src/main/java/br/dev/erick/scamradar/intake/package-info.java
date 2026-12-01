/** Content extractors: text, image, PDF, QR codes, barcodes and OCR. */
@ApplicationModule(allowedDependencies = {"analysis::spi", "shared"})
@NullMarked
package br.dev.erick.scamradar.intake;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;

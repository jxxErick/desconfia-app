package br.dev.erick.scamradar.analysis.spi;

/**
 * A structured x-ray (boleto, Pix, link). Not sealed on purpose: each module brings its own record and the front picks
 * the component by {@link #kind()}, so analysis never depends on payment or link.
 */
public interface Finding {

    String kind();
}

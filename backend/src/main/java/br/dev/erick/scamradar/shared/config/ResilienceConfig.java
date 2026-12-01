package br.dev.erick.scamradar.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/** Turns on Spring 7's own @Retryable and @ConcurrencyLimit (no extra library). */
@Configuration(proxyBeanMethods = false)
@EnableResilientMethods
class ResilienceConfig {}

package br.dev.erick.scamradar.shared.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Background jobs (bank list refresh, retention); off in tests with scamradar.jobs.enabled=false. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty(name = "scamradar.jobs.enabled", matchIfMissing = true)
class SchedulingConfig {}

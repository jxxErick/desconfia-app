package br.dev.erick.scamradar.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Module listeners (@ApplicationModuleListener) run after the commit, on Spring Boot's task executor (virtual
 * threads), so a slow e-mail never holds the request that caused it.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
class AsyncConfig {}

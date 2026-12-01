package br.dev.erick.scamradar.message.config;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class MessageConfig {

    @Bean
    MessagePatterns messagePatterns() {
        return MessagePatterns.load();
    }
}

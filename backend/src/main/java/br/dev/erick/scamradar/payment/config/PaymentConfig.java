package br.dev.erick.scamradar.payment.config;

import br.dev.erick.scamradar.payment.bank.BankDirectory;
import br.dev.erick.scamradar.payment.boleto.BoletoInspector;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The boleto and Pix math is plain Java; this is where it becomes Spring beans. */
@Configuration(proxyBeanMethods = false)
class PaymentConfig {

    @Bean
    BoletoInspector boletoInspector(BankDirectory banks, Clock clock) {
        return new BoletoInspector(banks, clock);
    }
}

package br.dev.erick.scamradar.payment.controller;

import br.dev.erick.scamradar.payment.dto.BoletoXray;
import br.dev.erick.scamradar.payment.dto.InspectRequest;
import br.dev.erick.scamradar.payment.dto.PixXray;
import br.dev.erick.scamradar.payment.service.BoletoService;
import br.dev.erick.scamradar.payment.service.PixService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Instant x-rays while the user pastes (RF15, RF16, RF19). Nothing is stored. */
@RestController
@RequestMapping("/api/payment")
class PaymentController {

    private final BoletoService boletos;
    private final PixService pix;

    PaymentController(BoletoService boletos, PixService pix) {
        this.boletos = boletos;
        this.pix = pix;
    }

    @PostMapping("/boleto/inspect")
    BoletoXray inspectBoleto(@Valid @RequestBody InspectRequest request) {
        return boletos.inspect(request.text());
    }

    @PostMapping("/pix/inspect")
    PixXray inspectPix(@Valid @RequestBody InspectRequest request) {
        return pix.inspect(request.text());
    }
}

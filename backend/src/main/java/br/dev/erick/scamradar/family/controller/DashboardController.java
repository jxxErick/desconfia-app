package br.dev.erick.scamradar.family.controller;

import br.dev.erick.scamradar.family.dto.DashboardResponse;
import br.dev.erick.scamradar.family.service.DashboardService;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The guardian's dashboard (RF41). */
@RestController
class DashboardController {

    private final DashboardService dashboard;

    DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    /** months: how many, the current one included (1 to 12). */
    @GetMapping("/api/dashboard")
    DashboardResponse dashboard(CurrentUser user, @RequestParam(defaultValue = "6") int months) {
        return dashboard.dashboard(user, months);
    }
}

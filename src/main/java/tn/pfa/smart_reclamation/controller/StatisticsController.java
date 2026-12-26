package tn.pfa.smart_reclamation.controller;

import java.security.Principal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import tn.pfa.smart_reclamation.enums.*;
import tn.pfa.smart_reclamation.service.StatisticsService;
import tn.pfa.smart_reclamation.service.StatisticsService.Period;
import tn.pfa.smart_reclamation.dto.StatisticsReport;

@RestController
@RequestMapping("/api/admin/statistics")
public class StatisticsController {
    private final StatisticsService service;

    public StatisticsController(StatisticsService service) { this.service = service; }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public org.springframework.http.ResponseEntity<?> invalidPeriod(org.springframework.web.server.ResponseStatusException ex) {
        return org.springframework.http.ResponseEntity.status(ex.getStatusCode())
                .body(java.util.Map.of("message", "Sélectionnez une période passée ou en cours de 1 à 366 jours et un employé valide."));
    }

    @GetMapping("/overview")
    public StatisticsReport overview(Principal principal,
            @RequestParam(defaultValue="LAST_30") Period period,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required=false) Category category, @RequestParam(required=false) Priority priority,
            @RequestParam(required=false) ReclamationStatus status, @RequestParam(required=false) Long employeeId) {
        return service.report(principal.getName(), period, from, to, category, priority, status, employeeId);
    }
}

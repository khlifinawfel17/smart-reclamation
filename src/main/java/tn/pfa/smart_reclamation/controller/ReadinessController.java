package tn.pfa.smart_reclamation.controller;

import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Readiness of the portal. AI has a separate fallback and is not a prerequisite. */
@RestController
public class ReadinessController {
    private final DataSource database;

    public ReadinessController(DataSource database) {
        this.database = database;
    }

    @GetMapping("/healthz")
    public ResponseEntity<Void> ready() {
        try (var connection = database.getConnection()) {
            if (connection.isValid(2)) return ResponseEntity.ok().build();
        } catch (SQLException unavailable) {
            // No database metadata or exception details on the public probe.
        }
        return ResponseEntity.status(503).build();
    }
}
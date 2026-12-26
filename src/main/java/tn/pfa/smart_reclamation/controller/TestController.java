package tn.pfa.smart_reclamation.controller;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@org.springframework.context.annotation.Profile("!prod")
@RestController
@RequestMapping("/api/test")
public class TestController {

    private final DataSource dataSource;

    public TestController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    public Map<String, String> testApi() {
        return Map.of(
                "status", "UP",
                "message", "API Smart Reclamation operationnelle"
        );
    }

    @GetMapping("/database")
    public ResponseEntity<Map<String, String>> testDatabase() {
        // try-with-resources : la connexion est rendue au pool automatiquement
        try (Connection connection = dataSource.getConnection()) {
            if (connection.isValid(2)) {
                return ResponseEntity.ok(Map.of(
                        "status", "UP",
                        "database", connection.getCatalog()
                ));
            }
        } catch (SQLException exception) {
            // Les details techniques ne sont pas envoyes au client
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "DOWN"));
    }
}
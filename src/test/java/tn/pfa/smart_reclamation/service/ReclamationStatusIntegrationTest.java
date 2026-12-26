package tn.pfa.smart_reclamation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import tn.pfa.smart_reclamation.dto.auth.AuthResponse;
import tn.pfa.smart_reclamation.dto.auth.LoginRequest;
import tn.pfa.smart_reclamation.dto.auth.RegisterRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ChangeReclamationStatusRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationRequest;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.ReclamationHistory;
import tn.pfa.smart_reclamation.enums.Category;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.repository.AppUserRepository;
import tn.pfa.smart_reclamation.repository.ReclamationHistoryRepository;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
class ReclamationStatusIntegrationTest {

    private static final String TEST_PASSWORD = UUID.randomUUID().toString();

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ReclamationRepository reclamationRepository;

    @Autowired
    private ReclamationHistoryRepository historyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void enforcesTransitionsRolesNotFoundHistoryAndClosedFinalState() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        RegisterRequest clientRequest = new RegisterRequest(
                "task11client_" + tag.substring(0, 16), TEST_PASSWORD,
                "Task", "Eleven", "task11-" + tag + "@example.invalid", "22334460", "Test isolé");
        HttpResponse<String> registration = send("POST", "/api/auth/register", null, clientRequest);
        assertEquals(201, registration.statusCode());
        String clientToken = login(clientRequest.username()).token();

        AppUser admin = createStaff("task11admin_" + tag.substring(0, 16), Role.ADMIN, tag + "a");
        AppUser employee = createStaff("task11employee_" + tag.substring(0, 15), Role.EMPLOYEE, tag + "e");
        String adminToken = login(admin.getUsername()).token();
        String employeeToken = login(employee.getUsername()).token();

        StatusReclamation first = createReclamation(clientToken, "Task 11 status flow");
        assertEquals(ReclamationStatus.NEW, first.status());

        HttpResponse<String> clientDenied = changeStatus(
                first.id(), clientToken, ReclamationStatus.IN_PROGRESS, "client comment");
        assertEquals(403, clientDenied.statusCode());
        assertEquals(ReclamationStatus.NEW,
                reclamationRepository.findById(first.id()).orElseThrow().getStatus());
        assertEquals(1, historyRepository.findByReclamationIdOrderByChangedAtAsc(first.id()).size());

        assertEquals(403, changeStatus(first.id(), employeeToken, ReclamationStatus.IN_PROGRESS, null).statusCode());
        assertEquals(200, send("PATCH", "/api/reclamations/" + first.id() + "/assignment",
                adminToken, Map.of("employeeId", employee.getId())).statusCode());

        StatusReclamation inProgress = expectStatus(first.id(), employeeToken,
                ReclamationStatus.IN_PROGRESS, "Prise en charge");
        assertEquals(ReclamationStatus.IN_PROGRESS, inProgress.status());
        assertNotEquals(first.updatedAt(), inProgress.updatedAt());

        HttpResponse<String> invalid = changeStatus(
                first.id(), employeeToken, ReclamationStatus.CLOSED, null);
        assertEquals(409, invalid.statusCode());
        assertEquals(3, historyRepository.findByReclamationIdOrderByChangedAtAsc(first.id()).size());

        expectStatus(first.id(), adminToken, ReclamationStatus.WAITING, null);
        expectStatus(first.id(), employeeToken, ReclamationStatus.IN_PROGRESS, null);
        expectStatus(first.id(), employeeToken, ReclamationStatus.RESOLVED, null);
        StatusReclamation closed = expectStatus(first.id(), employeeToken, ReclamationStatus.CLOSED, null);
        assertEquals(ReclamationStatus.CLOSED, closed.status());
        assertEquals(409,
                changeStatus(first.id(), adminToken, ReclamationStatus.IN_PROGRESS, null).statusCode());

        var firstHistory = historyRepository.findByReclamationIdOrderByChangedAtAsc(first.id());
        assertEquals(7, firstHistory.size());
        ReclamationHistory firstChange = firstHistory.get(2);
        assertEquals(ReclamationStatus.NEW, firstChange.getOldStatus());
        assertEquals(ReclamationStatus.IN_PROGRESS, firstChange.getNewStatus());
        assertEquals(employee.getId(), firstChange.getChangedBy().getId());
        assertEquals("Prise en charge", firstChange.getComment());
        assertNotNull(firstChange.getChangedAt());
        assertTrue(!firstChange.isCommentVisibleToClient());

        StatusReclamation rejected = createReclamation(clientToken, "Task 11 rejection flow");
        expectStatus(rejected.id(), adminToken, ReclamationStatus.REJECTED, "Motif interne");
        StatusReclamation rejectedClosed = expectStatus(
                rejected.id(), adminToken, ReclamationStatus.CLOSED, null);
        assertEquals(ReclamationStatus.CLOSED, rejectedClosed.status());

        HttpResponse<String> missing = changeStatus(
                Long.MAX_VALUE, adminToken, ReclamationStatus.CLOSED, null);
        assertEquals(404, missing.statusCode());
    }

    private AppUser createStaff(String username, Role role, String emailSuffix) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(TEST_PASSWORD));
        user.setFullName("Task 11 " + role);
        user.setEmail("task11-" + emailSuffix + "@example.invalid");
        user.setRole(role);
        user.setEnabled(true);
        return appUserRepository.saveAndFlush(user);
    }

    private AuthResponse login(String username) throws Exception {
        HttpResponse<String> response = send(
                "POST", "/api/auth/login", null, new LoginRequest(username, TEST_PASSWORD));
        assertEquals(200, response.statusCode());
        assertNotNull(response.body());
        return objectMapper.readValue(response.body(), AuthResponse.class);
    }

    private StatusReclamation createReclamation(String token, String subject) throws Exception {
        HttpResponse<String> response = send("POST", "/api/reclamations", token, new ReclamationRequest(
                subject, "Description complète pour le test du cycle de vie.", Category.INTERNET));
        assertEquals(201, response.statusCode());
        assertNotNull(response.body());
        return toStatusReclamation(response.body());
    }

    private StatusReclamation expectStatus(Long id, String token, ReclamationStatus status, String comment)
            throws Exception {
        HttpResponse<String> response = changeStatus(id, token, status, comment);
        assertEquals(200, response.statusCode());
        assertNotNull(response.body());
        return toStatusReclamation(response.body());
    }

    private HttpResponse<String> changeStatus(Long id, String token, ReclamationStatus status, String comment)
            throws Exception {
        return send("PATCH", "/api/reclamations/" + id + "/status", token,
                new ChangeReclamationStatusRequest(status, comment));
    }

    private HttpResponse<String> send(String method, String path, String token, Object body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        String json = body == null ? "" : objectMapper.writeValueAsString(body);
        request.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json));
        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private StatusReclamation toStatusReclamation(String json) throws Exception {
        JsonNode node = objectMapper.readTree(json);
        return new StatusReclamation(
                node.get("id").asLong(),
                ReclamationStatus.valueOf(node.get("status").asText()),
                node.get("updatedAt").asText());
    }

    private record StatusReclamation(Long id, ReclamationStatus status, String updatedAt) {
    }
}

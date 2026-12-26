package tn.pfa.smart_reclamation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import tn.pfa.smart_reclamation.dto.auth.AuthResponse;
import tn.pfa.smart_reclamation.dto.auth.LoginRequest;
import tn.pfa.smart_reclamation.dto.auth.RegisterRequest;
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
        properties = {"spring.jpa.hibernate.ddl-auto=validate","app.ai.poll=true","app.ai.poll-delay-ms=100",
                "app.ai.enabled=true","app.ai.url=http://127.0.0.1:1","app.ai.fallback=true"})
class ReclamationAssignmentIntegrationTest {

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
    void homepageAndLocalAssetsArePublicWhileClaimsRemainProtected() throws Exception {
        for (String path : java.util.List.of("/","/index.html","/css/style.css","/css/components.css","/js/api.js",
                "/assets/bootstrap/bootstrap.min.css","/assets/icons/fonts/bootstrap-icons.woff2","/register.html","/login.html",
                "/client/dashboard.html","/employee/dashboard.html","/admin/dashboard.html")) {
            var response=send("GET",path,null,null);
            assertEquals(200,response.statusCode(),path);
            assertTrue(response.headers().firstValue("Content-Security-Policy").isPresent());
        }
        assertEquals(401,send("GET","/api/reclamations",null,null).statusCode());
        assertEquals(401,send("GET","/api/test/database",null,null).statusCode());
        assertEquals(401,send("GET","/api/auth/me",null,null).statusCode());
    }

    @Test
    void adminAssignmentsAreAuditedAndEmployeeListIsScopedToCurrentUser() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        RegisterRequest clientRequest = new RegisterRequest(
                "task12client_" + tag.substring(0, 16), TEST_PASSWORD,
                "Task", "Twelve", "task12-" + tag + "@example.invalid", "22334461", "Test isolé");
        HttpResponse<String> registration = send("POST", "/api/auth/register", null, clientRequest);
        assertEquals(201, registration.statusCode());
        String clientToken = login(clientRequest.username());
        AppUser clientUser = appUserRepository.findByUsername(clientRequest.username()).orElseThrow();

        AppUser admin = createUser("task12admin_" + tag.substring(0, 16), Role.ADMIN, tag + "a", true);
        AppUser employeeOne = createUser("task12employee1_" + tag.substring(0, 14), Role.EMPLOYEE, tag + "1", true);
        AppUser employeeTwo = createUser("task12employee2_" + tag.substring(0, 14), Role.EMPLOYEE, tag + "2", true);
        AppUser disabledEmployee = createUser(
                "task12disabled_" + tag.substring(0, 14), Role.EMPLOYEE, tag + "d", false);
        String adminToken = login(admin.getUsername());
        String employeeOneToken = login(employeeOne.getUsername());
        String employeeTwoToken = login(employeeTwo.getUsername());

        JsonNode firstClaim = createReclamation(clientToken, "Task 12 à réaffecter");
        JsonNode secondClaim = createReclamation(clientToken, "Task 12 affectation simple");
        JsonNode unassignedClaim = createReclamation(clientToken, "Task 12 sans affectation");
        Long firstId = firstClaim.get("id").asLong();
        Long secondId = secondClaim.get("id").asLong();
        Long unassignedId = unassignedClaim.get("id").asLong();
        assertEquals("NEW", firstClaim.get("status").asText());

        ApiResult assigned = assign(firstId, adminToken, employeeOne.getId());
        assertEquals(200, assigned.status());
        assertEquals(employeeOne.getId().longValue(), assigned.body().get("assignedEmployeeId").asLong());
        var firstHistory = historyRepository.findByReclamationIdOrderByChangedAtAsc(firstId);
        assertEquals(2, firstHistory.size());
        ReclamationHistory firstAssignment = firstHistory.get(1);
        assertEquals(ReclamationStatus.NEW, firstAssignment.getOldStatus());
        assertEquals(ReclamationStatus.NEW, firstAssignment.getNewStatus());
        assertEquals(admin.getId(), firstAssignment.getChangedBy().getId());
        assertNotNull(firstAssignment.getChangedAt());
        assertTrue(firstAssignment.getComment().contains(employeeOne.getId().toString()));
        assertFalse(firstAssignment.isCommentVisibleToClient());

        ApiResult reassigned = assign(firstId, adminToken, employeeTwo.getId());
        assertEquals(200, reassigned.status());
        assertEquals(employeeTwo.getId().longValue(),
                reassigned.body().get("assignedEmployeeId").asLong());
        ReclamationHistory reassignment = historyRepository
                .findByReclamationIdOrderByChangedAtAsc(firstId).get(2);
        assertTrue(reassignment.getComment().contains(employeeOne.getId().toString()));
        assertTrue(reassignment.getComment().contains(employeeTwo.getId().toString()));
        assertEquals(admin.getId(), reassignment.getChangedBy().getId());
        assertEquals(403, send("PATCH", "/api/reclamations/" + firstId + "/status",
                employeeOneToken, Map.of("status", "IN_PROGRESS")).statusCode());
        assertEquals(3, historyRepository.findByReclamationIdOrderByChangedAtAsc(firstId).size());
        assertEquals(200, assign(firstId, adminToken, employeeTwo.getId()).status());
        assertEquals(3, historyRepository.findByReclamationIdOrderByChangedAtAsc(firstId).size());

        assertEquals(200, assign(secondId, adminToken, employeeTwo.getId()).status());

        HttpResponse<String> employeeOneList = send(
                "GET", "/api/reclamations/assigned-to-me", employeeOneToken, null);
        assertEquals(200, employeeOneList.statusCode());
        assertEquals(0, objectMapper.readTree(employeeOneList.body()).size());

        HttpResponse<String> employeeTwoList = send(
                "GET", "/api/reclamations/assigned-to-me", employeeTwoToken, null);
        assertEquals(200, employeeTwoList.statusCode());
        JsonNode employeeTwoClaims = objectMapper.readTree(employeeTwoList.body());
        Set<Long> visibleIds = new HashSet<>();
        employeeTwoClaims.forEach(claim -> visibleIds.add(claim.get("id").asLong()));
        assertEquals(Set.of(firstId, secondId), visibleIds);
        assertFalse(visibleIds.contains(unassignedId));

        assertEquals(403, assign(unassignedId, employeeTwoToken, employeeOne.getId()).status());
        assertEquals(403, assign(unassignedId, clientToken, employeeOne.getId()).status());
        assertEquals(401, assign(unassignedId, null, employeeOne.getId()).status());
        assertEquals(403, assign(unassignedId, adminToken, admin.getId()).status());
        assertEquals(403, assign(unassignedId, adminToken, clientUser.getId()).status());
        assertEquals(403, assign(unassignedId, adminToken, disabledEmployee.getId()).status());
        assertEquals(404, assign(unassignedId, adminToken, Long.MAX_VALUE).status());
        assertEquals(404, assign(Long.MAX_VALUE, adminToken, employeeOne.getId()).status());
        assertEquals(400, send("PATCH", "/api/reclamations/" + unassignedId + "/assignment",
                adminToken, Map.of("employeeId", 0)).statusCode());
        assertEquals(403, send("GET", "/api/reclamations/assigned-to-me", adminToken, null).statusCode());
        assertEquals(403, send("GET", "/api/reclamations/assigned-to-me", clientToken, null).statusCode());
        assertEquals(401, send("GET", "/api/reclamations/assigned-to-me", null, null).statusCode());

        String otherToken = registerOtherClient(tag);
        String path = "/api/reclamations/" + firstId;
        assertEquals(200, send("PATCH", path + "/status", employeeTwoToken,
                Map.of("status", "IN_PROGRESS", "comment", "Diagnostic interne")).statusCode());
        String timeline = path + "/history";
        JsonNode publicHistory = getJson(timeline, clientToken);
        assertEquals(2, publicHistory.size());
        assertEquals("CREATED", publicHistory.get(0).get("eventType").asText());
        assertEquals("STATUS_CHANGED", publicHistory.get(1).get("eventType").asText());
        assertEquals("NEW", publicHistory.get(1).get("oldValue").asText());
        assertEquals("IN_PROGRESS", publicHistory.get(1).get("newValue").asText());
        assertTrue(publicHistory.get(1).get("comment").isNull());
        JsonNode staffHistory = getJson(timeline, adminToken);
        assertEquals(staffHistory, getJson(timeline, employeeTwoToken));
        assertEquals(4, staffHistory.size());
        assertEquals("ASSIGNED", staffHistory.get(1).get("eventType").asText());
        assertEquals("REASSIGNED", staffHistory.get(2).get("eventType").asText());
        assertEquals(employeeOne.getId().toString(), staffHistory.get(2).get("oldValue").asText());
        assertEquals(employeeTwo.getId().toString(), staffHistory.get(2).get("newValue").asText());
        assertEquals("Diagnostic interne", staffHistory.get(3).get("comment").asText());
        assertEquals(403, send("GET", timeline, otherToken, null).statusCode());
        assertEquals(403, send("GET", timeline, employeeOneToken, null).statusCode());
        assertEquals(401, send("GET", timeline, null, null).statusCode());
        assertEquals(404, send("GET", "/api/reclamations/" + Long.MAX_VALUE + "/history", adminToken, null).statusCode());
        assertEquals(405, send("DELETE", timeline, adminToken, null).statusCode());
        verifyLegacyOrder(secondId, admin, adminToken);

        assertEquals(employeeTwo.getId(), reclamationRepository.findById(firstId).orElseThrow()
                .getAssignedEmployee().getId());
        assertEquals(1, historyRepository.findByReclamationIdOrderByChangedAtAsc(unassignedId).size());
    }

    @Test
    void notesAndTheirEventsRespectVisibilityAndCurrentAssignment() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        String owner = registerOtherClient(tag);
        String outsider = registerOtherClient(UUID.randomUUID().toString().replace("-", ""));
        AppUser admin = createUser("admin_" + tag, Role.ADMIN, tag + "a", true);
        AppUser employee = createUser("emp_" + tag, Role.EMPLOYEE, tag + "e", true);
        AppUser successor = createUser("next_" + tag, Role.EMPLOYEE, tag + "s", true);
        String adminToken = login(admin.getUsername());
        String employeeToken = login(employee.getUsername());
        long id = createReclamation(owner, "Dialogue client").get("id").asLong();
        String notes = "/api/reclamations/" + id + "/notes";
        String history = "/api/reclamations/" + id + "/history";
        var internal = Map.of("visibility", "INTERNAL", "content", "Diagnostic réservé");
        var message = Map.of("visibility", "PUBLIC", "content", "<b>Texte littéral</b>", "authorId", admin.getId());

        assertEquals(401, send("GET", notes, null, null).statusCode());
        assertEquals(401, send("POST", notes, null, message).statusCode());
        assertEquals(403, send("POST", notes, outsider, message).statusCode());
        assertEquals(403, send("GET", notes, outsider, null).statusCode());
        assertEquals(403, send("POST", notes, employeeToken, internal).statusCode());
        assertEquals(403, send("POST", notes, owner, internal).statusCode());
        for (var invalid : java.util.List.of(Map.of("visibility", "PUBLIC", "content", ""),
                Map.of("visibility", "PUBLIC", "content", "   "), Map.of("visibility", "PUBLIC", "content", "a".repeat(2001)),
                Map.of("visibility", "UNKNOWN", "content", "texte"), Map.of("content", "texte"))) {
            assertEquals(400, send("POST", notes, owner, invalid).statusCode());
        }
        assertEquals(404, send("GET", "/api/reclamations/" + Long.MAX_VALUE + "/notes", adminToken, null).statusCode());
        assertEquals(405, send("DELETE", notes, adminToken, null).statusCode());
        assertEquals(405, send("PUT", notes, adminToken, message).statusCode());
        assertEquals(0, getJson(notes, adminToken).size());
        assertEquals(1, getJson(history, adminToken).size());

        assertEquals(200, assign(id, adminToken, employee.getId()).status());
        var created = send("POST", notes, owner, message);
        assertEquals(201, created.statusCode());
        JsonNode publicNote = objectMapper.readTree(created.body());
        assertEquals("Autre Client", publicNote.get("authorName").asText());
        assertEquals("<b>Texte littéral</b>", publicNote.get("content").asText());
        assertEquals(6, publicNote.size());
        assertEquals(201, send("POST", notes, employeeToken, internal).statusCode());
        assertEquals(201, send("POST", notes, employeeToken, message).statusCode());
        assertEquals(201, send("POST", notes, adminToken, internal).statusCode());
        assertEquals(201, send("POST", notes, adminToken, Map.of("visibility", "PUBLIC", "content", "a".repeat(2000))).statusCode());

        JsonNode ownerNotes = getJson(notes, owner);
        assertEquals(3, ownerNotes.size());
        ownerNotes.forEach(note -> assertEquals("PUBLIC", note.get("visibility").asText()));
        JsonNode ownerEvents = getJson(history, owner);
        assertEquals(4, ownerEvents.size());
        assertEquals("PUBLIC_COMMENT_ADDED", ownerEvents.get(1).get("eventType").asText());
        assertEquals(publicNote.get("id").asText(), ownerEvents.get(1).get("newValue").asText());
        JsonNode allEvents = getJson(history, adminToken);
        assertEquals(7, allEvents.size());
        assertEquals("INTERNAL_NOTE_ADDED", allEvents.get(3).get("eventType").asText());
        assertEquals("INTERNAL", allEvents.get(3).get("visibility").asText());
        assertEquals(5, getJson(notes, employeeToken).size());
        assertEquals(getJson(notes, adminToken), getJson(notes, employeeToken));
        assertEquals(200, assign(id, adminToken, successor.getId()).status());
        assertEquals(403, send("GET", notes, employeeToken, null).statusCode());
        assertEquals(403, send("POST", notes, employeeToken, message).statusCode());
    }

    @Test
    void clientProfileAndDatabaseHealthRemainAvailable() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        String owner = registerOtherClient(tag);
        assertEquals(401, send("GET", "/api/test", null, null).statusCode());
        assertEquals("UP", getJson("/api/test", owner).get("status").asText());
        assertEquals(401, send("GET", "/api/test/database", null, null).statusCode());
        assertEquals("UP", getJson("/api/test/database", owner).get("status").asText());
        assertEquals(401, send("GET", "/api/clients/me", null, null).statusCode());
        var update = Map.of("firstName", "Client", "lastName", "Test", "email", "profile-" + tag + "@example.invalid",
                "phone", "22334463", "address", "Adresse de test");
        assertEquals(200, send("PUT", "/api/clients/me", owner, update).statusCode());
        assertEquals("Adresse de test", getJson("/api/clients/me", owner).get("address").asText());
    }

    @Test
    void searchScopesCountsAndCombinesFiltersInMySql() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        String owner = registerOtherClient(tag);
        String outsider = registerOtherClient(UUID.randomUUID().toString().replace("-", ""));
        AppUser employee = createUser("emp_" + tag, Role.EMPLOYEE, tag + "e", true);
        AppUser admin = createUser("admin_" + tag, Role.ADMIN, tag + "a", true);
        String staff = login(employee.getUsername());
        String manager = login(admin.getUsername());
        String api = "/api/reclamations";
        JsonNode first = createReclamation(owner, tag + " Alpha");
        JsonNode second = createReclamation(owner, tag + " Beta");
        createReclamation(outsider, tag + " Gamma");
        assertEquals(200, assign(first.get("id").asLong(), manager, employee.getId()).status());

        String key = api + "?keyword=" + tag.toUpperCase(java.util.Locale.ROOT);
        JsonNode page = getJson(key + "&size=1", owner);
        assertEquals(2, page.get("totalElements").asInt());
        assertEquals(2, page.get("totalPages").asInt());
        assertEquals(second.get("id"), page.get("content").get(0).get("id"));
        assertEquals(first.get("id"), getJson(key + "&size=1&page=1", owner).get("content").get(0).get("id"));
        assertTrue(getJson(key + "&page=9", owner).get("content").isEmpty());
        assertEquals(2, getJson(api, owner).get("totalElements").asInt());
        assertEquals(1, getJson(key, staff).get("totalElements").asInt());
        assertEquals(3, getJson(key, manager).get("totalElements").asInt());
        assertEquals(1, getJson(key, outsider).get("totalElements").asInt());
        assertEquals(1, getJson(key + "&assigned=true&employeeId=" + employee.getId(), manager).get("totalElements").asInt());
        assertEquals(2, getJson(key + "&assigned=false", manager).get("totalElements").asInt());
        String day = first.get("createdAt").asText().substring(0, 10);
        assertEquals(2, getJson(key + "&status=NEW&priority=MEDIUM&category=INTERNET&createdFrom="
                + day + "&createdTo=" + day, owner).get("totalElements").asInt());
        for (String noMatch : java.util.List.of("status=CLOSED", "priority=HIGH", "category=TELEPHONE",
                "createdFrom=2099-01-01", "createdTo=2000-01-01")) {
            assertEquals(0, getJson(key + "&" + noMatch, owner).get("totalElements").asInt());
        }
        String ref = api + "?keyword=" + first.get("reference").asText().toLowerCase(java.util.Locale.ROOT);
        assertTrue(getJson(ref, owner).get("content").get(0).get("assignedEmployeeId").isNull());
        assertEquals(0, getJson(ref, outsider).get("totalElements").asInt());
        assertEquals(2, getJson(api + "?keyword=description", owner).get("totalElements").asInt());
        assertEquals(1, getJson(api + "?keyword=" + tag + "e", staff).get("totalElements").asInt());
        assertEquals(0, getJson(api + "?keyword=" + tag + "e", owner).get("totalElements").asInt());
        assertEquals(1, getJson(api + "?keyword=Autre%20Client", staff).get("totalElements").asInt());
        assertEquals(0, getJson(api + "?keyword=%25", owner).get("totalElements").asInt());
        assertEquals(0, getJson(api + "?keyword=introuvable" + tag, owner).get("totalElements").asInt());
        for (String field : java.util.List.of("priority","status","updatedAt","createdAt","reference")) {
            assertEquals(2, getJson(key + "&sort=" + field + ",asc", owner).get("totalElements").asInt());
        }
        assertEquals(first.get("id"), getJson(key + "&sort=createdAt,asc", owner).get("content").get(0).get("id"));
        for (String invalid : java.util.List.of("page=-1", "size=0", "size=101", "page=abc", "status=UNKNOWN",
                "priority=UNKNOWN", "category=UNKNOWN", "sort=username,asc", "sort=createdAt,sideways",
                "createdFrom=2026-01-02&createdTo=2026-01-01", "createdFrom=xxx", "keyword=" + "a".repeat(151))) {
            assertEquals(400, send("GET", api + "?" + invalid, owner, null).statusCode(), invalid);
        }
        assertEquals(401, send("GET", api, null, null).statusCode());
        assertEquals(403, send("GET", key + "&assigned=false", staff, null).statusCode());
        assertEquals(403, send("GET", key + "&employeeId=" + employee.getId(), owner, null).statusCode());
        assertEquals(2, getJson(key + "&role=ADMIN&clientId=0", owner).get("totalElements").asInt());
    }

    @Test
    void tunisianPhonesAreValidatedAndStoredAsEightDigits() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        String admin = login(createUser("teladmin_" + tag, Role.ADMIN, tag, true).getUsername());
        String register = "/api/auth/register", me = "/api/clients/me", employees = "/api/admin/employees";
        String local = "22123456", international = "+216" + local;
        String username = "tc_" + tag;
        var client = new java.util.HashMap<>(Map.of("firstName", "Lina", "lastName", "Test",
                "email", username + "@example.invalid", "phone", international));
        var signup = new java.util.HashMap<>(client);
        signup.put("username", username);
        signup.put("password", TEST_PASSWORD);
        assertEquals(201, send("POST", register, null, signup).statusCode());
        String token = login(username);
        assertEquals(local, getJson(me, token).get("phone").asText());
        signup.put("phone", local);
        assertEquals(409, send("POST", register, null, signup).statusCode());

        var employee = new java.util.HashMap<>(client);
        employee.put("email", "te_" + tag + "@example.invalid");
        var creation = Map.of("profile", employee, "username", "te_" + tag,
                "password", TEST_PASSWORD, "confirmation", TEST_PASSWORD);
        var created = send("POST", employees, admin, creation);
        assertEquals(201, created.statusCode());
        var detail = objectMapper.readTree(created.body());
        long id = detail.get("id").asLong();
        assertEquals(local, detail.get("phone").asText());
        employee.put("phone", local);
        assertEquals(409, send("POST", employees, admin, creation).statusCode());

        for (String invalid : new String[]{"2212345", "221234567", "abcdefgh"}) {
            client.put("phone", invalid);
            signup.put("phone", invalid);
            employee.put("phone", invalid);
            for (var response : java.util.List.of(send("POST", register, null, signup),
                    send("PUT", me, token, client), send("POST", employees, admin, creation),
                    send("PATCH", employees + "/" + id, admin, employee))) {
                assertEquals(400, response.statusCode());
                assertTrue(response.body().contains("Veuillez saisir un numéro de téléphone tunisien valide à 8 chiffres."));
            }
        }

        // Simulate a legacy value on this test's own account only.
        jdbc.update("UPDATE employee_profiles SET phone=? WHERE user_id=?", international, id);
        assertEquals(international, getJson(employees + "/" + id, admin).get("phone").asText());
        for (String valid : new String[]{local, international}) {
            client.put("phone", valid);
            employee.put("phone", valid);
            assertEquals(200, send("PUT", me, token, client).statusCode());
            assertEquals(200, send("PATCH", employees + "/" + id, admin, employee).statusCode());
            assertEquals(local, getJson(me, token).get("phone").asText());
            assertEquals(local, jdbc.queryForObject("SELECT phone FROM employee_profiles WHERE user_id=?", String.class, id));
        }
    }

    @Test
    void authAndProfileValidateRequestsAndPreserveServerOwnedFields() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        String username = "auth_" + tag;
        var signup = new java.util.HashMap<String, Object>();
        signup.put("username", username);
        signup.put("password", TEST_PASSWORD);
        signup.put("firstName", "Client");
        signup.put("lastName", "Test");
        signup.put("email", tag + "@example.invalid");
        signup.put("phone", "22334464");
        signup.put("role", "ADMIN");
        String register = "/api/auth/register";
        assertEquals(400, send("POST", register, null, Map.of()).statusCode());
        var registered = send("POST", register, null, signup);
        assertEquals(201, registered.statusCode());
        var dto = objectMapper.readTree(registered.body());
        assertEquals("CLIENT", dto.get("role").asText());
        assertFalse(dto.has("password"));
        assertEquals(409, send("POST", register, null, signup).statusCode());
        signup.put("username", "other_" + tag);
        assertEquals(409, send("POST", register, null, signup).statusCode());
        assertEquals(401, send("POST", "/api/auth/login", null,
                new LoginRequest(username, UUID.randomUUID().toString())).statusCode());
        String token = login(username);
        assertEquals(401, send("GET", "/api/clients/me", "invalid", null).statusCode());
        assertEquals(400, send("PUT", "/api/clients/me", token, Map.of("email", "invalide")).statusCode());
        assertEquals(400, send("POST", "/api/reclamations", token, Map.of("subject", " ")).statusCode());
        var creation = send("POST", "/api/reclamations", token, Map.of("subject", "Test du DTO",
                "description", "Description du signalement de test", "category", "INTERNET",
                "status", "CLOSED", "priority", "CRITICAL", "reference", "manuel", "clientId", 0));
        assertEquals(201, creation.statusCode());
        JsonNode claim = objectMapper.readTree(creation.body());
        assertEquals("NEW", claim.get("status").asText());
        assertEquals("MEDIUM", claim.get("priority").asText());
        assertEquals(getJson("/api/clients/me", token).get("id"), claim.get("clientId"));
        assertFalse("manuel".equals(claim.get("reference").asText()));
        AppUser account = appUserRepository.findByUsername(username).orElseThrow();
        account.setEnabled(false);
        appUserRepository.saveAndFlush(account);
        assertEquals(403, send("POST", "/api/auth/login", null, new LoginRequest(username, TEST_PASSWORD)).statusCode());
        assertEquals(403, send("GET", "/api/reclamations", token, null).statusCode());
    }

    @Test
    void staffAndClientsObserveTheMethodSecurityMatrix() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        String a = registerOtherClient(tag);
        String b = registerOtherClient(UUID.randomUUID().toString().replace("-", ""));
        String admin = login(createUser("adm_" + tag, Role.ADMIN, tag+"a", true).getUsername());
        AppUser responsible = createUser("emp_" + tag, Role.EMPLOYEE, tag+"e", true);
        String employee = login(responsible.getUsername());
        String other = login(createUser("emp2_" + tag, Role.EMPLOYEE, tag+"b", true).getUsername());
        var profile = Map.of("firstName","Client","lastName","Test","email",tag+"@example.invalid","phone","22334455");
        var request = new ReclamationRequest("Interruption", "Connexion intermittente au domicile", Category.INTERNET);
        for (String token : java.util.List.of(admin, employee, other)) {
            assertEquals(403, send("GET","/api/clients/me",token,null).statusCode());
            assertEquals(403, send("PUT","/api/clients/me",token,profile).statusCode());
            assertEquals(403, send("POST","/api/reclamations",token,request).statusCode());
        }
        long id = createReclamation(a, tag).get("id").asLong();
        assertEquals(200, assign(id,admin,responsible.getId()).status());
        for (String token : java.util.List.of(a,b,employee,other,admin)) {
            assertEquals(200, send("GET","/api/test",token,null).statusCode());
            assertEquals(200, send("GET","/api/test/database",token,null).statusCode());
            boolean visible = token.equals(a) || token.equals(employee) || token.equals(admin);
            assertEquals(visible ? 1 : 0, getJson("/api/reclamations?keyword="+tag.substring(0,12)+"&size=1",token)
                    .get("totalElements").asInt() > 0 ? 1 : 0);
            for (String suffix : java.util.List.of("/notes","/history")) {
                assertEquals(visible ? 200 : 403, send("GET","/api/reclamations/"+id+suffix,token,null).statusCode());
            }
        }
        assertEquals(401, send("POST","/api/auth/login",null,new LoginRequest("unknown_"+tag,TEST_PASSWORD)).statusCode());
        var malformed = HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/auth/register"))
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString("{")).build();
        assertEquals(400, httpClient.send(malformed,HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(0, getJson("/api/reclamations?keyword=O%27Brien%21%25",a).get("totalElements").asInt());
    }

    @Test
    void automaticAnalysisAndHumanReviewRespectAssignments() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "");
        String owner = registerOtherClient(tag);
        AppUser staff = createUser("aiemp_" + tag, Role.EMPLOYEE, tag+"e", true);
        String employee = login(staff.getUsername());
        String admin = login(createUser("aiadm_" + tag, Role.ADMIN, tag+"a", true).getUsername());
        String other = login(createUser("aioth_" + tag, Role.EMPLOYEE, tag+"o", true).getUsername());
        assertEquals("CLIENT",getJson("/api/auth/me",owner).get("role").asText());
        assertEquals("EMPLOYEE",getJson("/api/auth/me",employee).get("role").asText());
        assertEquals("ADMIN",getJson("/api/auth/me",admin).get("role").asText());
        String[][] samples = {
            {"Coupure totale de connexion Internet", "Ma connexion Internet ne fonctionne plus depuis trois jours malgré plusieurs redémarrages du modem.", "INTERNET", "HIGH"},
            {"Montant incorrect sur ma facture", "Ma dernière facture contient des frais supplémentaires que je ne comprends pas.", "FACTURATION", "MEDIUM"},
            {"Impossible de passer des appels", "Ma ligne téléphonique ne fonctionne plus depuis hier.", "TELEPHONE", "HIGH"},
            {"Information sur une offre", "Je souhaite obtenir des informations concernant les nouvelles offres Internet.", "ABONNEMENT", "LOW"}
        };
        for (String[] sample : samples) {
            var creation = send("POST", "/api/reclamations", owner, new ReclamationRequest(sample[0],sample[1],Category.AUTRE));
            assertEquals(201,creation.statusCode());
            long id = objectMapper.readTree(creation.body()).get("id").asLong();
            String base = "/api/reclamations/" + id;
            String path = base + "/ai-analysis";
            assertEquals(200,assign(id,admin,staff.getId()).status());
            JsonNode result = awaitAnalysis(path,employee);
            assertEquals("RULE_BASED",result.get("provider").asText());
            assertEquals("UNAVAILABLE",result.get("errorCode").asText());
            assertEquals(sample[2],result.get("categorySuggestion").asText());
            assertEquals(sample[3],result.get("prioritySuggestion").asText());
            assertEquals("NEUTRAL",result.get("sentiment").asText());
            assertFalse(result.get("keywords").isEmpty());
            assertFalse(result.get("summary").isNull());
            assertTrue(result.get("suggestions").size() >= 1 && result.get("suggestions").size() <= 3);
            assertFalse(result.get("generatedAt").isNull());
            long version = result.get("id").asLong();
            var feedback = Map.of("analysisId",version,"suggestionIndex",0,"useful",true);
            String endpoint = path + "/feedback";
            assertEquals(401,send("POST",endpoint,null,feedback).statusCode());
            for (String token : java.util.List.of(owner,other))
                assertEquals(403,send("POST",endpoint,token,feedback).statusCode());
            assertEquals(400,send("POST",endpoint,employee,Map.of("analysisId",version,"suggestionIndex",3,"useful",true)).statusCode());
            assertEquals(400,send("POST",endpoint,employee,Map.of("analysisId",version,"suggestionIndex",0,"action","ADAPT")).statusCode());
            if (result.get("suggestions").size()<3) {
                assertEquals(409,send("POST",endpoint,employee,Map.of("analysisId",version,"suggestionIndex",2,"useful",true)).statusCode());
            }
            assertEquals(200,send("POST",endpoint,employee,feedback).statusCode());
            for (String action : java.util.List.of("USE","IGNORE","ADAPT")) {
                var payload = new java.util.HashMap<String,Object>(feedback);
                payload.put("action",action);
                if (action.equals("ADAPT")) payload.put("adaptedText","Examiner le dossier avec le client.");
                assertEquals(200,send("POST",endpoint,employee,payload).statusCode());
                var votes = getJson(path,admin).get("feedback");
                assertEquals(1,votes.size());
                assertEquals(staff.getId().longValue(),votes.get(0).get("authorId").asLong());
                assertEquals(action,votes.get(0).get("action").asText());
                assertTrue(votes.get(0).get("useful").asBoolean());
                assertFalse(votes.get(0).get("updatedAt").isNull());
            }
            assertEquals(0,getJson(base+"/notes",admin).size());
            var stored = reclamationRepository.findById(id).orElseThrow();
            assertEquals(staff.getId(),stored.getAssignedEmployee().getId());
            assertEquals(Category.AUTRE,stored.getCategory());
            assertEquals("MEDIUM",stored.getPriority().name());
            assertEquals(ReclamationStatus.NEW,stored.getStatus());
            var review = Map.of("analysisId", result.get("id").asLong(), "category", "TELEPHONE", "priority", "LOW");
            for (String denied : java.util.List.of(owner,other)) {
                assertEquals(403,send("GET",path,denied,null).statusCode());
                assertEquals(403,send("POST",path,denied,null).statusCode());
                assertEquals(403,send("PATCH",path+"/accept",denied,review).statusCode());
            }
            assertEquals(401,send("GET",path,null,null).statusCode());
            assertEquals(409,send("POST",path,admin,null).statusCode());
            assertEquals(409,send("PATCH",path+"/accept",admin,Map.of("analysisId",Long.MAX_VALUE)).statusCode());
            boolean correction = sample[2].equals("INTERNET");
            var accepted = send("PATCH",path+"/accept",correction ? employee : admin,
                    correction ? review : Map.of("analysisId",result.get("id").asLong()));
            assertEquals(200,accepted.statusCode());
            assertEquals(409,send("PATCH",path+"/accept",admin,review).statusCode());
            var updated = reclamationRepository.findById(id).orElseThrow();
            assertEquals(correction ? "TELEPHONE" : sample[2],updated.getCategory().name());
            assertEquals(correction ? "LOW" : sample[3],updated.getPriority().name());
            assertEquals(staff.getId(),updated.getAssignedEmployee().getId());
            assertEquals(ReclamationStatus.NEW,updated.getStatus());
            var internal = getJson(base+"/history",admin);
            var event = internal.get(internal.size()-1);
            assertEquals("AI_REVIEWED",event.get("eventType").asText());
            assertEquals("AUTRE/MEDIUM",event.get("oldValue").asText());
            assertEquals(updated.getCategory()+"/"+updated.getPriority(),event.get("newValue").asText());
            assertEquals(1,getJson(base+"/history",owner).size());
            if (correction) {
                // Vieillir uniquement la fixture de ce test afin de franchir le délai de relance.
                jdbc.update("UPDATE ai_analyses SET created_at = DATE_SUB(created_at, INTERVAL 2 MINUTE) WHERE id = ?",
                        result.get("id").asLong());
                var retry = send("POST",path,employee,null);
                assertEquals(202,retry.statusCode());
                assertTrue(objectMapper.readTree(retry.body()).get("id").asLong() > result.get("id").asLong());
                awaitAnalysis(path,admin);
                assertEquals(404,send("GET","/api/reclamations/"+Long.MAX_VALUE+"/ai-analysis",admin,null).statusCode());
                assertEquals(401,send("GET",path,"jeton-fictif-invalide",null).statusCode());
                assertEquals(409,send("POST",endpoint,employee,feedback).statusCode());
                assertEquals(1,getJson(path+"?analysisId="+version,admin).get("feedback").size());
                assertEquals(403,send("GET",path+"?analysisId="+version,other,null).statusCode());
            }
        }
    }

    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    private tn.pfa.smart_reclamation.ai.AiEngine aiEngine;

    @Test
    void creationReturnsWhileTheProviderIsWaiting() throws Exception {
        var entered=new java.util.concurrent.CountDownLatch(1);
        var release=new java.util.concurrent.CountDownLatch(1);
        org.mockito.Mockito.doAnswer(call -> {
            entered.countDown();
            if (!release.await(15,java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Délai du test");
            throw new tn.pfa.smart_reclamation.ai.AiFailure(tn.pfa.smart_reclamation.ai.AiFailure.Code.TIMEOUT);
        }).when(aiEngine).analyze(org.mockito.ArgumentMatchers.argThat(input ->
                input!=null && input.subject().equals("modem fibre adsl")));
        String tag=UUID.randomUUID().toString().replace("-","");
        String owner=registerOtherClient(tag);
        String admin=login(createUser("slow_"+tag,Role.ADMIN,tag+"a",true).getUsername());
        String path;
        try {
            var result=send("POST","/api/reclamations",owner,new ReclamationRequest(
                    "Modem fibre ADSL","Ma connexion Internet ne fonctionne plus.",Category.INTERNET));
            assertEquals(201,result.statusCode());
            path="/api/reclamations/"+objectMapper.readTree(result.body()).get("id").asLong()+"/ai-analysis";
            assertTrue(entered.await(10,java.util.concurrent.TimeUnit.SECONDS));
            var running=getJson(path,admin);
            assertEquals("RUNNING",running.get("state").asText());
            var retry=send("POST",path,admin,null);
            assertEquals(202,retry.statusCode());
            assertEquals(running.get("id"),objectMapper.readTree(retry.body()).get("id"));
        } finally {
            release.countDown();
        }
        long deadline=System.nanoTime()+Duration.ofSeconds(10).toNanos();
        JsonNode row;
        do {
            row=getJson(path,admin);
            if ("FAILED".equals(row.get("state").asText())) break;
            Thread.sleep(50);
        } while (System.nanoTime()<deadline);
        assertEquals("FAILED",row.get("state").asText());
        assertEquals("TIMEOUT",row.get("errorCode").asText());
        assertEquals(409,send("PATCH",path+"/accept",admin,Map.of("analysisId",row.get("id").asLong())).statusCode());
    }

    @Test
    void measureConcurrentClaimCreationAndQueueCompletion() throws Exception {
        String tag=UUID.randomUUID().toString().replace("-","");
        String owner=registerOtherClient(tag);
        String admin=login(createUser("perf_"+tag,Role.ADMIN,tag+"a",true).getUsername());
        var lines=new java.util.ArrayList<String>();
        lines.add("concurrency,claimId,creationMs,analysisMs,source");
        record Timing(long id,double creationMs) {}
        try (var pool=java.util.concurrent.Executors.newFixedThreadPool(3)) {
            for (int concurrency : new int[]{1,2,3}) {
                var gate=new java.util.concurrent.CountDownLatch(1);
                var futures=new java.util.ArrayList<java.util.concurrent.Future<Timing>>();
                for (int i=0;i<concurrency;i++) {
                    futures.add(pool.submit(() -> {
                        gate.await();
                        long start=System.nanoTime();
                        var response=send("POST","/api/reclamations",owner,new ReclamationRequest(
                                "Coupure Internet de test","Ma connexion ne fonctionne plus depuis hier.",Category.INTERNET));
                        double ms=(System.nanoTime()-start)/1e6;
                        assertEquals(201,response.statusCode());
                        return new Timing(objectMapper.readTree(response.body()).get("id").asLong(),ms);
                    }));
                }
                gate.countDown();
                for (var future : futures) {
                    var timing=future.get(30,java.util.concurrent.TimeUnit.SECONDS);
                    var result=awaitAnalysis("/api/reclamations/"+timing.id()+"/ai-analysis",admin);
                    assertEquals("RULE_BASED",result.get("provider").asText());
                    assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM ai_analyses WHERE reclamation_id=?",
                            Integer.class,timing.id()));
                    lines.add(concurrency+","+timing.id()+","+timing.creationMs()+","+result.get("durationMs").asLong()+",RULE_BASED");
                }
            }
        }
        java.nio.file.Files.write(java.nio.file.Path.of("target","evaluation-http.csv"),lines);
    }

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private JsonNode awaitAnalysis(String path, String token) throws Exception {
        long until = System.nanoTime() + Duration.ofSeconds(45).toNanos();
        do {
            JsonNode result = getJson(path,token);
            if ("COMPLETED".equals(result.get("state").asText())) return result;
            assertFalse("FAILED".equals(result.get("state").asText()));
            Thread.sleep(100);
        } while (System.nanoTime() < until);
        throw new AssertionError("Analyse locale toujours en attente");
    }

    private void verifyLegacyOrder(Long id, AppUser actor, String adminToken) throws Exception {
        var timestamp = java.time.LocalDateTime.of(2001, 1, 1, 0, 0);
        var rows = new java.util.ArrayList<ReclamationHistory>();
        for (String description : java.util.List.of("Affectation à Alice (id 12)", "Réaffectation de Alice (id 12) vers Bob (id 34)")) {
            var row = new ReclamationHistory();
            row.setReclamation(reclamationRepository.getReferenceById(id));
            row.setChangedBy(actor);
            row.setChangedAt(timestamp);
            row.setOldStatus(ReclamationStatus.NEW);
            row.setNewStatus(ReclamationStatus.NEW);
            row.setComment(description);
            rows.add(historyRepository.saveAndFlush(row));
        }
        var events = getJson("/api/reclamations/" + id + "/history", adminToken);
        assertEquals(rows.get(0).getId().longValue(), events.get(0).get("id").asLong());
        assertEquals(rows.get(1).getId().longValue(), events.get(1).get("id").asLong());
        assertEquals("12", events.get(1).get("oldValue").asText());
        assertEquals("34", events.get(1).get("newValue").asText());
    }

    private String registerOtherClient(String tag) throws Exception {
        RegisterRequest other = new RegisterRequest("other_" + tag.substring(0, 16), TEST_PASSWORD,
                "Autre", "Client", "other-" + tag + "@example.invalid", "22334462", "Test isolé");
        assertEquals(201, send("POST", "/api/auth/register", null, other).statusCode());
        return login(other.username());
    }

    private JsonNode getJson(String path, String token) throws Exception {
        var response = send("GET", path, token, null);
        assertEquals(200, response.statusCode());
        return objectMapper.readTree(response.body());
    }

    private AppUser createUser(String username, Role role, String emailSuffix, boolean enabled) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(TEST_PASSWORD));
        user.setFullName("Task 12 " + role + " " + emailSuffix);
        user.setEmail("task12-" + emailSuffix + "@example.invalid");
        user.setRole(role);
        user.setEnabled(enabled);
        return appUserRepository.saveAndFlush(user);
    }

    private String login(String username) throws Exception {
        HttpResponse<String> response = send(
                "POST", "/api/auth/login", null, new LoginRequest(username, TEST_PASSWORD));
        assertEquals(200, response.statusCode());
        AuthResponse auth = objectMapper.readValue(response.body(), AuthResponse.class);
        assertNotNull(auth.token());
        return auth.token();
    }

    private JsonNode createReclamation(String token, String subject) throws Exception {
        HttpResponse<String> response = send("POST", "/api/reclamations", token, new ReclamationRequest(
                subject, "Description dédiée au test d'affectation.", Category.INTERNET));
        assertEquals(201, response.statusCode());
        return objectMapper.readTree(response.body());
    }

    private ApiResult assign(Long reclamationId, String token, Long employeeId) throws Exception {
        HttpResponse<String> response = send("PATCH", "/api/reclamations/" + reclamationId + "/assignment",
                token, Map.of("employeeId", employeeId));
        JsonNode body = response.body().isBlank() ? objectMapper.createObjectNode()
                : objectMapper.readTree(response.body());
        return new ApiResult(response.statusCode(), body);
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

    private record ApiResult(int status, JsonNode body) {
    }
}

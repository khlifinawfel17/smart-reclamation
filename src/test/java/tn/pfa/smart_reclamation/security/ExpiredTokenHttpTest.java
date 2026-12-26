package tn.pfa.smart_reclamation.security;

import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.enums.Role;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "app.jwt.expiration-ms=1")
class ExpiredTokenHttpTest {
    @Autowired private JwtService jwt;
    @LocalServerPort private int port;

    @Test
    void expiredServerIssuedTokenReturns401() throws Exception {
        var user = new AppUser();
        user.setUsername("expired-test");
        user.setRole(Role.CLIENT);
        String token = jwt.generateToken(user);
        Thread.sleep(20);
        for (String path : java.util.List.of("/api/reclamations","/api/admin/reports/pdf?type=IA","/api/admin/reports/excel?type=IA")) {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(401, response.statusCode());
        assertTrue(response.body().contains("expiré"));
        }
    }
}

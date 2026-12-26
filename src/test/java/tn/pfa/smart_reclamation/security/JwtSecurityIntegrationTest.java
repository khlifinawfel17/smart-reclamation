package tn.pfa.smart_reclamation.security;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.repository.AppUserRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.cors.origin=http://localhost:5173")
class JwtSecurityIntegrationTest {
    @Autowired private WebApplicationContext context;
    @Autowired private AppUserRepository users;
    @Autowired private DatabaseUserDetailsService details;
    @Autowired private PasswordEncoder bcrypt;
    @Autowired private JwtService jwt;
    private MockMvc api;

    @BeforeEach
    void configureApi() {
        api = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private AppUser createEmployee() {
        String tag = UUID.randomUUID().toString();
        var user = new AppUser();
        user.setUsername("jwt_" + tag);
        user.setPassword(bcrypt.encode(UUID.randomUUID().toString()));
        user.setEmail(tag + "@example.invalid");
        user.setFullName("Compte de validation JWT");
        user.setRole(Role.EMPLOYEE);
        return users.saveAndFlush(user);
    }

    @Test
    void currentRoleAndAccountStateTakeEffectWithTheSameToken() throws Exception {
        var user = createEmployee();
        String bearer = "Bearer " + jwt.generateToken(user);
        String route = "/api/reclamations/assigned-to-me";
        var result = api.perform(get(route).header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn();
        assertNull(result.getRequest().getSession(false));
        user.setRole(Role.ADMIN);
        users.saveAndFlush(user);
        assertEquals("ROLE_ADMIN", details.loadUserByUsername(user.getUsername())
                .getAuthorities().iterator().next().getAuthority());
        api.perform(get(route).header("Authorization", bearer)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        api.perform(get("/api/reclamations?assigned=false").header("Authorization", bearer))
                .andExpect(status().isOk());
        user.setEnabled(false);
        users.saveAndFlush(user);
        api.perform(get("/api/test").header("Authorization", bearer)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        api.perform(get("/api/test")).andExpect(status().isUnauthorized());
    }

    @Test
    void untrustedIssuerAndUnknownAccountReturnJson401() throws Exception {
        var unknown = new AppUser();
        unknown.setId(Long.MAX_VALUE);
        unknown.setUsername("absent_" + UUID.randomUUID());
        unknown.setRole(Role.CLIENT);
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        var otherIssuer = new JwtService(Base64.getEncoder().encodeToString(key), 60000);
        for (String header : new String[]{"Bearer " + otherIssuer.generateToken(createEmployee()),
                "Bearer " + jwt.generateToken(unknown), "Bearer malformed", "Basic invalid"}) {
            api.perform(get("/api/test/database").header("Authorization", header))
                    .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"))
                    .andExpect(jsonPath("$.status").value(401)).andExpect(jsonPath("$.path").value("/api/test/database"))
                    .andExpect(jsonPath("$.trace").doesNotExist());
        }
    }

    @Test
    void tokenOfRemovedTestAccountIsNoLongerAccepted() throws Exception {
        var fixture = createEmployee();
        String token = "Bearer " + jwt.generateToken(fixture);
        api.perform(get("/api/test").header("Authorization", token)).andExpect(status().isOk());
        users.deleteById(fixture.getId());
        api.perform(get("/api/test").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void readinessDisclosesNoDetails() throws Exception {
        api.perform(get("/healthz")).andExpect(status().isOk()).andExpect(content().string(""));
        api.perform(get("/api/test/database")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicRoutesAreMethodSpecificAndCorsRequiresTheConfiguredOrigin() throws Exception {
        for (String path : new String[]{"/api/auth/login", "/api/auth/register"}) {
            api.perform(post(path).contentType("application/json").content("{}")).andExpect(status().isBadRequest());
            api.perform(get(path)).andExpect(status().isUnauthorized());
        }
        api.perform(options("/api/reclamations").header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET").header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
        api.perform(options("/api/reclamations").header("Origin", "https://other.example")
                .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }
}

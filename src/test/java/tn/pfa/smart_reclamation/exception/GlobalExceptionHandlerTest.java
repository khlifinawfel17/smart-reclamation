package tn.pfa.smart_reclamation.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class GlobalExceptionHandlerTest {

    @Test
    void unexpectedExceptionReturnsGeneric500WithoutLeakingDetails() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test/error");

        var response = handler.handleUnexpected(new RuntimeException("synthetic sensitive detail"), request);

        assertEquals(500, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("Une erreur interne est survenue", response.getBody().message());
        assertEquals("/api/test/error", response.getBody().path());

        for (var component : ApiErrorResponse.class.getRecordComponents()) {
            assertFalse(component.getName().equals("trace"));
            assertFalse(component.getName().equals("stackTrace"));
            assertFalse(component.getName().equals("exception"));
        }
    }

    @Test
    void unexpectedExceptionIsMappedToSanitizedHttp500() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        var result = mvc.perform(get("/api/test/forced-error")).andReturn();
        String json = result.getResponse().getContentAsString();

        assertEquals(500, result.getResponse().getStatus());
        assertTrue(json.contains("\"status\":500"));
        assertTrue(json.contains("\"message\":\"Une erreur interne est survenue\""));
        assertTrue(json.contains("\"path\":\"/api/test/forced-error\""));
        assertFalse(json.contains("synthetic internal detail"));
        assertFalse(json.contains("stackTrace"));
    }

    @RestController
    static class ThrowingController {
        @GetMapping("/api/test/forced-error")
        String fail() {
            throw new IllegalStateException("synthetic internal detail");
        }
    }
}

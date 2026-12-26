package tn.pfa.smart_reclamation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import tn.pfa.smart_reclamation.repository.ReclamationRepository;

class ReclamationReferenceGeneratorTest {

    @Test
    void retriesWhenGeneratedReferenceAlreadyExists() {
        AtomicInteger calls = new AtomicInteger();
        ReclamationReferenceGenerator generator = new ReclamationReferenceGenerator(repository(() ->
                calls.getAndIncrement() == 0));

        String reference = generator.generate();

        assertTrue(reference.matches("REC-\\d{4}-[A-HJ-NP-Z2-9]{16}"));
        assertEquals(2, calls.get());
    }

    @Test
    void stopsAfterTenOccupiedReferences() {
        AtomicInteger calls = new AtomicInteger();
        ReclamationReferenceGenerator generator = new ReclamationReferenceGenerator(repository(() -> {
            calls.incrementAndGet();
            return true;
        }));

        assertThrows(IllegalStateException.class, generator::generate);
        assertEquals(10, calls.get());
    }

    private ReclamationRepository repository(ExistsAnswer answer) {
        return (ReclamationRepository) Proxy.newProxyInstance(
                ReclamationRepository.class.getClassLoader(),
                new Class<?>[]{ReclamationRepository.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("existsByReference")) {
                        return answer.exists();
                    }
                    if (method.getReturnType() == boolean.class) {
                        return false;
                    }
                    return null;
                });
    }

    @FunctionalInterface
    private interface ExistsAnswer {
        boolean exists();
    }
}

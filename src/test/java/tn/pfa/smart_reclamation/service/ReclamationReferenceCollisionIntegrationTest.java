package tn.pfa.smart_reclamation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import tn.pfa.smart_reclamation.dto.reclamation.ReclamationRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationResponse;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Client;
import tn.pfa.smart_reclamation.entity.Reclamation;
import tn.pfa.smart_reclamation.enums.Category;
import tn.pfa.smart_reclamation.enums.Priority;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.repository.AppUserRepository;
import tn.pfa.smart_reclamation.repository.ClientRepository;
import tn.pfa.smart_reclamation.repository.ReclamationHistoryRepository;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class ReclamationReferenceCollisionIntegrationTest {

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private ReclamationRepository reclamationRepository;

    @Autowired
    private ReclamationHistoryRepository historyRepository;

    @Autowired
    private ClientService clientService;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void retriesWhenAnotherTransactionTakesReferenceAfterAvailabilityCheck() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        Client client = new Client();
        client.setFirstName("Test collision");
        client.setLastName("Client");
        client.setPhone("22334455");
        client.setEmail("collision-" + unique + "@example.invalid");
        Client savedClient = clientRepository.saveAndFlush(client);

        AppUser user = new AppUser();
        user.setUsername("collision_" + unique.substring(0, 20));
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setFullName("Test collision Client");
        user.setEmail(client.getEmail());
        user.setRole(Role.CLIENT);
        user.setEnabled(true);
        user.setClient(savedClient);
        AppUser savedUser = appUserRepository.saveAndFlush(user);

        TransactionTemplate competitorTransaction = new TransactionTemplate(transactionManager);
        competitorTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        AtomicBoolean firstCall = new AtomicBoolean(true);
        AtomicReference<String> collisionReference = new AtomicReference<>();
        ReclamationReferenceGenerator racingGenerator = new ReclamationReferenceGenerator(reclamationRepository) {
            @Override
            public String generate() {
                if (firstCall.compareAndSet(true, false)) {
                    // super.generate() confirms the value is free. A separate transaction then
                    // inserts it before the service transaction attempts its own insert.
                    String reference = super.generate();
                    competitorTransaction.execute(status ->
                            reclamationRepository.saveAndFlush(reclamation(reference, savedClient)));
                    collisionReference.set(reference);
                    return reference;
                }
                return super.generate();
            }
        };

        ReclamationService service = new ReclamationService(
                clientService,
                reclamationRepository,
                historyRepository,
                racingGenerator,
                transactionManager, event -> {});
        ReclamationRequest request = new ReclamationRequest(
                "Test de collision de référence",
                "Une insertion concurrente prend la référence juste avant l'enregistrement.",
                Category.INTERNET);

        ReclamationResponse response = service.createReclamation(savedUser.getUsername(), request);

        assertNotNull(collisionReference.get());
        assertNotEquals(collisionReference.get(), response.reference());
        assertTrue(reclamationRepository.existsByReference(collisionReference.get()));
        Reclamation created = reclamationRepository.findByReference(response.reference()).orElseThrow();
        var history = historyRepository.findByReclamationIdOrderByChangedAtAsc(created.getId());
        assertEquals(ReclamationStatus.NEW, response.status());
        assertEquals(Priority.MEDIUM, response.priority());
        assertEquals(1, history.size());
        assertTrue(history.getFirst().isCommentVisibleToClient());

        var failingHistory = org.mockito.Mockito.mock(ReclamationHistoryRepository.class);
        org.mockito.Mockito.when(failingHistory.save(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new IllegalStateException("Échec simulé de l’historique"));
        var generator = org.mockito.Mockito.mock(ReclamationReferenceGenerator.class);
        String rollbackReference = "REC-2026-" + unique.substring(0, 16);
        org.mockito.Mockito.when(generator.generate()).thenReturn(rollbackReference);
        var failingService = new ReclamationService(clientService, reclamationRepository, failingHistory,
                generator, transactionManager, event -> {});
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> failingService.createReclamation(savedUser.getUsername(), request));
        org.junit.jupiter.api.Assertions.assertFalse(reclamationRepository.existsByReference(rollbackReference));
    }

    private Reclamation reclamation(String reference, Client client) {
        Reclamation reclamation = new Reclamation();
        reclamation.setReference(reference);
        reclamation.setSubject("Concurrent collision fixture");
        reclamation.setDescription("Donnée de test isolée pour une collision concurrente.");
        reclamation.setCategory(Category.INTERNET);
        reclamation.setPriority(Priority.MEDIUM);
        reclamation.setStatus(ReclamationStatus.NEW);
        reclamation.setClient(client);
        return reclamation;
    }
}

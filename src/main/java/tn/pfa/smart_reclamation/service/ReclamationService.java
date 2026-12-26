package tn.pfa.smart_reclamation.service;

import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import tn.pfa.smart_reclamation.security.RolePolicy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicReference;
import org.springframework.context.ApplicationEventPublisher;
import tn.pfa.smart_reclamation.ai.ClaimCreated;

import tn.pfa.smart_reclamation.dto.reclamation.ReclamationRequest;
import tn.pfa.smart_reclamation.dto.reclamation.ReclamationResponse;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Client;
import tn.pfa.smart_reclamation.entity.Reclamation;
import tn.pfa.smart_reclamation.entity.ReclamationHistory;
import tn.pfa.smart_reclamation.enums.EventType;
import tn.pfa.smart_reclamation.enums.Priority;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;
import tn.pfa.smart_reclamation.exception.BusinessException;
import tn.pfa.smart_reclamation.repository.ReclamationHistoryRepository;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;

@Service
public class ReclamationService {

    private final ClientService clientService;
    private final ReclamationRepository reclamationRepository;
    private final ReclamationHistoryRepository historyRepository;
    private final ReclamationReferenceGenerator referenceGenerator;
    private final TransactionTemplate transactionTemplate;
    private final ApplicationEventPublisher events;

    public ReclamationService(ClientService clientService,
                              ReclamationRepository reclamationRepository,
                              ReclamationHistoryRepository historyRepository,
                              ReclamationReferenceGenerator referenceGenerator,
                              PlatformTransactionManager transactionManager, ApplicationEventPublisher events) {
        this.events = events;
        this.clientService = clientService;
        this.reclamationRepository = reclamationRepository;
        this.historyRepository = historyRepository;
        this.referenceGenerator = referenceGenerator;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // Une seule transaction : si l'historique ne peut pas etre enregistre, la reclamation est annulee aussi.
    // Le username vient d'un token verifie, jamais d'un parametre du frontend.
    @PreAuthorize(RolePolicy.CLIENT)
    public ReclamationResponse createReclamation(String username, ReclamationRequest request) {
        // Chaque essai possède sa propre transaction : une collision sur la contrainte unique
        // ne laisse pas la transaction suivante marquée pour rollback.
        for (int attempt = 0; attempt < 10; attempt++) {
            AtomicReference<String> attemptedReference = new AtomicReference<>();
            try {
                return transactionTemplate.execute(status ->
                        createReclamationInTransaction(username, request, attemptedReference));
            } catch (DataIntegrityViolationException exception) {
                String reference = attemptedReference.get();
                // Ne réessayer que si la référence est effectivement déjà prise; les autres
                // erreurs d'intégrité (client, historique, etc.) restent visibles.
                if (reference == null || !reclamationRepository.existsByReference(reference)) {
                    throw exception;
                }
            }
        }
        throw new BusinessException("Impossible de générer une référence unique. Veuillez réessayer.");
    }

    private ReclamationResponse createReclamationInTransaction(
            String username, ReclamationRequest request, AtomicReference<String> attemptedReference) {
        // Refuse un compte inconnu, desactive, ou sans Client (ADMIN / EMPLOYEE)
        AppUser user = clientService.loadClientAccount(username);
        Client client = user.getClient();

        Reclamation reclamation = new Reclamation();
        String reference = referenceGenerator.generate();
        attemptedReference.set(reference);
        reclamation.setReference(reference);
        reclamation.setSubject(request.subject().trim());
        reclamation.setDescription(request.description().trim());
        reclamation.setCategory(request.category());
        // Valeurs imposees par le serveur : le client ne les choisit jamais
        reclamation.setStatus(ReclamationStatus.NEW);
        reclamation.setPriority(Priority.MEDIUM);
        reclamation.setClient(client);
        // assignedEmployee reste null : aucun employe n'est encore affecte
        Reclamation saved = reclamationRepository.save(reclamation);

        // Premiere ligne de l'historique : visible par le client
        ReclamationHistory history = new ReclamationHistory();
        history.setReclamation(saved);
        history.setEventType(EventType.CREATED);
        history.setOldStatus(null);
        history.setNewStatus(ReclamationStatus.NEW);
        history.setComment("Réclamation créée par le client");
        history.setCommentVisibleToClient(true);
        history.setChangedBy(user);
        historyRepository.save(history);

        events.publishEvent(new ClaimCreated(saved.getId()));
        return ReclamationResponse.from(saved, false);
    }
}

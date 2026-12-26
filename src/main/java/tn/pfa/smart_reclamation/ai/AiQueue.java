package tn.pfa.smart_reclamation.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AiQueue {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AiQueue.class);
    private final AiService service;
    public AiQueue(AiService service) { this.service = service; }

    @TransactionalEventListener
    public void afterCommit(ClaimCreated event) {
        try {
            service.scheduleNewClaim(event.id());
        } catch (RuntimeException e) {
            // La création est déjà validée. Une relance manuelle reste possible.
            LOG.error("Création de la tâche IA impossible : {}", e.getClass().getSimpleName());
        }
    }
}

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.ai.poll", havingValue="true", matchIfMissing=true)
class AiPolling {
    private final AiWorker worker;
    AiPolling(AiWorker worker) { this.worker = worker; }

    @Scheduled(fixedDelayString="${app.ai.poll-delay-ms:1000}")
    void poll() { worker.processOne(); }
}

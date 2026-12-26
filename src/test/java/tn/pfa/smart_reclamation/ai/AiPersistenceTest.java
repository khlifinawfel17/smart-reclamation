package tn.pfa.smart_reclamation.ai;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;
import tn.pfa.smart_reclamation.entity.*;
import tn.pfa.smart_reclamation.enums.*;
import tn.pfa.smart_reclamation.repository.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"app.ai.enabled=false","app.ai.fallback=true","app.ai.poll=false"})
class AiPersistenceTest {
    @Autowired TransactionTemplate tx;
    @Autowired ClientRepository clients;
    @Autowired ReclamationRepository claims;
    @Autowired AiAnalysisRepository analyses;
    @Autowired AiJobs jobs;
    @Autowired AiWorker worker;

    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean AiEngine engine;

    @org.junit.jupiter.api.BeforeEach void finishEarlierWorkInTheDedicatedTestQueue() {
        long deadline=System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos();
        while (worker.processOne()) assertTrue(System.nanoTime()<deadline,"File de test occupée");
        org.mockito.Mockito.clearInvocations(engine);
    }

    @Test void expiredLeaseAndInterruptedProviderReleaseTheJob() {
        long id = enqueueFixture();
        var first = jobs.acquire();
        assertEquals(id,first.id());
        tx.executeWithoutResult(status -> analyses.findForUpdate(id).orElseThrow()
                .setStartedAt(java.time.LocalDateTime.now().minusMinutes(6)));
        var second = jobs.acquire();
        assertEquals(id,second.id());
        assertNotEquals(first.lease(),second.lease());
        jobs.finish(first,null,"INTERRUPTED",1);
        assertEquals(AnalysisState.RUNNING,analyses.findById(id).orElseThrow().getState());
        jobs.finish(second,null,"INTERRUPTED",2);
        var row = analyses.findById(id).orElseThrow();
        assertEquals(AnalysisState.FAILED,row.getState());
        assertNull(row.getLeaseToken());
        assertEquals("INTERRUPTED",row.getErrorCode());
        assertTrue(claims.existsById(row.getReclamation().getId()));
    }

    @Test void providerRunsOutsideTheCallersTransaction() {
        long id = enqueueFixture();
        org.mockito.Mockito.doAnswer(call -> {
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
            throw new AiFailure(AiFailure.Code.TIMEOUT);
        }).when(engine).analyze(org.mockito.ArgumentMatchers.any());
        tx.executeWithoutResult(status -> assertTrue(worker.processOne()));
        var row = analyses.findById(id).orElseThrow();
        assertEquals(AnalysisState.FAILED,row.getState());
        assertEquals("TIMEOUT",row.getErrorCode());
        assertNull(row.getLeaseToken());
        assertTrue(claims.existsById(row.getReclamation().getId()));
    }

    @Test void twoWorkersReserveDistinctAnalyses() throws Exception {
        long first=enqueueFixture(), second=enqueueFixture();
        var firstInProvider=new java.util.concurrent.CountDownLatch(1);
        var simultaneous=new java.util.concurrent.CyclicBarrier(2);
        org.mockito.Mockito.doAnswer(call -> {
            firstInProvider.countDown();
            simultaneous.await(10,java.util.concurrent.TimeUnit.SECONDS);
            return call.callRealMethod();
        }).when(engine).analyze(org.mockito.ArgumentMatchers.any());
        try (var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var a=pool.submit(worker::processOne);
            assertTrue(firstInProvider.await(5,java.util.concurrent.TimeUnit.SECONDS));
            var b=pool.submit(worker::processOne);
            assertTrue(a.get(15,java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(b.get(15,java.util.concurrent.TimeUnit.SECONDS));
        }
        for (long id : new long[]{first,second}) {
            var row=analyses.findById(id).orElseThrow();
            assertEquals(AnalysisState.COMPLETED,row.getState());
            assertEquals("RULE_BASED",row.getProvider());
            assertNull(row.getLeaseToken());
        }
        org.mockito.Mockito.verify(engine,org.mockito.Mockito.times(2)).analyze(org.mockito.ArgumentMatchers.any());
    }

    private long enqueueFixture() {
        return tx.execute(status -> {
            String tag = UUID.randomUUID().toString();
            var client = new Client();
            client.setFirstName("Test"); client.setLastName("IA"); client.setPhone("22334455");
            client.setEmail(tag+"@example.invalid");
            var claim = new Reclamation();
            claim.setClient(clients.save(client)); claim.setReference("REC-TEST-"+tag.substring(0,16));
            claim.setSubject("Impossible de passer des appels"); claim.setDescription("Ma ligne téléphonique ne fonctionne plus depuis hier.");
            claim.setCategory(Category.AUTRE); claim.setPriority(Priority.MEDIUM); claim.setStatus(ReclamationStatus.NEW);
            return jobs.enqueue(claims.save(claim)).getId();
        });
    }

    @Test void rulesResultPersistsSeparatelyFromBusinessValues() {
        long id = enqueueFixture();
        while (analyses.findById(id).orElseThrow().getState()==AnalysisState.PENDING) assertTrue(worker.processOne());
        var result = analyses.findById(id).orElseThrow();
        assertEquals(AnalysisState.COMPLETED,result.getState());
        assertEquals("RULE_BASED",result.getProvider());
        assertEquals(Category.TELEPHONE,result.getCategorySuggestion());
        assertEquals(Priority.HIGH,result.getPrioritySuggestion());
        assertNotNull(result.getDurationMs());
        assertEquals(Sentiment.NEUTRAL,result.getSentiment());
        assertTrue(result.getSummary().contains("depuis hier"));
        assertTrue(result.getKeywords().contains("ligne"));
        assertEquals(Category.AUTRE,claims.findById(result.getReclamation().getId()).orElseThrow().getCategory());
        var legacy = new AiAnalysis();
        legacy.setReclamation(result.getReclamation());
        legacy.setState(AnalysisState.LEGACY);
        legacy.setProvider("ARCHIVE");
        legacy.setModel("ARCHIVE");
        var dto = tn.pfa.smart_reclamation.dto.ai.AiAnalysisResponse.from(analyses.saveAndFlush(legacy));
        assertNull(dto.summary());
        assertNull(dto.sentiment());
        assertTrue(dto.keywords().isEmpty());
    }
}

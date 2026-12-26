package tn.pfa.smart_reclamation.ai;

import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class AiWorker {
    private final AiEngine engine;
    private final AiJobs jobs;
    public AiWorker(AiEngine engine, AiJobs jobs) { this.engine = engine; this.jobs = jobs; }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public boolean processOne() {
        var work = jobs.acquire();
        if (work == null) return false;
        long start = System.nanoTime();
        AiEngine.Result result = null;
        String error = null;
        try {
            result = engine.analyze(work.input());
        } catch (AiFailure failure) {
            error = failure.code().name();
        } catch (RuntimeException failure) {
            error = "ANALYSIS_ERROR";
        }
        jobs.finish(work, result, error, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        return true;
    }
}

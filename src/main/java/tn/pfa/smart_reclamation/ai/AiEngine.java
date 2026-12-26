package tn.pfa.smart_reclamation.ai;

import org.springframework.stereotype.Service;

@Service
public class AiEngine {
    public record Result(String source, String model, Suggestion suggestion, String errorCode) {}
    private final AiConfig config;
    private final OllamaAiProvider ollama;
    private final RuleBasedAiProvider rules;
    public AiEngine(AiConfig config, OllamaAiProvider ollama, RuleBasedAiProvider rules) {
        this.config = config; this.ollama = ollama; this.rules = rules;
    }
    public Result analyze(AnalysisInput input) {
        String error = null;
        if (config.enabled() && config.provider() == AiConfig.Provider.OLLAMA) {
            try {
                return new Result("LLM",config.model(),ollama.analyze(input),null);
            } catch (AiFailure e) {
                if (!config.fallback() || e.code() == AiFailure.Code.INTERRUPTED) throw e;
                error = e.code().name();
            }
        }
        if (!config.available()) throw new AiFailure(AiFailure.Code.DISABLED);
        return new Result("RULE_BASED","fr-v3",rules.analyze(input),error);
    }
}

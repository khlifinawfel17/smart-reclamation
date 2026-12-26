package tn.pfa.smart_reclamation.ai;

import java.net.URI;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AiEvaluationTest {
    record Case(String id, String subject, String description, String category, List<String> priorities,
                String sentiment, List<String> essential, List<String> acceptable) {}

    @Test void evaluateFrozenCorpus() throws Exception {
        var json = new ObjectMapper();
        var catalog = new SolutionCatalog(json,"ai/solutions-fr.json");
        boolean live = Boolean.getBoolean("ai.live");
        var config = new AiConfig(live,AiConfig.Provider.OLLAMA,URI.create("http://127.0.0.1:11434"),
                "qwen2.5:1.5b",Duration.ofSeconds(2),Duration.ofSeconds(60),!live);
        var engine = new AiEngine(config,new OllamaAiProvider(config,json,catalog),new RuleBasedAiProvider(catalog));
        var cases = json.readValue(Path.of("src/test/resources/ai/evaluation-fr.json").toFile(),Case[].class);
        assertTrue(cases.length >= 40);
        var path = Path.of("target",live ? "evaluation-llm.csv" : "evaluation-rules.csv");
        int failures = 0;
        var ids = new HashSet<String>();
        try (var writer = Files.newBufferedWriter(path)) {
            writer.write("id,source,model,expectedCategory,category,expectedPriority,priority,expectedSentiment,sentiment,summary,keywords,suggestions,reason,essentialCovered,acceptableSuggestion,allSuggestionsAcceptable,verbatimSummary,shortSummary,elapsedMs,error\n");
            for (var sample : cases) {
                assertTrue(ids.add(sample.id()));
                long start = System.nanoTime();
                try {
                    var input = AnalysisInput.minimize(sample.subject(),sample.description());
                    var result = engine.analyze(input);
                    double elapsed = (System.nanoTime()-start)/1e6;
                    var s = result.suggestion();
                    assertEquals(live ? "LLM" : "RULE_BASED",result.source());
                    assertTrue(catalog.select(s.category(),s.priority(),input).containsAll(s.suggestions()));
                    String summary = Objects.toString(s.summary(),"");
                    String solutions = String.join(" | ",s.suggestions());
                    boolean covers = sample.essential().stream().allMatch(term -> contains(summary,term));
                    boolean accepted = sample.acceptable().stream().anyMatch(term -> contains(solutions,term));
                    boolean allAccepted = s.suggestions().stream().allMatch(piste ->
                            sample.acceptable().stream().anyMatch(term -> contains(piste,term)));
                    boolean grounded = false;
                    boolean concise = false;
                    if (!summary.isEmpty()) {
                        var quotes = java.util.regex.Pattern.compile("« (.*?) »").matcher(summary)
                                .results().map(match -> match.group(1)).toList();
                        grounded = !quotes.isEmpty() && quotes.stream().allMatch(quote ->
                                sample.description().contains(quote) || sample.subject().contains(quote));
                        concise = summary.length() <= 400 && !quotes.isEmpty() && quotes.size() <= 2;
                        assertTrue(grounded && concise);
                    }
                    writer.write(row(sample.id(),result.source(),result.model(),sample.category(),s.category().name(),
                            String.join("|",sample.priorities()),s.priority().name(),sample.sentiment(),s.sentiment().name(),
                            summary,String.join("|",s.keywords()),solutions,s.reason(),covers,accepted,allAccepted,grounded,concise,elapsed,""));
                } catch (AiFailure error) {
                    failures++;
                    writer.write(row(sample.id(),"NONE",config.model(),sample.category(),"",String.join("|",sample.priorities()),
                            "",sample.sentiment(),"","","","","",false,false,false,false,false,(System.nanoTime()-start)/1e6,error.code()));
                }
            }
        }
        assertEquals(0,failures,"Consulter les erreurs par dossier dans " + path);
    }
    private static boolean contains(String text,String term) {
        return AnalysisInput.normalize(text).contains(AnalysisInput.normalize(term));
    }
    private static String row(Object... values) {
        return Arrays.stream(values).map(value -> "\"" + value.toString().replace("\"","\"\"") + "\"")
                .collect(Collectors.joining(",")) + "\n";
    }
}

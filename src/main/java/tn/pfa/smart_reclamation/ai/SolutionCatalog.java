package tn.pfa.smart_reclamation.ai;

import java.util.*;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.type.TypeReference;
import tn.pfa.smart_reclamation.enums.*;

@Component
public class SolutionCatalog {
    public record Entry(String text, List<String> hints, boolean requiresMatch) {}
    private final Map<Category,List<Entry>> entries;

    public SolutionCatalog(ObjectMapper mapper, @Value("${app.ai.catalog:ai/solutions-fr.json}") String resource) {
        try (var stream = new ClassPathResource(resource).getInputStream()) {
            entries = mapper.readValue(stream, new TypeReference<Map<Category,List<Entry>>>() {});
        } catch (IOException e) {
            throw new IllegalArgumentException("Catalogue IA inaccessible.", e);
        }
        for (Category category : Category.values()) {
            var rows = entries.get(category);
            if (rows == null || rows.stream().noneMatch(row -> !row.requiresMatch())
                    || rows.stream().anyMatch(row -> row.hints() == null || row.text() == null
                    || !row.text().matches("[\\p{L} ’',.-]{8,180}")))
                throw new IllegalArgumentException("Catalogue IA invalide pour " + category);
        }
    }

    public List<String> select(Category category, Priority priority, AnalysisInput input) {
        var terms = new HashSet<>(Arrays.asList((input.subject() + " " + input.description()).split(" ")));
        var choices = entries.get(category);
        return choices.stream()
                .filter(entry -> !entry.requiresMatch() || entry.hints().stream().anyMatch(terms::contains))
                .sorted(Comparator.comparingLong((Entry entry) -> entry.hints().stream().filter(terms::contains).count()).reversed())
                .map(Entry::text).distinct().limit(priority == Priority.LOW ? 2 : 3).toList();
    }
}

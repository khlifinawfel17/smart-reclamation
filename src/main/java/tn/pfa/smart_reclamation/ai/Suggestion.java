package tn.pfa.smart_reclamation.ai;

import tn.pfa.smart_reclamation.enums.Category;
import tn.pfa.smart_reclamation.enums.Priority;
import tn.pfa.smart_reclamation.enums.Sentiment;
import java.util.List;

public record Suggestion(Category category, Priority priority, String reason, Sentiment sentiment, String summary, List<String> keywords, List<String> suggestions) {
    public Suggestion {
        suggestions = List.copyOf(suggestions);
        if (suggestions.isEmpty() || suggestions.size() > 3 || suggestions.stream().distinct().count() != suggestions.size())
            throw new IllegalArgumentException("Pistes invalides.");
        keywords = List.copyOf(keywords);
        if (sentiment == null || keywords.size() > 6 || keywords.stream().distinct().count() != keywords.size()
                || keywords.stream().anyMatch(word -> !word.matches("[a-z]{1,28}"))
                || summary != null && (summary.isBlank() || summary.length() > 400))
            throw new IllegalArgumentException("Synthèse invalide.");
        if (category == null || priority == null || reason == null || reason.isBlank() || reason.length() > 300
                || reason.chars().anyMatch(Character::isISOControl) || reason.contains("<") || reason.contains(">"))
            throw new IllegalArgumentException("Suggestion invalide.");
    }
}

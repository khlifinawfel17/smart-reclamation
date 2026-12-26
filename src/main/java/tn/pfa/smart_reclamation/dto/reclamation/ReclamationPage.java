package tn.pfa.smart_reclamation.dto.reclamation;

import java.util.List;
import org.springframework.data.domain.Page;

public record ReclamationPage(List<ReclamationResponse> content, int page, int size,
                              long totalElements, int totalPages) {
    public static ReclamationPage from(Page<ReclamationResponse> result) {
        return new ReclamationPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}

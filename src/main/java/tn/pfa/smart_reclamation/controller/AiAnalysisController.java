package tn.pfa.smart_reclamation.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.pfa.smart_reclamation.ai.AiService;
import tn.pfa.smart_reclamation.dto.ai.*;

@RestController
@RequestMapping("/api/reclamations/{id}/ai-analysis")
public class AiAnalysisController {
    private final AiService service;
    public AiAnalysisController(AiService service) { this.service = service; }

    @GetMapping
    public AiAnalysisResponse get(@PathVariable long id, @RequestParam(required=false) Long analysisId, Authentication auth) {
        return service.get(id, auth.getName(), analysisId);
    }
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AiAnalysisResponse retry(@PathVariable long id, Authentication auth) {
        return service.retry(id, auth.getName());
    }
    @PostMapping("/feedback")
    public AiAnalysisResponse feedback(@PathVariable long id, Authentication auth, @Valid @RequestBody FeedbackRequest request) {
        return service.recordFeedback(id, auth.getName(), request);
    }

    @PatchMapping("/accept")
    public AiAnalysisResponse accept(@PathVariable long id, Authentication auth, @Valid @RequestBody ReviewRequest request) {
        return service.accept(id, auth.getName(), request);
    }
}

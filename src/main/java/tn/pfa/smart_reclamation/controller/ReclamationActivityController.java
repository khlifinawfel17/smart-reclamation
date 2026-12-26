package tn.pfa.smart_reclamation.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import tn.pfa.smart_reclamation.dto.reclamation.CreateNoteRequest;
import tn.pfa.smart_reclamation.dto.reclamation.NoteResponse;
import tn.pfa.smart_reclamation.service.ReclamationNoteService;
import org.springframework.web.bind.annotation.*;
import tn.pfa.smart_reclamation.dto.reclamation.HistoryResponse;
import org.springframework.security.core.Authentication;
import tn.pfa.smart_reclamation.service.ReclamationHistoryService;

@RestController
@RequestMapping("/api/reclamations/{id}")
public class ReclamationActivityController {
    private final ReclamationHistoryService history;

    private final ReclamationNoteService notes;

    public ReclamationActivityController(ReclamationHistoryService history,
            ReclamationNoteService notes) {
        this.notes = notes;
        this.history = history;
    }

    @PostMapping(value = "/notes", produces = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse createNote(@PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody CreateNoteRequest request) {
        return notes.create(id, authentication.getName(), request);
    }

    @GetMapping(value = "/notes", produces = "application/json")
    public List<NoteResponse> notes(@PathVariable Long id,
            Authentication authentication) {
        return notes.list(id, authentication.getName());
    }

    @GetMapping("/history")
    public List<HistoryResponse> history(@PathVariable Long id,
            Authentication authentication) {
        return history.list(id, authentication.getName());
    }
}

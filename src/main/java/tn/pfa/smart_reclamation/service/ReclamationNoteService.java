package tn.pfa.smart_reclamation.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import tn.pfa.smart_reclamation.security.RolePolicy;
import org.springframework.transaction.annotation.Transactional;
import tn.pfa.smart_reclamation.dto.reclamation.CreateNoteRequest;
import tn.pfa.smart_reclamation.dto.reclamation.NoteResponse;
import tn.pfa.smart_reclamation.entity.ReclamationHistory;
import tn.pfa.smart_reclamation.entity.ReclamationNote;
import tn.pfa.smart_reclamation.enums.EventType;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.enums.Visibility;
import tn.pfa.smart_reclamation.exception.AuthorizationFailedException;
import tn.pfa.smart_reclamation.exception.ResourceNotFoundException;
import tn.pfa.smart_reclamation.repository.ReclamationHistoryRepository;
import tn.pfa.smart_reclamation.repository.ReclamationNoteRepository;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;
import tn.pfa.smart_reclamation.security.ReclamationAccess;
import tn.pfa.smart_reclamation.security.StaffAuthorizationService;

@Service
public class ReclamationNoteService {
    private final ReclamationRepository claims;
    private final ReclamationNoteRepository notes;
    private final ReclamationHistoryRepository history;
    private final StaffAuthorizationService users;
    private final ReclamationAccess access;

    public ReclamationNoteService(ReclamationRepository claims, ReclamationNoteRepository notes,
            ReclamationHistoryRepository history, StaffAuthorizationService users, ReclamationAccess access) {
        this.claims = claims;
        this.notes = notes;
        this.history = history;
        this.users = users;
        this.access = access;
    }

    @Transactional
    @PreAuthorize(RolePolicy.ACCOUNT)
    public NoteResponse create(Long id, String username, CreateNoteRequest request) {
        var actor = users.requireActiveUser(username);
        var claim = claims.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Réclamation", id));
        access.check(actor, claim);
        Visibility visibility = Visibility.valueOf(request.visibility());
        if (actor.getRole() == Role.CLIENT && visibility == Visibility.INTERNAL) {
            throw new AuthorizationFailedException("Un client peut uniquement ajouter un commentaire public.");
        }

        var note = new ReclamationNote();
        note.setAuthor(actor);
        note.setReclamation(claim);
        note.setContent(request.content());
        note.setVisibility(visibility);
        notes.saveAndFlush(note);

        var event = new ReclamationHistory();
        event.setReclamation(claim);
        event.setChangedBy(actor);
        event.setChangedAt(note.getCreatedAt());
        event.setEventType(visibility == Visibility.PUBLIC ? EventType.PUBLIC_COMMENT_ADDED : EventType.INTERNAL_NOTE_ADDED);
        event.setNoteId(note.getId());
        event.setOldStatus(claim.getStatus());
        event.setNewStatus(claim.getStatus());
        history.save(event);
        return response(note);
    }

    @Transactional(readOnly = true)
    @PreAuthorize(RolePolicy.ACCOUNT)
    public List<NoteResponse> list(Long id, String username) {
        var actor = users.requireActiveUser(username);
        var claim = claims.findById(id).orElseThrow(() -> new ResourceNotFoundException("Réclamation", id));
        access.check(actor, claim);
        var visible = actor.getRole() == Role.CLIENT
                ? notes.findByReclamationIdAndVisibilityOrderByCreatedAtAscIdAsc(id, Visibility.PUBLIC)
                : notes.findByReclamationIdOrderByCreatedAtAscIdAsc(id);
        return visible.stream().map(this::response).toList();
    }

    private NoteResponse response(ReclamationNote note) {
        return new NoteResponse(note.getId(), note.getReclamation().getId(), note.getContent(),
                note.getVisibility(), note.getCreatedAt(), note.getAuthor().getFullName());
    }
}

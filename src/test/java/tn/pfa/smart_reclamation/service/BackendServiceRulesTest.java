package tn.pfa.smart_reclamation.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import tn.pfa.smart_reclamation.dto.auth.LoginRequest;
import tn.pfa.smart_reclamation.dto.reclamation.*;
import tn.pfa.smart_reclamation.entity.*;
import tn.pfa.smart_reclamation.enums.*;
import tn.pfa.smart_reclamation.exception.*;
import tn.pfa.smart_reclamation.repository.*;
import tn.pfa.smart_reclamation.security.*;

class BackendServiceRulesTest {
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final ReclamationRepository claims = mock(ReclamationRepository.class);
    private final ReclamationHistoryRepository history = mock(ReclamationHistoryRepository.class);
    private final StaffAuthorizationService auth = mock(StaffAuthorizationService.class);
    private final AppUser actor = new AppUser();

    @Test
    void loginRequiresMatchingPasswordBeforeIssuingToken() {
        var encoder = mock(PasswordEncoder.class);
        var jwt = mock(JwtService.class);
        var service = new AuthService(users, mock(ClientRepository.class), encoder, jwt);
        String password = UUID.randomUUID().toString();
        when(users.findByUsername("client")).thenReturn(Optional.of(actor));
        var request = new LoginRequest("client", password);
        assertThrows(AuthenticationFailedException.class, () -> service.login(request));
        verifyNoInteractions(jwt);
        actor.setEnabled(true);
        when(encoder.matches(password, actor.getPassword())).thenReturn(true);
        when(jwt.generateToken(actor)).thenReturn("test");
        assertEquals("test", service.login(request).token());
    }

    @Test
    void profileRequiresActiveAccountLinkedToClient() {
        var service = new ClientService(users);
        when(users.findByUsername("u")).thenReturn(Optional.of(actor));
        actor.setEnabled(false);
        assertThrows(AccountDisabledException.class, () -> service.getMyProfile("u"));
        actor.setEnabled(true);
        actor.setRole(Role.CLIENT);
        assertThrows(ResourceNotFoundException.class, () -> service.getMyProfile("u"));
        actor.setClient(new Client());
        assertEquals(Role.CLIENT, service.getMyProfile("u").role());
    }

    @Test
    void creationStopsWhenAccountCannotCreateAClaim() {
        var clients = mock(ClientService.class);
        var generator = mock(ReclamationReferenceGenerator.class);
        var service = new ReclamationService(clients, claims, history, generator, mock(PlatformTransactionManager.class), event -> {});
        when(clients.loadClientAccount("u")).thenThrow(new AccountDisabledException("Désactivé"));
        assertThrows(AccountDisabledException.class, () -> service.createReclamation("u",
                new ReclamationRequest("Sujet", "Description suffisamment longue", Category.INTERNET)));
        verifyNoInteractions(generator, claims, history);
    }

    @Test
    void closedClaimRejectsTransitionWithoutWritingHistory() {
        actor.setRole(Role.ADMIN);
        when(auth.requireStatusManager("u")).thenReturn(actor);
        var claim = new Reclamation();
        claim.setStatus(ReclamationStatus.CLOSED);
        when(claims.findForUpdate(1L)).thenReturn(Optional.of(claim));
        var service = new ReclamationStatusService(claims, history, auth, new ReclamationAccess());
        assertThrows(BusinessException.class, () -> service.changeStatus(1L, "u",
                new ChangeReclamationStatusRequest(ReclamationStatus.NEW, null)));
        verifyNoInteractions(history);
    }

    @Test
    void assignmentRejectsInactiveEmployeeBeforeWrite() {
        when(auth.requireAdmin("admin")).thenReturn(new AppUser());
        when(claims.findForUpdate(1L)).thenReturn(Optional.of(new Reclamation()));
        actor.setRole(Role.EMPLOYEE);
        actor.setEnabled(false);
        when(users.findForUpdate(2L)).thenReturn(Optional.of(actor));
        var service = new ReclamationAssignmentService(claims, users, history, auth);
        assertThrows(AccountDisabledException.class, () -> service.assign(1L, "admin", new AssignReclamationRequest(2L)));
        verifyNoInteractions(history);
    }

    @Test
    void historyRefusesUnassignedEmployeeBeforeReadingEvents() {
        actor.setRole(Role.EMPLOYEE);
        when(auth.requireActiveUser("u")).thenReturn(actor);
        when(claims.findById(1L)).thenReturn(Optional.of(new Reclamation()));
        var service = new ReclamationHistoryService(claims, history, auth, new ReclamationAccess());
        assertThrows(AuthorizationFailedException.class, () -> service.list(1L, "u"));
        verifyNoInteractions(history);
    }

    @Test
    void noteListUsesPublicQueryForOwner() {
        var client = new Client();
        client.setId(2L);
        actor.setRole(Role.CLIENT);
        actor.setClient(client);
        var claim = new Reclamation();
        claim.setClient(client);
        when(auth.requireActiveUser("u")).thenReturn(actor);
        when(claims.findById(1L)).thenReturn(Optional.of(claim));
        var notes = mock(ReclamationNoteRepository.class);
        var service = new ReclamationNoteService(claims, notes, history, auth, new ReclamationAccess());
        assertEquals(List.of(), service.list(1L, "u"));
        verify(notes).findByReclamationIdAndVisibilityOrderByCreatedAtAscIdAsc(1L, Visibility.PUBLIC);
        verifyNoMoreInteractions(notes);
    }

    @Test
    void employeeCannotSearchAdministrativeAssignmentFilter() {
        actor.setRole(Role.EMPLOYEE);
        when(auth.requireActiveUser("u")).thenReturn(actor);
        var service = new ReclamationSearchService(claims, auth, new tn.pfa.smart_reclamation.security.ReclamationAccess());
        var query = new ReclamationSearch(null, null, null, null, null, null, null, false, null, null, null, null);
        assertThrows(AuthorizationFailedException.class, () -> service.search("u", query));
        verifyNoInteractions(claims);
    }
}

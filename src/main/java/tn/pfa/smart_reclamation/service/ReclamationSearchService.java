package tn.pfa.smart_reclamation.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import tn.pfa.smart_reclamation.security.RolePolicy;
import org.springframework.transaction.annotation.Transactional;
import tn.pfa.smart_reclamation.dto.reclamation.*;
import tn.pfa.smart_reclamation.entity.AppUser;
import tn.pfa.smart_reclamation.entity.Reclamation;
import tn.pfa.smart_reclamation.enums.Role;
import tn.pfa.smart_reclamation.exception.AuthorizationFailedException;
import tn.pfa.smart_reclamation.repository.ReclamationRepository;
import tn.pfa.smart_reclamation.security.StaffAuthorizationService;

@Service
public class ReclamationSearchService {
    private final ReclamationRepository claims;
    private final StaffAuthorizationService accounts;

    private final tn.pfa.smart_reclamation.security.ReclamationAccess access;

    public ReclamationSearchService(ReclamationRepository claims, StaffAuthorizationService accounts,
            tn.pfa.smart_reclamation.security.ReclamationAccess access) {
        this.access = access;
        this.claims = claims;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    @PreAuthorize(RolePolicy.ACCOUNT)
    public ReclamationPage search(String username, ReclamationSearch filters) {
        AppUser actor = accounts.requireActiveUser(username);
        if (actor.getRole() != Role.ADMIN && (filters.employeeId() != null || filters.assigned() != null || filters.olderThanDays() != null)) {
            throw new AuthorizationFailedException("Les filtres d’affectation et d’ancienneté sont réservés aux administrateurs.");
        }
        String[] sort = (filters.sort() == null ? "createdAt,desc" : filters.sort()).split(",");
        Sort order = sort[0].equals("priority") ? Sort.unsorted() : Sort.by(Sort.Direction.fromString(sort[1]), sort[0]).and(Sort.by("id").ascending());
        var page = PageRequest.of(filters.page() == null ? 0 : filters.page(),
                filters.size() == null ? 10 : filters.size(), order);
        var rows = claims.findAll(criteria(actor, filters), page);
        return ReclamationPage.from(rows.map(row -> ReclamationResponse.from(row, actor.getRole() != Role.CLIENT)));
    }

    @Transactional(readOnly = true)
    @PreAuthorize(RolePolicy.ACCOUNT)
    public ReclamationResponse detail(String username, long id) {
        var actor = accounts.requireActiveUser(username);
        var row = claims.findById(id).orElseThrow(() ->
                new tn.pfa.smart_reclamation.exception.ResourceNotFoundException("Réclamation", id));
        access.check(actor,row);
        return ReclamationResponse.from(row, actor.getRole() != Role.CLIENT, actor.getRole() != Role.CLIENT);
    }

    private Specification<Reclamation> criteria(AppUser actor, ReclamationSearch f) {
        var cutoff = f.olderThanDays() == null ? null : java.time.LocalDateTime.now().minusDays(f.olderThanDays());
        return (root, query, cb) -> {
            if (f.sort() != null && f.sort().startsWith("priority,") && query != null && query.getResultType() != Long.class) {
                var priority = root.<tn.pfa.smart_reclamation.enums.Priority>get("priority");
                var rank = cb.<Integer>selectCase()
                        .when(cb.equal(priority, tn.pfa.smart_reclamation.enums.Priority.CRITICAL), 3)
                        .when(cb.equal(priority, tn.pfa.smart_reclamation.enums.Priority.HIGH), 2)
                        .when(cb.equal(priority, tn.pfa.smart_reclamation.enums.Priority.MEDIUM), 1).otherwise(0);
                query.orderBy(f.sort().endsWith(",desc") ? cb.desc(rank) : cb.asc(rank),
                        cb.asc(root.get("createdAt")), cb.asc(root.get("id")));
            }
            List<Predicate> where = new ArrayList<>();
            switch (actor.getRole()) {
                case CLIENT -> where.add(actor.getClient() == null ? cb.disjunction()
                        : cb.equal(root.get("client").get("id"), actor.getClient().getId()));
                case EMPLOYEE -> where.add(cb.equal(root.get("assignedEmployee").get("id"), actor.getId()));
                case ADMIN -> { }
            }
            if (cutoff != null) {
                where.add(cb.lessThan(root.get("createdAt"), cutoff));
                where.add(root.get("status").in(tn.pfa.smart_reclamation.enums.ReclamationStatus.NEW,
                        tn.pfa.smart_reclamation.enums.ReclamationStatus.IN_PROGRESS,
                        tn.pfa.smart_reclamation.enums.ReclamationStatus.WAITING));
            }
            if (f.status() != null) where.add(cb.equal(root.get("status"), f.status()));
            if (f.category() != null) where.add(cb.equal(root.get("category"), f.category()));
            if (f.priority() != null) where.add(cb.equal(root.get("priority"), f.priority()));
            if (f.createdFrom() != null) where.add(cb.greaterThanOrEqualTo(root.get("createdAt"), f.createdFrom().atStartOfDay()));
            if (f.createdTo() != null) where.add(cb.lessThanOrEqualTo(root.get("createdAt"), f.createdTo().atTime(23, 59, 59, 999999000)));
            if (f.employeeId() != null) where.add(cb.equal(root.get("assignedEmployee").get("id"), f.employeeId()));
            if (f.assigned() != null) where.add(f.assigned() ? cb.isNotNull(root.get("assignedEmployee")) : cb.isNull(root.get("assignedEmployee")));
            if (f.keyword() != null && !f.keyword().isBlank()) {
                String keyword = "%" + f.keyword().strip().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                List<Predicate> matches = new ArrayList<>();
                for (String field : List.of("reference", "subject", "description")) {
                    matches.add(cb.like(cb.lower(root.get(field)), keyword, '!'));
                }
                if (actor.getRole() != Role.CLIENT) {
                    var client = root.get("client");
                    var name = cb.concat(cb.concat(client.get("firstName"), " "), client.get("lastName"));
                    matches.add(cb.like(cb.lower(name), keyword, '!'));
                    matches.add(cb.like(cb.lower(root.join("assignedEmployee", JoinType.LEFT).get("fullName")), keyword, '!'));
                }
                where.add(cb.or(matches.toArray(Predicate[]::new)));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}

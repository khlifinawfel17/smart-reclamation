package tn.pfa.smart_reclamation.dto.reclamation;

import java.time.LocalDateTime;
import tn.pfa.smart_reclamation.entity.Reclamation;

import tn.pfa.smart_reclamation.enums.Category;
import tn.pfa.smart_reclamation.enums.Priority;
import tn.pfa.smart_reclamation.enums.ReclamationStatus;

// assignedEmployeeId / assignedEmployeeName are null until an employee is assigned
public record ReclamationResponse(
        Long id,
        String reference,
        String subject,
        String description,
        Category category,
        Priority priority,
        ReclamationStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long clientId,
        String clientName,
        Long assignedEmployeeId,
        String assignedEmployeeName,
        String clientEmail,
        String clientPhone
) {
    public static ReclamationResponse from(Reclamation row, boolean includeEmployee) {
        return from(row, includeEmployee, false);
    }

    public static ReclamationResponse from(Reclamation row, boolean includeEmployee, boolean includeContact) {
        var client = row.getClient();
        var employee = includeEmployee ? row.getAssignedEmployee() : null;
        return new ReclamationResponse(row.getId(), row.getReference(), row.getSubject(), row.getDescription(),
                row.getCategory(), row.getPriority(), row.getStatus(), row.getCreatedAt(), row.getUpdatedAt(),
                client.getId(), client.getFirstName() + " " + client.getLastName(),
                employee == null ? null : employee.getId(), employee == null ? null : employee.getFullName(),
                includeContact ? client.getEmail() : null, includeContact ? client.getPhone() : null);
    }
}
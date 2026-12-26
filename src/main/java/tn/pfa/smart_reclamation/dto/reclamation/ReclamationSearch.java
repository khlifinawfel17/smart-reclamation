package tn.pfa.smart_reclamation.dto.reclamation;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import jakarta.validation.constraints.*;
import tn.pfa.smart_reclamation.enums.*;

public record ReclamationSearch(
        @Size(max = 150) String keyword, ReclamationStatus status, Category category, Priority priority,
        @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate createdFrom,
        @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate createdTo,
        @Positive Long employeeId, Boolean assigned,
        @Min(0) Integer page, @Min(1) @Max(100) Integer size,
        @Pattern(regexp = "(createdAt|updatedAt|priority|status|reference),(asc|desc)") String sort,
        @Min(1) @Max(3650) Integer olderThanDays) {

    @AssertTrue(message = "Intervalle de création invalide")
    public boolean isDateRangeValid() {
        return (createdFrom == null || createdFrom.getYear() >= 1000 && createdFrom.getYear() <= 9999)
                && (createdTo == null || createdTo.getYear() >= 1000 && createdTo.getYear() <= 9999)
                && (createdFrom == null || createdTo == null || !createdTo.isBefore(createdFrom));
    }

    @AssertTrue(message = "Le décalage de pagination est trop grand")
    public boolean isOffsetValid() {
        return page == null || (long) page * (size == null ? 10 : size) <= Integer.MAX_VALUE;
    }
}

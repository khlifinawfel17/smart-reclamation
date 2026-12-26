package tn.pfa.smart_reclamation.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ReclamationReferenceTest {

    @Test
    void referenceCanBeAssignedBeforeCreationButCannotBeChangedAfterward() {
        Reclamation reclamation = new Reclamation();
        reclamation.setReference("REC-2026-ABCDEFGHJKLMNPQR");
        reclamation.setId(42L);

        assertThrows(IllegalStateException.class,
                () -> reclamation.setReference("REC-2026-23456789ABCDEFGH"));
        assertEquals("REC-2026-ABCDEFGHJKLMNPQR", reclamation.getReference());
    }
}

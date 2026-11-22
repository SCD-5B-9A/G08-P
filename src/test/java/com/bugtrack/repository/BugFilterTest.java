package com.bugtrack.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Severity;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class BugFilterTest {

    @Test
    void anEmptyFilterHasNoConditions() {
        assertTrue(BugFilter.none().isEmpty());
        assertTrue(BugFilter.none().withTitleContains("  ").isEmpty());
    }

    @Test
    void withMethodsChangeOneFieldAndKeepTheRest() {
        BugFilter filter = BugFilter.none().withProject(3).withStatus(BugStatus.NEW);
        BugFilter changed = filter.withSeverity(Severity.CRITICAL);

        assertEquals(3, changed.projectId());
        assertEquals(BugStatus.NEW, changed.status());
        assertEquals(Severity.CRITICAL, changed.severity());
        assertEquals(null, filter.severity());
        assertFalse(changed.isEmpty());
    }

    @Test
    void aFilterSurvivesSerialization() throws Exception {
        BugFilter filter = BugFilter.none().withProject(1).withStatus(BugStatus.ASSIGNED)
                .withPriority(Priority.HIGH).withSeverity(Severity.MAJOR).withAssignee(5)
                .withSource(BugSource.GITHUB).withCreatedFrom(LocalDate.of(2026, 1, 1))
                .withCreatedTo(LocalDate.of(2026, 1, 31)).withTitleContains("crash");

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(filter);
        }
        BugFilter restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (BugFilter) in.readObject();
        }

        assertEquals(filter, restored);
    }
}
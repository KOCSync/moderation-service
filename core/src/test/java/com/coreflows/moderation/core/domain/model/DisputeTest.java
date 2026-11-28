package com.coreflows.moderation.core.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DisputeTest {

    @Test
    void takeAndClose_preservePersistedTicketCode() {
        Instant created = Instant.parse("2026-11-28T00:00:00Z");
        Dispute dispute = Dispute.restore(UUID.randomUUID(), "DSP000001", UUID.randomUUID(), null,
                UUID.randomUUID(), null, DisputeCategory.SAMPLE, "Missing sample",
                DisputeStatus.OPEN, null, null, created, null);

        Dispute taken = dispute.takeCase(UUID.randomUUID());
        Dispute closed = taken.close(DisputeDecision.ACCEPTED, "Resolved", created.plusSeconds(60));

        assertThat(taken.getCode()).isEqualTo("DSP000001");
        assertThat(closed.getCode()).isEqualTo("DSP000001");
    }
}

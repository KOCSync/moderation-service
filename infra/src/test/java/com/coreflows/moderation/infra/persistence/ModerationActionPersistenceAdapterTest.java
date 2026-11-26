package com.coreflows.moderation.infra.persistence;

import com.coreflows.moderation.core.domain.model.ActionType;
import com.coreflows.moderation.core.domain.model.ModerationAction;
import com.coreflows.moderation.core.domain.model.TargetType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ModerationActionPersistenceAdapterTest {

    @Mock
    private ModerationActionJpaRepository jpaRepository;

    @Captor
    private ArgumentCaptor<PageRequest> pageRequestCaptor;

    private ModerationActionPersistenceAdapter adapter;

    private ModerationAction action1;
    private ModerationAction action2;
    private ModerationActionEntity entity1;
    private ModerationActionEntity entity2;
    private UUID targetId;
    private UUID otherTargetId;

    @BeforeEach
    void setUp() {
        adapter = new ModerationActionPersistenceAdapter(jpaRepository);
        targetId = UUID.randomUUID();
        otherTargetId = UUID.randomUUID();
        action1 = ModerationAction.raise(TargetType.BUSINESS, targetId, "BSN000001", ActionType.WARNING,
                "Test reason 1", UUID.randomUUID(), Instant.parse("2026-11-26T10:00:00Z"));
        action2 = ModerationAction.raise(TargetType.KOC, otherTargetId, "KOC000001", ActionType.BAN,
                "Test reason 2", UUID.randomUUID(), Instant.parse("2026-11-26T11:00:00Z"));
        entity1 = ModerationActionEntity.from(action1);
        entity2 = ModerationActionEntity.from(action2);
    }

    // -- findByTarget null-filter (root cause bug) --

    @Test
    void findByTarget_bothNull_usesFindAllSorted() {
        when(jpaRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(entity1, entity2)));

        List<ModerationAction> result = adapter.findByTarget(null, null, null, 10, 0);

        assertThat(result).hasSize(2);
        verify(jpaRepository).findAll(pageRequestCaptor.capture());
        PageRequest pr = pageRequestCaptor.getValue();
        assertThat(pr.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Test
    void findByTarget_bothNullWithActionFilter_appliesFilter() {
        when(jpaRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(entity1, entity2)));

        List<ModerationAction> result = adapter.findByTarget(null, null, ActionType.WARNING, 10, 0);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getAction()).isEqualTo(ActionType.WARNING);
    }

    @Test
    void findByTarget_onlyTargetType_usesDerivedMethod() {
        when(jpaRepository.findByTargetTypeOrderByCreatedAtDesc(TargetType.BUSINESS))
                .thenReturn(List.of(entity1));

        List<ModerationAction> result = adapter.findByTarget(TargetType.BUSINESS, null, null, 10, 0);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTargetId()).isEqualTo(targetId);
    }

    @Test
    void findByTarget_hasTargetId_callsTargetedMethod() {
        when(jpaRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(TargetType.BUSINESS, targetId))
                .thenReturn(List.of(entity1));

        List<ModerationAction> result = adapter.findByTarget(TargetType.BUSINESS, targetId, null, 10, 0);

        assertThat(result).hasSize(1);
    }

    // -- countByTarget null-filter --

    @Test
    void countByTarget_bothNull_usesFindAll() {
        when(jpaRepository.findAll()).thenReturn(List.of(entity1, entity2));

        long count = adapter.countByTarget(null, null, null);

        assertThat(count).isEqualTo(2);
    }

    @Test
    void countByTarget_bothNullWithActionFilter() {
        when(jpaRepository.findAll()).thenReturn(List.of(entity1, entity2));

        long count = adapter.countByTarget(null, null, ActionType.BAN);

        assertThat(count).isEqualTo(1);
    }

    @Test
    void countByTarget_onlyTargetType() {
        when(jpaRepository.findByTargetTypeOrderByCreatedAtDesc(TargetType.BUSINESS))
                .thenReturn(List.of(entity1));

        long count = adapter.countByTarget(TargetType.BUSINESS, null, null);

        assertThat(count).isEqualTo(1);
    }

    // -- existing behavior preserved --

    @Test
    void findByTarget_hasAllFilters_callsTargetedMethod() {
        when(jpaRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(TargetType.KOC, otherTargetId))
                .thenReturn(List.of(entity2));

        List<ModerationAction> result = adapter.findByTarget(TargetType.KOC, otherTargetId, ActionType.BAN, 10, 0);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getAction()).isEqualTo(ActionType.BAN);
    }

    @Test
    void findById_returnsEntity() {
        when(jpaRepository.findById(action1.getId())).thenReturn(Optional.of(entity1));

        Optional<ModerationAction> result = adapter.findById(action1.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(action1.getId());
    }

    @Test
    void findLatestByTarget_returnsLatest() {
        when(jpaRepository.findFirstByTargetTypeAndTargetIdOrderByCreatedAtDesc(TargetType.BUSINESS, targetId))
                .thenReturn(Optional.of(entity1));

        Optional<ModerationAction> result = adapter.findLatestByTarget(TargetType.BUSINESS, targetId);

        assertThat(result).isPresent();
    }
}
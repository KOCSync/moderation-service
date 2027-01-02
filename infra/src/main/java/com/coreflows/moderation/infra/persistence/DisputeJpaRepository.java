package com.coreflows.moderation.infra.persistence;

import com.coreflows.moderation.core.domain.model.DisputeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface DisputeJpaRepository extends JpaRepository<DisputeEntity, UUID> {

    Optional<DisputeEntity> findByCode(String code);

    List<DisputeEntity> findByStatusOrderByCreatedAtAsc(DisputeStatus status);

    List<DisputeEntity> findAllByOrderByCreatedAtAscIdAsc(Pageable pageable);

    List<DisputeEntity> findByStatusOrderByCreatedAtAscIdAsc(DisputeStatus status, Pageable pageable);

    long countByStatus(DisputeStatus status);

    List<DisputeEntity> findByRaisedByIdOrderByCreatedAtDesc(UUID raisedById);

    boolean existsByCampaignIdAndStatusIn(UUID campaignId, Collection<DisputeStatus> statuses);
}

package com.coreflows.moderation.infra.persistence;

import com.coreflows.moderation.core.application.port.out.DisputeRepositoryPort;
import com.coreflows.moderation.core.domain.model.Dispute;
import com.coreflows.moderation.core.domain.model.DisputeStatus;
import org.springframework.stereotype.Component;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@Transactional(readOnly = true)
public class DisputePersistenceAdapter implements DisputeRepositoryPort {

    private final DisputeJpaRepository jpaRepository;

    public DisputePersistenceAdapter(DisputeJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public Dispute save(Dispute dispute) {
        return jpaRepository.saveAndFlush(DisputeEntity.from(dispute)).toDomain();
    }

    @Override
    public Optional<Dispute> findById(UUID id) {
        return jpaRepository.findById(id).map(DisputeEntity::toDomain);
    }

    @Override
    public Optional<Dispute> findByCode(String code) {
        return jpaRepository.findByCode(code).map(DisputeEntity::toDomain);
    }

    @Override
    public List<Dispute> findByStatusOrderByCreatedAtAsc(DisputeStatus status, int limit, int offset) {
        var pageable = PageRequest.of(offset / limit, limit);
        var rows = status == null ? jpaRepository.findAllByOrderByCreatedAtAscIdAsc(pageable)
                : jpaRepository.findByStatusOrderByCreatedAtAscIdAsc(status, pageable);
        return rows.stream()
                .map(DisputeEntity::toDomain).toList();
    }

    @Override
    public long countByStatus(DisputeStatus status) {
        return status == null ? jpaRepository.count() : jpaRepository.countByStatus(status);
    }

    @Override
    public List<Dispute> findByRaisedByIdOrderByCreatedAtDesc(UUID raisedById, int limit, int offset) {
        return jpaRepository.findByRaisedByIdOrderByCreatedAtDesc(raisedById).stream()
                .skip(offset).limit(limit).map(DisputeEntity::toDomain).toList();
    }

    @Override
    public long countByRaisedById(UUID raisedById) {
        return jpaRepository.findByRaisedByIdOrderByCreatedAtDesc(raisedById).size();
    }

    @Override
    public boolean existsActiveByCampaignId(UUID campaignId) {
        return jpaRepository.existsByCampaignIdAndStatusIn(campaignId,
                List.of(DisputeStatus.OPEN, DisputeStatus.IN_REVIEW));
    }
}

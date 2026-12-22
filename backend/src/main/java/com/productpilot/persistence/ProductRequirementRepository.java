package com.productpilot.persistence;

import com.productpilot.persistence.Entities.ProductRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRequirementRepository extends JpaRepository<ProductRequirement, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ProductRequirement> findLockedByIdAndWorkspaceId(UUID id, UUID workspaceId);
    Optional<ProductRequirement> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    Optional<ProductRequirement> findFirstByOpportunityIdOrderByUpdatedAtDesc(UUID opportunityId);
    List<ProductRequirement> findByWorkspaceIdOrderByUpdatedAtDesc(UUID workspaceId);
}

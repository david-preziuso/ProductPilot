package com.productpilot.persistence;

import com.productpilot.persistence.Entities.CustomerOrganization;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface CustomerOrganizationRepository extends JpaRepository<CustomerOrganization, UUID> {
    Optional<CustomerOrganization> findByWorkspaceIdAndNameIgnoreCase(UUID workspaceId, String name);
}

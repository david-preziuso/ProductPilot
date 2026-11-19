package com.productpilot.persistence;

import com.productpilot.persistence.Entities.PrdVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface PrdVersionRepository extends JpaRepository<PrdVersion, UUID> {
    List<PrdVersion> findByPrdIdOrderByVersionNumberDesc(UUID prdId);
}

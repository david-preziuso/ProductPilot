package com.productpilot.persistence;

import com.productpilot.persistence.Entities.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    Optional<Customer> findByWorkspaceIdAndEmailIgnoreCase(UUID workspaceId, String email);
    Optional<Customer> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    List<Customer> findByWorkspaceIdOrderByNameAsc(UUID workspaceId);
}

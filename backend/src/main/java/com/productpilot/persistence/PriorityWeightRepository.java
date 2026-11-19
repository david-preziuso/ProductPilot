package com.productpilot.persistence;

import com.productpilot.persistence.Entities.PriorityWeight;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PriorityWeightRepository extends JpaRepository<PriorityWeight, UUID> {}

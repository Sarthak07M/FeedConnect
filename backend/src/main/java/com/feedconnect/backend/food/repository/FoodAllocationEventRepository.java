package com.feedconnect.backend.food.repository;

import java.util.UUID;

import com.feedconnect.backend.food.entity.FoodAllocationEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodAllocationEventRepository extends JpaRepository<FoodAllocationEvent, UUID> {
}

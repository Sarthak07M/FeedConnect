package com.feedconnect.backend.food.repository;

import java.util.UUID;

import com.feedconnect.backend.food.entity.FoodRequestEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodRequestEventRepository extends JpaRepository<FoodRequestEvent, UUID> {
}

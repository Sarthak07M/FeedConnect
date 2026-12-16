package com.feedconnect.backend.food.repository;

import java.util.UUID;

import com.feedconnect.backend.food.entity.FoodListingEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodListingEventRepository extends JpaRepository<FoodListingEvent, UUID> {
}

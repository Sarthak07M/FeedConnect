package com.feedconnect.backend.food.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "food_listing_suitability", schema = "feedconnect")
public class FoodListingSuitability {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "listing_id", nullable = false)
	private FoodListing listing;

	@Column(name = "animal_category", nullable = false, length = 80)
	private String animalCategory;

	@Column(name = "food_requirement", nullable = false, length = 80)
	private String foodRequirement;

	protected FoodListingSuitability() {
	}

	public FoodListingSuitability(FoodListing listing, String animalCategory, String foodRequirement) {
		this.listing = listing;
		this.animalCategory = animalCategory;
		this.foodRequirement = foodRequirement;
	}

	public String getAnimalCategory() {
		return animalCategory;
	}

	public String getFoodRequirement() {
		return foodRequirement;
	}
}

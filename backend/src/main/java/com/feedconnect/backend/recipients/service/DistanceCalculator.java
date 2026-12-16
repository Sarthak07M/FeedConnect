package com.feedconnect.backend.recipients.service;

import java.math.BigDecimal;

public final class DistanceCalculator {

	private static final double EARTH_RADIUS_KILOMETERS = 6371.0088;

	private DistanceCalculator() {
	}

	public static double kilometers(
			BigDecimal latitudeOne,
			BigDecimal longitudeOne,
			BigDecimal latitudeTwo,
			BigDecimal longitudeTwo) {
		double lat1 = Math.toRadians(latitudeOne.doubleValue());
		double lat2 = Math.toRadians(latitudeTwo.doubleValue());
		double latitudeDelta = lat2 - lat1;
		double longitudeDelta = Math.toRadians(longitudeTwo.doubleValue() - longitudeOne.doubleValue());
		double haversine = Math.sin(latitudeDelta / 2) * Math.sin(latitudeDelta / 2)
				+ Math.cos(lat1) * Math.cos(lat2)
						* Math.sin(longitudeDelta / 2) * Math.sin(longitudeDelta / 2);
		double centralAngle = 2 * Math.atan2(Math.sqrt(haversine), Math.sqrt(1 - haversine));
		return EARTH_RADIUS_KILOMETERS * centralAngle;
	}
}

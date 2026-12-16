package com.feedconnect.backend.admin.dto;

import java.math.BigDecimal;

public record AdminQuantityMetric(
		String unit,
		BigDecimal donated,
		BigDecimal delivered,
		BigDecimal utilized,
		BigDecimal expired) {
}

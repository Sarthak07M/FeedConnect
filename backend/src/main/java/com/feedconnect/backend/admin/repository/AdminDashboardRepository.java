package com.feedconnect.backend.admin.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.admin.dto.AdminAllocationRow;
import com.feedconnect.backend.admin.dto.AdminAuditEventRow;
import com.feedconnect.backend.admin.dto.AdminDashboardSummary;
import com.feedconnect.backend.admin.dto.AdminFoodListingRow;
import com.feedconnect.backend.admin.dto.AdminQuantityMetric;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AdminDashboardRepository {

	private static final String DASHBOARD_COUNTS = """
			select
				(select count(*) from feedconnect.users where status = 'ACTIVE') as active_users,
				(select count(*) from feedconnect.user_profiles where verification_status = 'PENDING') as pending_profiles,
				(select count(*) from feedconnect.food_listings where status in ('ACTIVE', 'PARTIALLY_ALLOCATED')) as active_listings,
				(select count(*) from feedconnect.food_listings where status = 'EXPIRED') as expired_listings,
				(select count(*) from feedconnect.food_allocations where status = 'RESERVED') as reserved_allocations,
				(select count(*) from feedconnect.delivery_assignments where status = 'OPEN') as open_deliveries,
				(select count(*) from feedconnect.delivery_assignments where status in ('ASSIGNED', 'PICKED_UP')) as in_progress_deliveries
			""";

	private static final String QUANTITY_METRICS = """
			with metric_rows as (
				select listing.quantity_unit as unit, 'DONATED' as metric, allocation.quantity_reserved as quantity
				from feedconnect.food_allocations allocation
				join feedconnect.food_listings listing on listing.id = allocation.listing_id
				where allocation.status in ('RESERVED', 'DELIVERED')
				union all
				select listing.quantity_unit, 'DELIVERED', assignment.quantity_delivered
				from feedconnect.delivery_assignments assignment
				join feedconnect.food_allocations allocation on allocation.id = assignment.allocation_id
				join feedconnect.food_listings listing on listing.id = allocation.listing_id
				where assignment.status = 'DELIVERED'
				union all
				select listing.quantity_unit, 'UTILIZED', utilization.quantity_utilized
				from feedconnect.delivery_utilizations utilization
				join feedconnect.delivery_assignments assignment on assignment.id = utilization.assignment_id
				join feedconnect.food_allocations allocation on allocation.id = assignment.allocation_id
				join feedconnect.food_listings listing on listing.id = allocation.listing_id
				union all
				select listing.quantity_unit, 'EXPIRED', listing.quantity_remaining
				from feedconnect.food_listings listing
				where listing.status = 'EXPIRED' and listing.quantity_remaining > 0
				union all
				select listing.quantity_unit, 'EXPIRED', allocation.quantity_reserved
				from feedconnect.food_allocations allocation
				join feedconnect.food_listings listing on listing.id = allocation.listing_id
				where allocation.status = 'EXPIRED' and listing.status = 'EXPIRED'
			)
			select unit,
				coalesce(sum(quantity) filter (where metric = 'DONATED'), 0) as donated,
				coalesce(sum(quantity) filter (where metric = 'DELIVERED'), 0) as delivered,
				coalesce(sum(quantity) filter (where metric = 'UTILIZED'), 0) as utilized,
				coalesce(sum(quantity) filter (where metric = 'EXPIRED'), 0) as expired
			from metric_rows
			group by unit
			order by unit
			""";

	private static final String FOOD_LISTING_QUERY = """
			select id, provider_id, title, status, eligibility_status, quantity_total,
				quantity_remaining, quantity_unit, pickup_deadline, created_at
			from feedconnect.food_listings
			where (:status = '' or status = :status)
				and (:search = '' or cast(id as text) = :search or lower(title) like :search_prefix)
			order by created_at desc, id
			limit :size offset :offset
			""";

	private static final String FOOD_LISTING_COUNT = """
			select count(*) from feedconnect.food_listings
			where (:status = '' or status = :status)
				and (:search = '' or cast(id as text) = :search or lower(title) like :search_prefix)
			""";

	private static final String ALLOCATION_QUERY = """
			select allocation.id, allocation.listing_id, allocation.recipient_id, listing.title,
				allocation.status, allocation.quantity_reserved, listing.quantity_unit, allocation.created_at
			from feedconnect.food_allocations allocation
			join feedconnect.food_listings listing on listing.id = allocation.listing_id
			where (:status = '' or allocation.status = :status)
				and (:search = '' or cast(allocation.id as text) = :search
					or cast(allocation.listing_id as text) = :search
					or cast(allocation.recipient_id as text) = :search
					or lower(listing.title) like :search_prefix)
			order by allocation.created_at desc, allocation.id
			limit :size offset :offset
			""";

	private static final String ALLOCATION_COUNT = """
			select count(*)
			from feedconnect.food_allocations allocation
			join feedconnect.food_listings listing on listing.id = allocation.listing_id
			where (:status = '' or allocation.status = :status)
				and (:search = '' or cast(allocation.id as text) = :search
					or cast(allocation.listing_id as text) = :search
					or cast(allocation.recipient_id as text) = :search
					or lower(listing.title) like :search_prefix)
			""";

	private static final String AUDIT_QUERY = """
			select id, actor_user_id, aggregate_type, aggregate_id, action,
				previous_status, new_status, occurred_at
			from feedconnect.audit_events
			where (:aggregate_type = '' or aggregate_type = :aggregate_type)
				and (:action = '' or action = :action)
				and (cast(:from_time as timestamptz) is null
					or occurred_at >= cast(:from_time as timestamptz))
				and (cast(:to_time as timestamptz) is null
					or occurred_at < cast(:to_time as timestamptz))
			order by occurred_at desc, id
			limit :size offset :offset
			""";

	private static final String AUDIT_COUNT = """
			select count(*) from feedconnect.audit_events
			where (:aggregate_type = '' or aggregate_type = :aggregate_type)
				and (:action = '' or action = :action)
				and (cast(:from_time as timestamptz) is null
					or occurred_at >= cast(:from_time as timestamptz))
				and (cast(:to_time as timestamptz) is null
					or occurred_at < cast(:to_time as timestamptz))
			""";

	private final JdbcTemplate jdbcTemplate;
	private final NamedParameterJdbcTemplate namedJdbcTemplate;

	public AdminDashboardRepository(
			JdbcTemplate jdbcTemplate,
			NamedParameterJdbcTemplate namedJdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
		this.namedJdbcTemplate = namedJdbcTemplate;
	}

	public AdminDashboardSummary summary() {
		AdminDashboardCounts counts = jdbcTemplate.queryForObject(DASHBOARD_COUNTS,
				(result, rowNumber) -> new AdminDashboardCounts(
						result.getLong("active_users"),
						result.getLong("pending_profiles"),
						result.getLong("active_listings"),
						result.getLong("expired_listings"),
						result.getLong("reserved_allocations"),
						result.getLong("open_deliveries"),
						result.getLong("in_progress_deliveries")));
		List<AdminQuantityMetric> quantities = jdbcTemplate.query(QUANTITY_METRICS,
				(result, rowNumber) -> new AdminQuantityMetric(
						result.getString("unit"),
						result.getBigDecimal("donated"),
						result.getBigDecimal("delivered"),
						result.getBigDecimal("utilized"),
						result.getBigDecimal("expired")));
		return new AdminDashboardSummary(
				counts.activeUsers(),
				counts.pendingProfiles(),
				counts.activeListings(),
				counts.expiredListings(),
				counts.reservedAllocations(),
				counts.openDeliveries(),
				counts.inProgressDeliveries(),
				quantities);
	}

	public Page<AdminFoodListingRow> foodListings(String status, String search, String prefix, int page, int size) {
		MapSqlParameterSource parameters = pagingParameters(status, search, prefix, page, size);
		List<AdminFoodListingRow> content = namedJdbcTemplate.query(FOOD_LISTING_QUERY, parameters,
				(result, rowNumber) -> new AdminFoodListingRow(
						result.getObject("id", UUID.class),
						result.getObject("provider_id", UUID.class),
						result.getString("title"),
						result.getString("status"),
						result.getString("eligibility_status"),
						result.getBigDecimal("quantity_total"),
						result.getBigDecimal("quantity_remaining"),
						result.getString("quantity_unit"),
						toInstant(result.getTimestamp("pickup_deadline")),
						toInstant(result.getTimestamp("created_at"))));
		long total = namedJdbcTemplate.queryForObject(FOOD_LISTING_COUNT, parameters, Long.class);
		return new PageImpl<>(content, PageRequest.of(page, size), total);
	}

	public Page<AdminAllocationRow> allocations(String status, String search, String prefix, int page, int size) {
		MapSqlParameterSource parameters = pagingParameters(status, search, prefix, page, size);
		List<AdminAllocationRow> content = namedJdbcTemplate.query(ALLOCATION_QUERY, parameters,
				(result, rowNumber) -> new AdminAllocationRow(
						result.getObject("id", UUID.class),
						result.getObject("listing_id", UUID.class),
						result.getObject("recipient_id", UUID.class),
						result.getString("title"),
						result.getString("status"),
						result.getBigDecimal("quantity_reserved"),
						result.getString("quantity_unit"),
						toInstant(result.getTimestamp("created_at"))));
		long total = namedJdbcTemplate.queryForObject(ALLOCATION_COUNT, parameters, Long.class);
		return new PageImpl<>(content, PageRequest.of(page, size), total);
	}

	public Page<AdminAuditEventRow> auditEvents(
			String aggregateType,
			String action,
			Instant from,
			Instant to,
			int page,
			int size) {
		MapSqlParameterSource parameters = new MapSqlParameterSource()
				.addValue("aggregate_type", aggregateType)
				.addValue("action", action)
				.addValue("from_time", from == null ? null : Timestamp.from(from))
				.addValue("to_time", to == null ? null : Timestamp.from(to))
				.addValue("size", size)
				.addValue("offset", (long) page * size);
		List<AdminAuditEventRow> content = namedJdbcTemplate.query(AUDIT_QUERY, parameters,
				(result, rowNumber) -> new AdminAuditEventRow(
						result.getObject("id", UUID.class),
						result.getObject("actor_user_id", UUID.class),
						result.getString("aggregate_type"),
						result.getObject("aggregate_id", UUID.class),
						result.getString("action"),
						result.getString("previous_status"),
						result.getString("new_status"),
						toInstant(result.getTimestamp("occurred_at"))));
		long total = namedJdbcTemplate.queryForObject(AUDIT_COUNT, parameters, Long.class);
		return new PageImpl<>(content, PageRequest.of(page, size), total);
	}

	private MapSqlParameterSource pagingParameters(
			String status,
			String search,
			String prefix,
			int page,
			int size) {
		return new MapSqlParameterSource()
				.addValue("status", status)
				.addValue("search", search)
				.addValue("search_prefix", prefix)
				.addValue("size", size)
				.addValue("offset", (long) page * size);
	}

	private Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

	private record AdminDashboardCounts(
			long activeUsers,
			long pendingProfiles,
			long activeListings,
			long expiredListings,
			long reservedAllocations,
			long openDeliveries,
			long inProgressDeliveries) {
	}
}

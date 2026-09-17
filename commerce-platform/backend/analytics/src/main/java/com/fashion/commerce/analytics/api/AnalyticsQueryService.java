package com.fashion.commerce.analytics.api;

import java.time.Instant;
import java.util.List;

/**
 * Read-only analytics boundary. It deliberately does not prescribe an OLTP,
 * warehouse, stream, or BI implementation.
 */
public interface AnalyticsQueryService {

    List<MetricPoint> query(MetricQuery query);

    record MetricQuery(String metric, Instant from, Instant to, List<String> dimensions) {}
    record MetricPoint(Instant timestamp, String value, java.util.Map<String, String> dimensions) {}
}

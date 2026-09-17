package com.fashion.commerceapimocks.scenario;

/**
 * One mock request, as the framework sees it.
 *
 * @param integration which mocked provider was called ({@code payment},
 *                    {@code logistics}) — the key every scenario and delay
 *                    setting is configured under
 * @param operation the endpoint within it, for logging
 * @param correlationId carried from the caller's {@code X-Correlation-ID}, or
 *                      generated here when absent, and echoed on the response
 *                      so one id joins both sides of the call
 * @param requestedScenario the caller's {@code X-Mock-Scenario} header, if any.
 *                          Honoured only where request-driven selection is
 *                          enabled — see {@code MockScenarioResolver}.
 */
public record MockRequestContext(String integration, String operation,
                                 String correlationId, String requestedScenario) {
}

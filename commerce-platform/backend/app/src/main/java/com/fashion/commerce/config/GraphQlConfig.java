package com.fashion.commerce.config;

import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.analysis.MaxQueryComplexityInstrumentation;
import graphql.analysis.MaxQueryDepthInstrumentation;
import graphql.schema.DataFetchingEnvironment;
import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ThreadLocalAccessor;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.DataFetcherExceptionResolver;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.http.HttpStatus;

import java.util.Map;

/**
 * Guard rails for the GraphQL endpoint.
 *
 * <p>A GraphQL client writes its own queries, and an AI agent writes them
 * without a person checking each one, so a query is bounded before it runs:
 * at most 10 levels deep and 300 fields in total. The schema stays open to
 * introspection because that is how an agent learns what it can ask.
 */
@Configuration
class GraphQlConfig {

    static final int MAX_DEPTH = 10;
    static final int MAX_COMPLEXITY = 300;

    @Bean
    MaxQueryDepthInstrumentation graphQlMaxDepth() {
        return new MaxQueryDepthInstrumentation(MAX_DEPTH);
    }

    @Bean
    MaxQueryComplexityInstrumentation graphQlMaxComplexity() {
        return new MaxQueryComplexityInstrumentation(MAX_COMPLEXITY);
    }

    /**
     * The store, market and currency are bound to the request thread by
     * {@code StoreContextFilter}. Registering the holder lets Spring for GraphQL
     * carry it to any thread a resolver runs on, so no query is ever answered
     * without its store.
     */
    @PostConstruct
    void propagateCommerceContext() {
        ContextRegistry.getInstance().registerThreadLocalAccessor(new ThreadLocalAccessor<CommerceContext>() {
            @Override public Object key() { return CommerceContext.class.getName(); }
            @Override public CommerceContext getValue() { return CommerceContextHolder.find().orElse(null); }
            @Override public void setValue(CommerceContext value) { CommerceContextHolder.set(value); }
            @Override public void setValue() { CommerceContextHolder.clear(); }
        });
    }

    /**
     * The same business errors as the REST API, as GraphQL errors: the type
     * says what kind of failure it was and {@code extensions.code} carries the
     * same stable code a REST problem response does.
     */
    @Bean
    DataFetcherExceptionResolver businessExceptions() {
        return new DataFetcherExceptionResolverAdapter() {
            @Override
            protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
                if (!(ex instanceof BusinessException business)) return null;
                return GraphqlErrorBuilder.newError(env)
                    .errorType(typeFor(business.getStatus()))
                    .message(business.getMessage())
                    .extensions(Map.of("code", business.getCode()))
                    .build();
            }
        };
    }

    private static ErrorType typeFor(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> ErrorType.NOT_FOUND;
            case UNAUTHORIZED -> ErrorType.UNAUTHORIZED;
            case FORBIDDEN -> ErrorType.FORBIDDEN;
            case INTERNAL_SERVER_ERROR, SERVICE_UNAVAILABLE -> ErrorType.INTERNAL_ERROR;
            default -> ErrorType.BAD_REQUEST;
        };
    }
}

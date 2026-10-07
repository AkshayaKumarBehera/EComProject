package com.fashion.commerce.integration.switches;

import org.springframework.context.annotation.Conditional;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The annotated bean or configuration exists only while {@code value} is
 * switched on — see {@link Integration} for where each switch lives.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Conditional(OnIntegrationCondition.class)
public @interface ConditionalOnIntegration {
    Integration value();
}

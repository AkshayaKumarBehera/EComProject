package com.fashion.commerce.integration.switches;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.util.Map;

class OnIntegrationCondition implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Map<String, Object> attributes =
            metadata.getAnnotationAttributes(ConditionalOnIntegration.class.getName());
        Integration integration = (Integration) attributes.get("value");
        return integration.isOn(context.getEnvironment());
    }
}

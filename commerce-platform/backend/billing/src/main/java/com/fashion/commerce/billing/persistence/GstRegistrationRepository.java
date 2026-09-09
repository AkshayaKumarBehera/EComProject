package com.fashion.commerce.billing.persistence;

import com.fashion.commerce.billing.domain.GstRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface GstRegistrationRepository extends JpaRepository<GstRegistration, UUID> {

    Optional<GstRegistration> findByGstin(String gstin);

    Optional<GstRegistration> findByLegalEntityIdAndStateCode(UUID legalEntityId, String stateCode);
}

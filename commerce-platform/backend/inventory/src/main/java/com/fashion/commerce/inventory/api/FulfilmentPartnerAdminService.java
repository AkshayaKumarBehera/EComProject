package com.fashion.commerce.inventory.api;

import java.util.List;
import java.util.UUID;

/**
 * Manages the 3PL operators and drop-ship vendors a warehouse can be pointed
 * at.
 *
 * <p>Partners are configuration, not demo data: no migration seeds any, for
 * the same reason none seeds a store or a warehouse — an endpoint URL is
 * environment-specific and belongs to whoever runs the deployment. Until a
 * real operator is contracted these point at the in-process simulator, which
 * speaks the same contract (see {@code DispatchSimulatorController}).
 */
public interface FulfilmentPartnerAdminService {

    record PartnerView(UUID id, String code, String name, String mode, String endpointUrl,
                       String credentialsRef, int leadTimeDays, boolean active) {}

    record PartnerDetails(String name, String mode, String endpointUrl, String credentialsRef,
                          int leadTimeDays) {}

    List<PartnerView> listAll();

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 if the
     *         code is taken, 422 if {@code mode} is not one a partner can have
     *         — an owned DC has no partner by definition
     */
    PartnerView create(String code, PartnerDetails details);

    PartnerView update(String code, PartnerDetails details);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 if any
     *         warehouse still points at this partner — deactivating one out
     *         from under a live site would strand every parcel sourced there
     */
    void deactivate(String code);

    void activate(String code);
}

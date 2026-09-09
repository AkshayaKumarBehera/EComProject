package com.fashion.commerce.store.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A Store's customer-facing digital or sales channels — kept distinct from
 * {@link WebsiteAdminService.WebsiteView Website} per the domain split the
 * original spec itself draws: a Website is a storefront, a Channel is a
 * sales surface that may or may not be a website (a marketplace listing, a
 * kiosk, a call-center desk). {@link StoreLocationService}'s own shape,
 * mirrored for this entity.
 */
public interface StoreChannelService {

    record ChannelView(UUID id, UUID storeId, String code, String name, String channelType,
                       String domain, String baseUrl, String locale, String currency,
                       StoreChannelStatus status, boolean primary, boolean customerFacing,
                       long rowVersion, Instant createdAt, Instant updatedAt) {}

    record ChannelCommand(String code, String name, String channelType, String domain,
                          String baseUrl, String locale, String currency, boolean customerFacing) {}

    List<ChannelView> listByStore(UUID storeId);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code store.channel_code_exists}) if this store already has a
     *         channel with this code.
     */
    ChannelView create(UUID storeId, ChannelCommand command);

    ChannelView update(UUID channelId, ChannelCommand command);

    void delete(UUID channelId);

    ChannelView changeStatus(UUID channelId, StoreChannelStatus status);

    /** Demotes every sibling channel for the same store — exclusive per store, like {@link StoreLocationService#setPrimary}. */
    ChannelView setPrimary(UUID channelId);
}

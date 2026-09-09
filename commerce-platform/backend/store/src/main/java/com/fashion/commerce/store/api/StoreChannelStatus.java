package com.fashion.commerce.store.api;

/** A Channel's lifecycle — {@link WebsiteStatus}'s own shape, scoped separately since a
 *  Channel is a distinct entity from Website (see {@code StoreChannelService}'s javadoc). */
public enum StoreChannelStatus {
    DRAFT, ACTIVE, INACTIVE, ARCHIVED
}

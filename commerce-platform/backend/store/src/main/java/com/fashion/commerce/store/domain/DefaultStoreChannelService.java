package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreChannelService;
import com.fashion.commerce.store.api.StoreChannelStatus;
import com.fashion.commerce.store.persistence.StoreChannelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultStoreChannelService implements StoreChannelService {

    private final StoreChannelRepository channels;

    DefaultStoreChannelService(StoreChannelRepository channels) {
        this.channels = channels;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChannelView> listByStore(UUID storeId) {
        return channels.findByStoreIdOrderByCode(storeId).stream().map(this::toView).toList();
    }

    @Override
    @Transactional
    public ChannelView create(UUID storeId, ChannelCommand command) {
        if (channels.existsByStoreIdAndCode(storeId, command.code())) {
            throw BusinessException.conflict("store.channel_code_exists",
                "This store already has a channel with code " + command.code());
        }
        StoreChannel channel = new StoreChannel(storeId, command.code(), command.name(), command.channelType());
        applyFields(channel, command);
        // A store's first channel is its primary by default — the same
        // "real existing answer instead of a cold start" precedent
        // StoreLocation's own first-location-becomes-primary already set.
        if (channels.findByStoreIdAndPrimaryTrue(storeId).isEmpty()) {
            channel.setPrimary(true);
        }
        return toView(channels.save(channel));
    }

    @Override
    @Transactional
    public ChannelView update(UUID channelId, ChannelCommand command) {
        StoreChannel channel = require(channelId);
        channel.rename(command.name());
        applyFields(channel, command);
        return toView(channel);
    }

    @Override
    @Transactional
    public void delete(UUID channelId) {
        channels.delete(require(channelId));
    }

    @Override
    @Transactional
    public ChannelView changeStatus(UUID channelId, StoreChannelStatus status) {
        StoreChannel channel = require(channelId);
        channel.changeStatus(status);
        return toView(channel);
    }

    @Override
    @Transactional
    public ChannelView setPrimary(UUID channelId) {
        StoreChannel channel = require(channelId);
        channels.findByStoreIdAndPrimaryTrue(channel.getStoreId())
            .forEach(c -> c.setPrimary(false));
        channel.setPrimary(true);
        return toView(channel);
    }

    private void applyFields(StoreChannel channel, ChannelCommand command) {
        channel.setChannelType(command.channelType());
        channel.setDomain(command.domain());
        channel.setBaseUrl(command.baseUrl());
        channel.setLocale(command.locale());
        channel.setCurrency(command.currency());
        channel.setCustomerFacing(command.customerFacing());
    }

    private StoreChannel require(UUID channelId) {
        return channels.findById(channelId)
            .orElseThrow(() -> BusinessException.notFound("StoreChannel", channelId.toString()));
    }

    private ChannelView toView(StoreChannel c) {
        return new ChannelView(c.getId(), c.getStoreId(), c.getCode(), c.getName(), c.getChannelType(),
            c.getDomain(), c.getBaseUrl(), c.getLocale(), c.getCurrency(), c.getStatus(),
            c.isPrimary(), c.isCustomerFacing(), c.getRowVersion(), c.getCreatedAt(), c.getUpdatedAt());
    }
}

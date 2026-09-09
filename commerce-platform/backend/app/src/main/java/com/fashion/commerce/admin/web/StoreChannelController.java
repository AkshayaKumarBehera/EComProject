package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.store.api.StoreChannelService.ChannelCommand;
import com.fashion.commerce.store.api.StoreChannelService.ChannelView;
import com.fashion.commerce.store.api.StoreChannelStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** A store's sales channels — see {@code StoreChannelService}'s own javadoc for why it's distinct from Website. */
@RestController
@RequestMapping("/admin/v1/stores/{storeId}/channels")
class StoreChannelController {

    private final StoreOperationsService operations;

    StoreChannelController(StoreOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping
    List<ChannelView> list(@PathVariable UUID storeId) {
        return operations.listChannels(storeId);
    }

    record ChannelRequest(@NotBlank String code, @NotBlank String name, @NotBlank String channelType,
                          String domain, String baseUrl, String locale, String currency, boolean customerFacing) {}

    @PostMapping
    ChannelView create(@PathVariable UUID storeId, @Valid @RequestBody ChannelRequest request) {
        return operations.createChannel(storeId, toCommand(request));
    }

    @PutMapping("/{channelId}")
    ChannelView update(@PathVariable UUID storeId, @PathVariable UUID channelId,
                       @Valid @RequestBody ChannelRequest request) {
        return operations.updateChannel(channelId, toCommand(request));
    }

    @DeleteMapping("/{channelId}")
    void delete(@PathVariable UUID storeId, @PathVariable UUID channelId) {
        operations.deleteChannel(channelId);
    }

    record StatusRequest(@NotBlank String status) {}

    @PatchMapping("/{channelId}/status")
    ChannelView changeStatus(@PathVariable UUID storeId, @PathVariable UUID channelId,
                             @Valid @RequestBody StatusRequest request) {
        return operations.changeChannelStatus(channelId, StoreChannelStatus.valueOf(request.status()));
    }

    @PatchMapping("/{channelId}/primary")
    ChannelView setPrimary(@PathVariable UUID storeId, @PathVariable UUID channelId) {
        return operations.setPrimaryChannel(channelId);
    }

    private ChannelCommand toCommand(ChannelRequest r) {
        return new ChannelCommand(r.code(), r.name(), r.channelType(), r.domain(), r.baseUrl(),
            r.locale(), r.currency(), r.customerFacing());
    }
}

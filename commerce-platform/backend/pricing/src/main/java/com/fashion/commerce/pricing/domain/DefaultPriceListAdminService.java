package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.PriceListAdminService;
import com.fashion.commerce.pricing.api.PriceListCommand;
import com.fashion.commerce.pricing.persistence.PriceListRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultPriceListAdminService implements PriceListAdminService {
    private final PriceListRepository lists;

    DefaultPriceListAdminService(PriceListRepository lists) { this.lists = lists; }

    @Override @Transactional
    public UUID create(PriceListCommand command, String actor) {
        if (lists.findByCode(command.code().trim().toUpperCase(java.util.Locale.ROOT)).isPresent()) {
            throw BusinessException.conflict("price_list.code_exists", "Price List code already exists");
        }
        return lists.save(PriceList.create(command, actor)).getId();
    }

    @Override @Transactional
    public PriceListView update(UUID id, long expectedVersion, PriceListCommand command, String actor) {
        PriceList list = require(id);
        requireVersion(list, expectedVersion);
        list.revise(command, actor);
        lists.flush();
        return view(list);
    }

    @Override @Transactional
    public PriceListView changeStatus(UUID id, long expectedVersion, String status, String actor) {
        PriceList list = require(id);
        requireVersion(list, expectedVersion);
        list.changeStatus(status, actor);
        lists.flush();
        return view(list);
    }

    @Override @Transactional(readOnly = true) public PriceListView get(UUID id) { return view(require(id)); }
    @Override @Transactional(readOnly = true)
    public List<PriceListView> list() { return lists.findAllByOrderByCodeAsc().stream().map(this::view).toList(); }

    private PriceList require(UUID id) {
        return lists.findById(id).orElseThrow(() -> BusinessException.notFound("PriceList", id));
    }

    private void requireVersion(PriceList list, long expected) {
        if (list.getRowVersion() != expected) {
            throw BusinessException.conflict("price_list.concurrent_update",
                "The Price List was changed by another user; reload it before saving");
        }
    }

    private PriceListView view(PriceList list) {
        return new PriceListView(list.getId(), list.getCode(), list.getName(), list.getStoreId(),
            list.getWebsiteMarketId(), list.getMarketId(), list.getCurrency(), list.getPriceType(),
            list.getPromotionPolicy(), list.getPriority(), list.isFxFallbackEnabled(), list.getValidFrom(),
            list.getValidTo(), list.getStatus(), list.getRowVersion());
    }
}

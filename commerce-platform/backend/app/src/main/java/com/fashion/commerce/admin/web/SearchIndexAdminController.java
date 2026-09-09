package com.fashion.commerce.admin.web;

import com.fashion.commerce.search.api.SearchIndexService;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Rebuilding the index.
 *
 * <p>Needed because the index is a projection with two ways of going empty: seed
 * and migrated data is written by SQL that bypasses the services and emits no
 * events, and a new engine starts with nothing. Outbox replay is not a backfill
 * mechanism, so there has to be a button.
 */
@RestController
@RequestMapping("/admin/v1/search")
class SearchIndexAdminController {

    private final SearchIndexService index;
    private final StaffAudit audit;

    SearchIndexAdminController(SearchIndexService index, StaffAudit audit) {
        this.index = index;
        this.audit = audit;
    }

    @PostMapping("/reindex")
    @Transactional
    Map<String, Integer> reindexAll() {
        int queued = index.reindexAll();
        // A full rebuild changes what every shopper sees, so it is attributed
        // like any other consequential act.
        audit.record("SEARCH_REINDEX_REQUESTED", "SEARCH", "all", Map.of("queued", queued));
        return Map.of("queued", queued);
    }
}

package com.fashion.commerce.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A product's availability in one market.
 *
 * <p>Only ever subtractive: a row can withdraw a product from a market, never
 * introduce one the store has not published. Effective availability is
 * {@code product_store.visible AND NOT withdrawn here} — so a market
 * misconfiguration can hide something that should sell, but can never expose
 * something unreleased.
 *
 * <p>Absence means available, which is what makes markets adoptable one at a
 * time: every product stays as visible as it is today until somebody withdraws
 * it somewhere deliberately.
 */
@Entity
@Table(name = "product_market")
public class ProductMarket {

    @EmbeddedId private ProductMarketId id;

    @Column(name = "available", nullable = false) private boolean available = true;
    @Column(name = "withdrawn_at") private Instant withdrawnAt;
    @Column(name = "withdrawn_by", length = 120) private String withdrawnBy;

    protected ProductMarket() {}

    public ProductMarket(ProductMarketId id) { this.id = id; }

    public ProductMarketId getId() { return id; }
    public boolean isAvailable() { return available; }
    public Instant getWithdrawnAt() { return withdrawnAt; }
    public String getWithdrawnBy() { return withdrawnBy; }

    /** Records who took it out and when — "why is this missing in the UK" needs an answer. */
    public void withdraw(String by, Instant at) {
        this.available = false;
        this.withdrawnBy = by;
        this.withdrawnAt = at;
    }

    public void restore() {
        this.available = true;
        this.withdrawnBy = null;
        this.withdrawnAt = null;
    }
}

package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.util.UUID;

/** An address-book entry. Indian shape: landmark is a real navigational field, not decoration. */
@Entity
@Table(name = "address")
public class Address extends BaseEntity {

    @Column(name = "customer_id", nullable = false) private UUID customerId;

    @Column(name = "label", length = 40)                        private String label;
    @Column(name = "recipient_name", nullable = false, length = 160) private String recipientName;
    @Column(name = "phone",  nullable = false, length = 20)     private String phone;
    @Column(name = "line1",  nullable = false, length = 200)    private String line1;
    @Column(name = "line2",  length = 200)                      private String line2;
    @Column(name = "landmark", length = 120)                    private String landmark;
    @Column(name = "city",   nullable = false, length = 80)     private String city;
    @Column(name = "state",  nullable = false, length = 80)     private String state;
    @Column(name = "postal_code", nullable = false, length = 10) private String postalCode;
    @Column(name = "country", nullable = false, length = 2)     private String country = "IN";

    protected Address() {}

    public Address(UUID customerId, String recipientName, String phone, String line1,
                   String city, String state, String postalCode) {
        this.customerId = customerId;
        this.recipientName = recipientName;
        this.phone = phone;
        this.line1 = line1;
        this.city = city;
        this.state = state;
        this.postalCode = postalCode;
    }

    public UUID getCustomerId() { return customerId; }
    public String getLabel() { return label; }
    public String getRecipientName() { return recipientName; }
    public String getPhone() { return phone; }
    public String getLine1() { return line1; }
    public String getLine2() { return line2; }
    public String getLandmark() { return landmark; }
    public String getCity() { return city; }
    public String getState() { return state; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }

    public Address label(String label)       { this.label = label; return this; }
    public Address line2(String line2)       { this.line2 = line2; return this; }
    public Address landmark(String landmark) { this.landmark = landmark; return this; }
    public Address country(String country)   { this.country = country; return this; }

    public void update(String recipientName, String phone, String line1, String line2,
                       String landmark, String city, String state, String postalCode) {
        this.recipientName = recipientName;
        this.phone = phone;
        this.line1 = line1;
        this.line2 = line2;
        this.landmark = landmark;
        this.city = city;
        this.state = state;
        this.postalCode = postalCode;
    }

    public void update(String recipientName, String phone, String line1, String line2,
                       String landmark, String city, String state, String postalCode,
                       String country) {
        update(recipientName, phone, line1, line2, landmark, city, state, postalCode);
        this.country = country;
    }
}

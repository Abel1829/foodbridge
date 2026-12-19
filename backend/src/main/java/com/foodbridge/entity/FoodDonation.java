package com.foodbridge.entity;

import com.foodbridge.enums.DonationStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "food_donations")
public class FoodDonation{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donor_id", nullable = false)
    private User donor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private FoodCategory category;

    @Column(nullable = false, length = 150)
    private String title;

    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    @Column(nullable = false, length = 30)
    private String unit;

    @Column(name = "pickup_address", nullable = false, length = 255)
    private String pickupAddress;

    @Column(name = "available_until", nullable = false)
    private Instant availableUntil;

    @Column(name = "expiry_or_use_by")
    private Instant expiryOrUseBy;

    @Column(name = "allergen_info")
    private String allergenInfo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DonationStatus status = DonationStatus.AVAILABLE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FoodDonation(){
        // required by JPA
    }

    public FoodDonation(User donor, FoodCategory category, String title, String description, BigDecimal quantity,
                        String unit, String pickupAddress, Instant availableUntil, Instant expiryOrUseBy,
                        String allergenInfo){
        this.donor = donor;
        this.category = category;
        this.title = title;
        this.description = description;
        this.quantity = quantity;
        this.unit = unit;
        this.pickupAddress = pickupAddress;
        this.availableUntil = availableUntil;
        this.expiryOrUseBy = expiryOrUseBy;
        this.allergenInfo = allergenInfo;
    }

    @PrePersist
    void onCreate(){
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate(){
        updatedAt = Instant.now();
    }

    public Long getId(){
        return id;
    }
    public User getDonor(){
        return donor;
    }
    public FoodCategory getCategory(){
        return category;
    }
    public String getTitle(){
        return title;
    }
    public String getDescription(){
        return description;
    }
    public BigDecimal getQuantity(){
        return quantity;
    }
    public String getUnit(){
        return unit;
    }
    public String getPickupAddress(){
        return pickupAddress;
    }
    public Instant getAvailableUntil(){
        return availableUntil;
    }
    public Instant getExpiryOrUseBy(){
        return expiryOrUseBy;
    }
    public String getAllergenInfo(){
        return allergenInfo;
    }
    public DonationStatus getStatus(){
        return status;
    }
    public Instant getCreatedAt(){
        return createdAt;
    }
    public Instant getUpdatedAt(){
        return updatedAt;
    }
}

package com.foodbridge.entity;

import com.foodbridge.enums.RequestStatus;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "donation_requests")
public class DonationRequest{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donation_id", nullable = false)
    private FoodDonation donation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false)
    private User receiver;

    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.PENDING;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DonationRequest(){
        // required by JPA
    }

    public DonationRequest(FoodDonation donation, User receiver, String message){
        this.donation = donation;
        this.receiver = receiver;
        this.message = message;
    }

    @PrePersist
    void onCreate(){
        Instant now = Instant.now();
        requestedAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate(){
        updatedAt = Instant.now();
    }

    public Long getId(){
        return id;
    }
    public FoodDonation getDonation(){
        return donation;
    }
    public User getReceiver(){
        return receiver;
    }
    public String getMessage(){
        return message;
    }
    public RequestStatus getStatus(){
        return status;
    }
    public Instant getRequestedAt(){
        return requestedAt;
    }
    public Instant getUpdatedAt(){
        return updatedAt;
    }
}

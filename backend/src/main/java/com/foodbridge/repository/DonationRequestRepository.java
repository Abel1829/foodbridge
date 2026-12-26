package com.foodbridge.repository;

import com.foodbridge.entity.DonationRequest;
import com.foodbridge.enums.RequestStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface DonationRequestRepository extends JpaRepository<DonationRequest, Long> {

    List<DonationRequest> findByReceiverIdOrderByRequestedAtDesc(Long receiverId);

    List<DonationRequest> findByDonationIdOrderByRequestedAtAsc(Long donationId);

    boolean existsByDonationIdAndReceiverIdAndStatusIn(Long donationId, Long receiverId,
                                                       Collection<RequestStatus> statuses);

    /** Moves every request of one donation from one status to another (used to reject pending requests). */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update DonationRequest r
               set r.status = :to, r.updatedAt = :now
             where r.donation.id = :donationId and r.status = :from
            """)
    int moveAllForDonation(@Param("donationId") Long donationId,
                           @Param("from") RequestStatus from,
                           @Param("to") RequestStatus to,
                           @Param("now") Instant now);

    /**
     * VERSION 6 ONLY, replaced in Version 7. Sets the status WITHOUT checking the old one.
     * Used by the deliberately naive approval.
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DonationRequest r set r.status = :to, r.updatedAt = :now where r.id = :id")
    int forceStatus(@Param("id") Long id, @Param("to") RequestStatus to, @Param("now") Instant now);
}

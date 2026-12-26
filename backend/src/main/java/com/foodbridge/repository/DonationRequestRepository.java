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

    /** Compare-and-set on one request: changes the status only if it still has the expected status. */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update DonationRequest r
               set r.status = :to, r.updatedAt = :now
             where r.id = :id and r.status = :from
            """)
    int transitionIfStatus(@Param("id") Long id,
                           @Param("from") RequestStatus from,
                           @Param("to") RequestStatus to,
                           @Param("now") Instant now);
}

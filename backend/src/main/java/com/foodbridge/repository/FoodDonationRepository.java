package com.foodbridge.repository;

import com.foodbridge.entity.FoodDonation;
import com.foodbridge.enums.DonationStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface FoodDonationRepository extends JpaRepository<FoodDonation, Long>{

    List<FoodDonation> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    /**
     * Compare-and-set: changes the status only if the donation still has the expected status and belongs to the donor.
     * The check and the change are ONE statement, so two callers cannot both succeed.
     *
     * @return 1 if this call changed the row, 0 if it lost (wrong owner, or the status was already different)
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update FoodDonation d
               set d.status = :to, d.updatedAt = :now
             where d.id = :id and d.donor.id = :donorId and d.status = :from
            """)
    int transitionIfOwnerAndStatus(@Param("id") Long id,
                                   @Param("donorId") Long donorId,
                                   @Param("from") DonationStatus from,
                                   @Param("to") DonationStatus to,
                                   @Param("now") Instant now);
}

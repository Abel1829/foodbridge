package com.foodbridge.repository;

import com.foodbridge.entity.FoodDonation;
import com.foodbridge.enums.DonationStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface FoodDonationRepository
        extends JpaRepository<FoodDonation, Long>, JpaSpecificationExecutor<FoodDonation> {

    List<FoodDonation> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    /** Browsing: loads donor and category together to avoid one extra query per row. */
    @Override
    @EntityGraph(attributePaths = {"donor", "category"})
    Page<FoodDonation> findAll(Specification<FoodDonation> spec, Pageable pageable);

    /**
     * Reads a donation and takes a shared row lock (SELECT ... FOR SHARE) until the transaction ends.
     * While a request is being created, no approval or cancellation can change the donation's status, and
     * if one has just committed, this read sees the new status. Needs an active transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select d from FoodDonation d where d.id = :id")
    Optional<FoodDonation> findByIdForShare(@Param("id") Long id);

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

    /**
     * The approval's atomic step (compare-and-set). Reserves the listing ONLY IF it still belongs to the donor,
     * is still AVAILABLE and its deadline has not passed. The check and the change are ONE statement.
     * If another transaction changed the row first, PostgreSQL re-checks the WHERE part after that transaction
     * commits, finds the status different, and this statement changes nothing.
     *
     * @return 1 if this call reserved the listing (it won), 0 if it lost
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update FoodDonation d
               set d.status = :reserved, d.updatedAt = :now
             where d.id = :id and d.donor.id = :donorId
               and d.status = :available and d.availableUntil > :now
            """)
    int reserveIfAvailable(@Param("id") Long id,
                           @Param("donorId") Long donorId,
                           @Param("available") DonationStatus available,
                           @Param("reserved") DonationStatus reserved,
                           @Param("now") Instant now);
}

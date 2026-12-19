package com.foodbridge.service;

import com.foodbridge.dto.DonationCreateRequest;
import com.foodbridge.dto.DonationResponse;
import com.foodbridge.entity.FoodCategory;
import com.foodbridge.entity.FoodDonation;
import com.foodbridge.entity.User;
import com.foodbridge.enums.DonationStatus;
import com.foodbridge.enums.Role;
import com.foodbridge.exception.ConflictException;
import com.foodbridge.exception.ForbiddenOperationException;
import com.foodbridge.exception.InvalidRequestException;
import com.foodbridge.exception.ResourceNotFoundException;
import com.foodbridge.repository.FoodCategoryRepository;
import com.foodbridge.repository.FoodDonationRepository;
import com.foodbridge.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DonationService{

    private static final Logger log = LoggerFactory.getLogger(DonationService.class);

    private final FoodDonationRepository donations;
    private final FoodCategoryRepository categories;
    private final UserRepository users;

    public DonationService(FoodDonationRepository donations, FoodCategoryRepository categories, UserRepository users){
        this.donations = donations;
        this.categories = categories;
        this.users = users;
    }

    @Transactional
    public DonationResponse create(String email, DonationCreateRequest request){
        User donor = requireUser(email);
        if (donor.getRole() != Role.DONOR){
            throw new ForbiddenOperationException("Only donors can create listings.");
        }
        FoodCategory category = categories.findById(request.categoryId())
                .orElseThrow(() -> new InvalidRequestException("categoryId", "Unknown category."));
        if (request.expiryOrUseBy() != null && request.availableUntil().isAfter(request.expiryOrUseBy())){
            throw new InvalidRequestException("availableUntil",
                    "The collection deadline cannot be after the expiry date.");
        }
        FoodDonation donation = new FoodDonation(
                donor, category,
                request.title().trim(),
                blankToNull(request.description()),
                request.quantity(),
                request.unit().trim(),
                request.pickupAddress().trim(),
                request.availableUntil(),
                request.expiryOrUseBy(),
                request.allergenInfo().trim());
        FoodDonation saved = donations.saveAndFlush(donation);
        log.info("Donation created id={} donorId={}", saved.getId(), donor.getId());
        return toResponse(saved, Instant.now());
    }

    @Transactional(readOnly = true)
    public List<DonationResponse> mine(String email){
        User donor = requireUser(email);
        Instant now = Instant.now();
        return donations.findByDonorIdOrderByCreatedAtDesc(donor.getId()).stream()
                .map(d -> toResponse(d, now))
                .toList();
    }

    /**
     * The owner sees their listing in any state. Everyone else sees it only while it is AVAILABLE and before its
     * deadline; otherwise the answer is "not found", so nothing is revealed about a withdrawn or reserved listing.
     */
    @Transactional(readOnly = true)
    public DonationResponse get(String email, Long id){
        User viewer = requireUser(email);
        FoodDonation donation = donations.findById(id).orElseThrow(ResourceNotFoundException::new);
        Instant now = Instant.now();
        boolean owner = donation.getDonor().getId().equals(viewer.getId());
        boolean openToOthers = donation.getStatus() == DonationStatus.AVAILABLE
                && donation.getAvailableUntil().isAfter(now);
        if (!owner && !openToOthers) {
            throw new ResourceNotFoundException();
        }
        return toResponse(donation, now);
    }

    /**
     * Cancel an AVAILABLE listing that belongs to the caller. The status change is a compare-and-set, so a cancel
     * that races with another cancel (or, later, with an approval) has exactly one winner.
     */
    @Transactional
    public DonationResponse cancel(String email, Long id){
        User donor = requireUser(email);
        FoodDonation donation = donations.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (!donation.getDonor().getId().equals(donor.getId())){
            throw new ForbiddenOperationException("You can only cancel your own listings.");
        }
        Instant now = Instant.now();
        int changed = donations.transitionIfOwnerAndStatus(
                id, donor.getId(), DonationStatus.AVAILABLE, DonationStatus.CANCELLED, now);
        if (changed == 0){
            throw new ConflictException("Only an AVAILABLE listing can be cancelled.");
        }
        log.info("Donation cancelled id={} donorId={}", id, donor.getId());
        FoodDonation updated = donations.findById(id).orElseThrow(ResourceNotFoundException::new);
        return toResponse(updated, now);
    }

    // ----- helpers

    private User requireUser(String email){
        return users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
    }

    private DonationResponse toResponse(FoodDonation d, Instant now){
        User donor = d.getDonor();
        String donorName = donor.getOrganizationName() != null ? donor.getOrganizationName() : donor.getFullName();
        boolean expired = d.getStatus() == DonationStatus.AVAILABLE && !d.getAvailableUntil().isAfter(now);
        return new DonationResponse(
                d.getId(), d.getTitle(), d.getDescription(),
                d.getCategory().getId(), d.getCategory().getName(),
                d.getQuantity(), d.getUnit(), d.getPickupAddress(),
                d.getAvailableUntil(), d.getExpiryOrUseBy(), d.getAllergenInfo(),
                d.getStatus(), expired, donorName, d.getCreatedAt());
    }

    private static String blankToNull(String value){
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}

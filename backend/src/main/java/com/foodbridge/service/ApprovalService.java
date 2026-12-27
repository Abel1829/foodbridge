package com.foodbridge.service;

import com.foodbridge.dto.RequestResponse;
import com.foodbridge.entity.DonationRequest;
import com.foodbridge.entity.FoodDonation;
import com.foodbridge.entity.User;
import com.foodbridge.enums.DonationStatus;
import com.foodbridge.enums.RequestStatus;
import com.foodbridge.enums.Role;
import com.foodbridge.exception.ConflictException;
import com.foodbridge.exception.ForbiddenOperationException;
import com.foodbridge.exception.ResourceNotFoundException;
import com.foodbridge.repository.DonationRequestRepository;
import com.foodbridge.repository.FoodDonationRepository;
import com.foodbridge.repository.UserRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Approving a request: the donor picks exactly one request for a listing.
 *
 * VERSION 7: the decision is made by ONE conditional UPDATE on the listing (compare-and-set).
 * The reads at the top only give early, clear error messages. Correctness does not depend on them:
 * if two approvals pass the reads together, the database lets exactly one of them change the listing.
 *
 * Invariant: a listing is RESERVED if and only if exactly one request is APPROVED and no other request is
 * APPROVED or PENDING. All three writes happen in one transaction, so a failure leaves nothing half done.
 */
@Service
public class ApprovalService {

    private static final Logger log = LoggerFactory.getLogger(ApprovalService.class);

    private final DonationRequestRepository requests;
    private final FoodDonationRepository donations;
    private final UserRepository users;
    private final ApprovalHook hook;

    public ApprovalService(DonationRequestRepository requests, FoodDonationRepository donations,
                           UserRepository users, ApprovalHook hook) {
        this.requests = requests;
        this.donations = donations;
        this.users = users;
        this.hook = hook;
    }

    @Transactional
    public RequestResponse approve(String email, Long requestId) {
        User donor = requireUser(email);
        if (donor.getRole() != Role.DONOR) {
            throw new ForbiddenOperationException("Only donors can approve requests.");
        }
        DonationRequest request = requests.findById(requestId).orElseThrow(ResourceNotFoundException::new);
        FoodDonation donation = request.getDonation();
        if (!donation.getDonor().getId().equals(donor.getId())) {
            throw new ForbiddenOperationException("You can only approve requests for your own listings.");
        }

        // ---- early exit (reads): gives clear messages, is NOT what keeps the data correct ----
        Instant now = Instant.now();
        if (request.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only a PENDING request can be approved.");
        }
        if (donation.getStatus() != DonationStatus.AVAILABLE || !donation.getAvailableUntil().isAfter(now)) {
            throw new ConflictException("This listing is no longer available.");
        }

        hook.afterCheck();   // tests make approvals meet here; does nothing in production

        // ---- ATOMIC BOUNDARY: one statement decides the winner ----
        Long donationId = donation.getId();
        int reserved = donations.reserveIfAvailable(donationId, donor.getId(),
                DonationStatus.AVAILABLE, DonationStatus.RESERVED, now);
        if (reserved == 0) {
            throw new ConflictException("This listing is no longer available.");
        }

        // ---- the rest happens only for the winner, in the same transaction ----
        int approved = requests.transitionIfStatus(requestId, RequestStatus.PENDING, RequestStatus.APPROVED, now);
        if (approved == 0) {
            // The request changed after the early check. Throwing rolls back the change to the listing too.
            throw new ConflictException("Only a PENDING request can be approved.");
        }
        int rejected = requests.moveAllForDonation(donationId, RequestStatus.PENDING, RequestStatus.REJECTED, now);
        log.info("Request approved id={} donationId={} donorId={} rejectedOthers={}",
                requestId, donationId, donor.getId(), rejected);

        DonationRequest updated = requests.findById(requestId).orElseThrow(ResourceNotFoundException::new);
        return DonationRequestService.toResponse(updated);
    }

    private User requireUser(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
    }
}

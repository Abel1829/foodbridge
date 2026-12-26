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
 * VERSION 6: THIS IMPLEMENTATION IS DELIBERATELY NAIVE. It reads the state, decides, and then writes without
 * checking again (check-then-act). Two approvals that arrive together can both pass the check. The tests in
 * ApprovalIntegrationTest show what that does. Version 7 replaces the writes with one compare-and-set statement.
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

        // ---- THE CHECK (a read) ----
        Instant now = Instant.now();
        if (request.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only a PENDING request can be approved.");
        }
        if (donation.getStatus() != DonationStatus.AVAILABLE || !donation.getAvailableUntil().isAfter(now)) {
            throw new ConflictException("This listing is no longer available.");
        }

        hook.afterCheck();   // tests make two approvals meet here; does nothing in production

        // ---- THE ACT (writes that do not check the old state again) ----
        Long donationId = donation.getId();
        donations.forceStatus(donationId, DonationStatus.RESERVED, now);
        requests.forceStatus(requestId, RequestStatus.APPROVED, now);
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

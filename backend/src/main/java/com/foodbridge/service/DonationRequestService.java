package com.foodbridge.service;

import com.foodbridge.dto.DonorRequestResponse;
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
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DonationRequestService {

    private static final Logger log = LoggerFactory.getLogger(DonationRequestService.class);
    /** A receiver may not hold two requests in these states for the same donation (also a database index). */
    private static final Set<RequestStatus> LIVE = Set.of(RequestStatus.PENDING, RequestStatus.APPROVED, RequestStatus.COMPLETED);

    private final DonationRequestRepository requests;
    private final FoodDonationRepository donations;
    private final UserRepository users;

    public DonationRequestService(DonationRequestRepository requests, FoodDonationRepository donations,
                                  UserRepository users) {
        this.requests = requests;
        this.donations = donations;
        this.users = users;
    }

    @Transactional
    public RequestResponse create(String email, Long donationId, String message) {
        User receiver = requireUser(email);
        if (receiver.getRole() != Role.RECEIVER) {
            throw new ForbiddenOperationException("Only receivers can request a donation.");
        }
        // Shared lock: the donation's status cannot change until this transaction ends.
        FoodDonation donation = donations.findByIdForShare(donationId).orElseThrow(ResourceNotFoundException::new);
        if (donation.getDonor().getId().equals(receiver.getId())) {
            throw new ForbiddenOperationException("You cannot request your own donation.");
        }
        Instant now = Instant.now();
        if (donation.getStatus() != DonationStatus.AVAILABLE || !donation.getAvailableUntil().isAfter(now)) {
            throw new ConflictException("This listing is no longer available.");
        }
        if (requests.existsByDonationIdAndReceiverIdAndStatusIn(donationId, receiver.getId(), LIVE)) {
            throw new ConflictException("You already have a request for this listing.");
        }
        DonationRequest saved = requests.saveAndFlush(
                new DonationRequest(donation, receiver, blankToNull(message)));
        log.info("Request created id={} donationId={} receiverId={}", saved.getId(), donationId, receiver.getId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> mine(String email) {
        User receiver = requireUser(email);
        return requests.findByReceiverIdOrderByRequestedAtDesc(receiver.getId()).stream()
                .map(DonationRequestService::toResponse)
                .toList();
    }

    /** The donor of a listing sees every request for it, oldest first. Nobody else may. */
    @Transactional(readOnly = true)
    public List<DonorRequestResponse> forDonation(String email, Long donationId) {
        User donor = requireUser(email);
        FoodDonation donation = donations.findById(donationId).orElseThrow(ResourceNotFoundException::new);
        if (!donation.getDonor().getId().equals(donor.getId())) {
            throw new ForbiddenOperationException("You can only see requests for your own listings.");
        }
        return requests.findByDonationIdOrderByRequestedAtAsc(donationId).stream()
                .map(DonationRequestService::toDonorResponse)
                .toList();
    }

    private User requireUser(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
    }

    /** Needs an open session (the donation is loaded lazily). The pickup address is shown only once APPROVED. */
    static RequestResponse toResponse(DonationRequest r) {
        FoodDonation d = r.getDonation();
        String pickup = r.getStatus() == RequestStatus.APPROVED ? d.getPickupAddress() : null;
        return new RequestResponse(r.getId(), d.getId(), d.getTitle(), d.getStatus(), r.getStatus(),
                r.getMessage(), r.getRequestedAt(), r.getUpdatedAt(), pickup);
    }

    private static DonorRequestResponse toDonorResponse(DonationRequest r) {
        User receiver = r.getReceiver();
        String name = receiver.getOrganizationName() != null ? receiver.getOrganizationName() : receiver.getFullName();
        return new DonorRequestResponse(r.getId(), name, r.getMessage(), r.getStatus(), r.getRequestedAt());
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}

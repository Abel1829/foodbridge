package com.foodbridge.controller;

import com.foodbridge.dto.RequestCreateRequest;
import com.foodbridge.dto.RequestResponse;
import com.foodbridge.service.DonationRequestService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DonationRequestController{

    private final DonationRequestService requestService;

    public DonationRequestController(DonationRequestService requestService){
        this.requestService = requestService;
    }

    @PostMapping("/donations/{id}/requests")
    public ResponseEntity<RequestResponse> create(@PathVariable Long id,
                                                  @Valid @RequestBody(required = false) RequestCreateRequest body,
                                                  Authentication authentication){
        String message = body == null ? null : body.message();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requestService.create(authentication.getName(), id, message));
    }

    @GetMapping("/requests/mine")
    public List<RequestResponse> mine(Authentication authentication){
        return requestService.mine(authentication.getName());
    }
}

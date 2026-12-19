package com.foodbridge.controller;

import com.foodbridge.dto.DonationCreateRequest;
import com.foodbridge.dto.DonationResponse;
import com.foodbridge.service.DonationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/donations")
public class DonationController{

    private final DonationService donationService;

    public DonationController(DonationService donationService){
        this.donationService = donationService;
    }

    @PostMapping
    public ResponseEntity<DonationResponse> create(@Valid @RequestBody DonationCreateRequest request, Authentication authentication){
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(donationService.create(authentication.getName(), request));
    }

    @GetMapping("/mine")
    public List<DonationResponse> mine(Authentication authentication){
        return donationService.mine(authentication.getName());
    }

    @GetMapping("/{id}")
    public DonationResponse get(@PathVariable Long id, Authentication authentication){
        return donationService.get(authentication.getName(), id);
    }

    @PatchMapping("/{id}/cancel")
    public DonationResponse cancel(@PathVariable Long id, Authentication authentication){
        return donationService.cancel(authentication.getName(), id);
    }
}

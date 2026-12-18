package com.foodbridge.service;

import com.foodbridge.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Lets Spring Security find a user by email and read the stored password hash and role. */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public CustomUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        com.foodbridge.entity.User user = users.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No user with this email"));
        return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())      // becomes authority ROLE_DONOR or ROLE_RECEIVER
                .disabled(!user.isActive())
                .build();
    }
}

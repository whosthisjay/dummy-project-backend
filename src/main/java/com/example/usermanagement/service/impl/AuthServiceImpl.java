package com.example.usermanagement.service.impl;

import com.example.usermanagement.dto.AuthResponse;
import com.example.usermanagement.dto.LoginRequest;
import com.example.usermanagement.dto.RegisterRequest;
import com.example.usermanagement.dto.UserResponse;
import com.example.usermanagement.entity.RefreshToken;
import com.example.usermanagement.entity.User;
import com.example.usermanagement.exception.DuplicateResourceException;
import com.example.usermanagement.exception.ResourceNotFoundException;
import com.example.usermanagement.repository.UserRepository;
import com.example.usermanagement.security.CustomUserDetailsService;
import com.example.usermanagement.security.JwtService;
import com.example.usermanagement.service.AuthService;
import com.example.usermanagement.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        String normalizedMobile = request.getMobile().trim();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("Email is already registered: " + normalizedEmail);
        }
        if (userRepository.existsByMobile(normalizedMobile)) {
            throw new DuplicateResourceException("Mobile number is already registered: " + normalizedMobile);
        }

        User user = new User(
                request.getName().trim(),
                normalizedEmail,
                normalizedMobile,
                passwordEncoder.encode(request.getPassword()),
                request.getState().trim(),
                request.getCountry().trim(),
                request.getHobbies()
        );

        User savedUser = userRepository.save(user);
        return issueTokenPair(savedUser);
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
        );

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + normalizedEmail));

        return issueTokenPair(user);
    }

    @Override
    @Transactional
    public AuthResponse refreshAccessToken(String refreshTokenValue) {
        RefreshToken existingToken = refreshTokenService.verifyRefreshToken(refreshTokenValue);
        User user = existingToken.getUser();

        // Rotate refresh token: revoke the old one and issue a new pair
        refreshTokenService.revokeToken(existingToken);

        return issueTokenPair(user);
    }

    @Override
    @Transactional
    public void logout(String refreshTokenValue) {
        refreshTokenService.revokeTokenByValue(refreshTokenValue);
    }

    private AuthResponse issueTokenPair(User user) {
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
        String accessToken = jwtService.generateAccessToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        refreshTokenService.saveRefreshToken(user, refreshToken);

        long expiresInSeconds = jwtService.getAccessExpirationMs() / 1000;
        return new AuthResponse(accessToken, refreshToken, expiresInSeconds, UserResponse.fromEntity(user));
    }
}

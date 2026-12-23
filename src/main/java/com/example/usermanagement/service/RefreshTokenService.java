package com.example.usermanagement.service;

import com.example.usermanagement.entity.RefreshToken;
import com.example.usermanagement.entity.User;

public interface RefreshTokenService {

    RefreshToken saveRefreshToken(User user, String token);

    RefreshToken verifyRefreshToken(String token);

    void revokeToken(RefreshToken refreshToken);

    void revokeTokenByValue(String token);

    void deleteAllByUser(User user);
}

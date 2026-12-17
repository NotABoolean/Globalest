package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.User;
import java.time.Instant;

public interface AccessTokenIssuer {
    IssuedToken issueAccessToken(User user, Instant now);
}

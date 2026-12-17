package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.User;
import java.util.UUID;

public interface GetUserProfileUseCase {
    User getById(UUID userId);
}

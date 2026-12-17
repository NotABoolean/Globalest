package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.Role;

public record RegisterUserCommand(
        String username,
        String firstName,
        String lastName,
        String secondLastName,
        Email email,
        Password rawPassword,
        Role role
) {}

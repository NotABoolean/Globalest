package com.sebas.globalest.user.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;

import java.time.Instant;
import java.util.UUID;

public class UserTestDataBuilder {

    private UUID id = UuidV7.generate();
    private String username = "sebas_travel";
    private String firstName = "Sebastián";
    private String lastName = "Tovar";
    private String secondLastName = "García";
    private Email email = new Email("sebas@globalest.com");
    private PasswordHash passwordHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$fakehash");
    private Role role = Role.TRAVELER;
    private String companyName = null;
    private String photo = null;
    private Instant createdOn = Instant.parse("2026-11-01T10:00:00Z");
    private Instant updatedOn = Instant.parse("2026-11-01T10:00:00Z");

    private UserTestDataBuilder() {}

    public static UserTestDataBuilder aUser() {
        return new UserTestDataBuilder();
    }

    public UserTestDataBuilder withId(UUID id) {
        this.id = id;
        return this;
    }

    public UserTestDataBuilder withUsername(String username) {
        this.username = username;
        return this;
    }

    public UserTestDataBuilder withFirstName(String firstName) {
        this.firstName = firstName;
        return this;
    }

    public UserTestDataBuilder withLastName(String lastName) {
        this.lastName = lastName;
        return this;
    }

    public UserTestDataBuilder withEmail(Email email) {
        this.email = email;
        return this;
    }

    public UserTestDataBuilder withPasswordHash(PasswordHash passwordHash) {
        this.passwordHash = passwordHash;
        return this;
    }

    public UserTestDataBuilder withRole(Role role) {
        this.role = role;
        return this;
    }

    public UserTestDataBuilder withCompanyName(String companyName) {
        this.companyName = companyName;
        return this;
    }

    public UserTestDataBuilder asCompany(String companyName) {
        this.role = Role.COMPANY;
        this.companyName = companyName;
        return this;
    }

    public UserTestDataBuilder withPhoto(String photo) {
        this.photo = photo;
        return this;
    }

    public User build() {
        return new User(
                id, username, firstName, lastName, secondLastName,
                email, passwordHash, role, companyName, photo, createdOn, updatedOn
        );
    }
}

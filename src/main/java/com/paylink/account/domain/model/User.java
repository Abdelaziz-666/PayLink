package com.paylink.account.domain.model;

import com.paylink.account.domain.enums.AccountStatus;
import com.paylink.shared.domain.enums.SharedEnums.UserRole;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public class User {

    private static final Pattern EGYPT_PHONE_PATTERN = Pattern.compile("^01[0125][0-9]{8}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UUID userId;
    private final String firstName;
    private final String lastName;
    private final String phoneNumber;
    private final String email;
    private final String passwordHash;
    private final UserRole role;
    private AccountStatus accountStatus;
    private final Instant createdAt;

    public User(
            UUID userId,
            String firstName,
            String lastName,
            String phoneNumber,
            String email,
            String passwordHash,
            UserRole role,
            AccountStatus accountStatus,
            Instant createdAt
    ) {
        this.userId = Objects.requireNonNull(userId, "userId cannot be null");
        this.firstName = requireNonBlank(firstName, "firstName");
        this.lastName = requireNonBlank(lastName, "lastName");
        this.phoneNumber = validatePhone(phoneNumber);
        this.email = validateEmail(email);
        this.passwordHash = requireNonBlank(passwordHash, "passwordHash");
        this.role = Objects.requireNonNull(role, "role cannot be null");
        this.accountStatus = Objects.requireNonNull(accountStatus, "accountStatus cannot be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt cannot be null");
    }

    public static User registerCustomer(
            UUID userId,
            String firstName,
            String lastName,
            String phoneNumber,
            String email,
            String passwordHash,
            Instant createdAt
    ) {
        return new User(
                userId,
                firstName,
                lastName,
                phoneNumber,
                email,
                passwordHash,
                UserRole.CUSTOMER,
                AccountStatus.ACTIVE,
                createdAt
        );
    }

    public void block() {
        this.accountStatus = AccountStatus.BLOCKED;
    }

    public void unblock() {
        this.accountStatus = AccountStatus.ACTIVE;
    }

    public boolean isBlocked() {
        return this.accountStatus == AccountStatus.BLOCKED;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return value.trim();
    }

    private static String validatePhone(String phone) {
        String clean = requireNonBlank(phone, "phoneNumber");
        if (!EGYPT_PHONE_PATTERN.matcher(clean).matches()) {
            throw new IllegalArgumentException("Invalid Egyptian mobile number: " + phone);
        }
        return clean;
    }

    private static String validateEmail(String email) {
        String clean = requireNonBlank(email, "email").toLowerCase();
        if (!EMAIL_PATTERN.matcher(clean).matches()) {
            throw new IllegalArgumentException("Invalid email address: " + email);
        }
        return clean;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
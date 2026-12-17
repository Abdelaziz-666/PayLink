package com.paylink.unit.account;

import com.paylink.account.domain.enums.AccountStatus;
import com.paylink.account.domain.model.CustomerProfile;
import com.paylink.account.domain.model.User;
import com.paylink.account.domain.service.VerificationUpgradePolicy;
import com.paylink.shared.domain.enums.SharedEnums.UserRole;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccountVerificationDomainTest {

    private final VerificationUpgradePolicy upgradePolicy = new VerificationUpgradePolicy();

    @Test
    void shouldRegisterCustomerWithBasicLevelAnd5000EgpDailyLimit() {
        User user = User.registerCustomer(
                UUID.randomUUID(),
                "Abdelaziz",
                "Ahmed",
                "01012345678",
                "abdelaziz@paylink.eg",
                "hashed_secret_123",
                Instant.now()
        );
        CustomerProfile profile = CustomerProfile.createBasic(user.getUserId());

        assertEquals(UserRole.CUSTOMER, user.getRole());
        assertEquals(AccountStatus.ACTIVE, user.getAccountStatus());
        assertEquals(VerificationLevel.BASIC, profile.getVerificationLevel());
        assertEquals(Money.ofEgp("5000.00"), profile.getDailyLimit());
        assertEquals(0, profile.getLimitExceededCount());
    }

    @Test
    void shouldRejectInvalidRegistrationData() {
        assertThrows(IllegalArgumentException.class, () ->
                User.registerCustomer(UUID.randomUUID(), "Ali", "Hassan", "12345", "ali@paylink.eg", "hash", Instant.now())
        );
        assertThrows(IllegalArgumentException.class, () ->
                User.registerCustomer(UUID.randomUUID(), "Ali", "Hassan", "01012345678", "invalid-email", "hash", Instant.now())
        );
    }

    @Test
    void shouldUpgradeToVerifiedWhenAllCompletedPaymentsAreViaMobileApp() {
        CustomerProfile profile = CustomerProfile.createBasic(UUID.randomUUID());

        // Zero completed payments must NOT trigger upgrade (Assumption A-01)
        assertFalse(upgradePolicy.evaluateAndApply(profile, 25, true, Money.ofEgp("30000.00"), Instant.now()));
        assertEquals(VerificationLevel.BASIC, profile.getVerificationLevel());

        // At least 1 completed payment and all via mobile app -> upgrades to VERIFIED (30,000 EGP)
        boolean upgraded = upgradePolicy.evaluateAndApply(profile, 26, true, Money.ofEgp("30000.00"), Instant.now());
        assertTrue(upgraded);
        assertEquals(VerificationLevel.VERIFIED, profile.getVerificationLevel());
        assertEquals(Money.ofEgp("30000.00"), profile.getDailyLimit());
        assertNotNull(profile.getVerifiedAt());
    }

    @Test
    void shouldUpgradeToVerifiedOnlyAfterExceedingLimitMoreThanFiveTimes() {
        CustomerProfile profile = CustomerProfile.createBasic(UUID.randomUUID());

        // 5 limit breaches -> still BASIC (Assumption A-02: more than 5 times = at least 6)
        for (int i = 0; i < 5; i++) {
            profile.recordLimitExceeded();
        }
        assertFalse(upgradePolicy.evaluateAndApply(profile, 2, false, Money.ofEgp("30000.00"), Instant.now()));
        assertEquals(VerificationLevel.BASIC, profile.getVerificationLevel());
        assertEquals(Money.ofEgp("5000.00"), profile.getDailyLimit());

        // 6th limit breach -> upgrades to VERIFIED
        profile.recordLimitExceeded();
        assertTrue(upgradePolicy.evaluateAndApply(profile, 2, false, Money.ofEgp("30000.00"), Instant.now()));
        assertEquals(VerificationLevel.VERIFIED, profile.getVerificationLevel());
        assertEquals(Money.ofEgp("30000.00"), profile.getDailyLimit());
    }

    @Test
    void shouldBlockAndUnblockUserAccount() {
        User user = User.registerCustomer(
                UUID.randomUUID(), "Mona", "Sami", "01122334455", "mona@paylink.eg", "hash", Instant.now()
        );
        user.block();
        assertTrue(user.isBlocked());

        user.unblock();
        assertFalse(user.isBlocked());
        assertEquals(AccountStatus.ACTIVE, user.getAccountStatus());
    }
    @Test
    void shouldEnforceDailySpendingLimitAndManageAgentProfileState() {
        CustomerProfile profile = CustomerProfile.createBasic(UUID.randomUUID());

        assertTrue(profile.canSpendToday(Money.ofEgp("4000.00"), Money.ofEgp("1000.00")));
        assertFalse(profile.canSpendToday(Money.ofEgp("4000.00"), Money.ofEgp("1000.01")));

        var agent = new com.paylink.account.domain.model.AgentProfile(
                UUID.randomUUID(), "TERM-CAIRO-01", true, Instant.now()
        );
        assertTrue(agent.isActive());
        agent.deactivate();
        assertFalse(agent.isActive());
        agent.activate();
        assertTrue(agent.isActive());
    }
}
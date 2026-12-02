package com.paylink.wallet.api.dto;

import java.util.UUID;

public record LedgerVerificationResponse(UUID walletId, boolean ledgerBalanced) {}
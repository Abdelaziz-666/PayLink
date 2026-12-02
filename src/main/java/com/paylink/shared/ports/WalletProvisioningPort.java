package com.paylink.shared.ports;

import com.paylink.shared.domain.enums.SharedEnums.WalletType;

import java.util.UUID;

public interface WalletProvisioningPort {

    UUID createWallet(UUID userId, WalletType walletType);
}
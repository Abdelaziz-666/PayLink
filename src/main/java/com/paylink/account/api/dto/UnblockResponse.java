// 6. UnblockResponse.java
package com.paylink.account.api.dto;

import java.util.UUID;

public record UnblockResponse(UUID userId, String status) {}
// CustomerAccountController.java
package com.paylink.account.api;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.CustomerAccountDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts/customers")
public class CustomerAccountController {

    private final AuthService authService;

    public CustomerAccountController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/{customerId}")
    public ResponseEntity<CustomerAccountDetails> getCustomerAccount(@PathVariable UUID customerId) {
        return ResponseEntity.ok(authService.getCustomerAccount(customerId));
    }
}
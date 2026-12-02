// AuthController.java
package com.paylink.account.api;

import com.paylink.account.api.dto.LoginRequest;
import com.paylink.account.api.dto.RegisterAgentRequest;
import com.paylink.account.api.dto.RegisterCustomerRequest;
import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.AuthenticatedUser;
import com.paylink.account.application.AuthService.RegisteredAgentResult;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register/customer")
    public ResponseEntity<RegisteredCustomerResult> registerCustomer(@Valid @RequestBody RegisterCustomerRequest req) {
        RegisteredCustomerResult result = authService.registerCustomer(
                req.firstName(), req.lastName(), req.phoneNumber(), req.email(), req.password()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/register/agent")
    public ResponseEntity<RegisteredAgentResult> registerAgent(@Valid @RequestBody RegisterAgentRequest req) {
        RegisteredAgentResult result = authService.registerAgent(
                req.firstName(), req.lastName(), req.phoneNumber(), req.email(), req.password(), req.terminalCode()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthenticatedUser> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.authenticate(req.emailOrPhone(), req.password()));
    }
}
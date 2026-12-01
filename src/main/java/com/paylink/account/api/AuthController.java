package com.paylink.account.api;

import com.paylink.account.api.AccountDtos.LoginRequest;
import com.paylink.account.api.AccountDtos.RegisterAgentRequest;
import com.paylink.account.api.AccountDtos.RegisterCustomerRequest;
import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.AuthenticatedUser;
import com.paylink.account.application.AuthService.RegisteredAgentResult;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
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
    public ResponseEntity<RegisteredCustomerResult> registerCustomer(@RequestBody RegisterCustomerRequest req) {
        RegisteredCustomerResult result = authService.registerCustomer(
                req.firstName(), req.lastName(), req.phoneNumber(), req.email(), req.password()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/register/agent")
    public ResponseEntity<RegisteredAgentResult> registerAgent(@RequestBody RegisterAgentRequest req) {
        RegisteredAgentResult result = authService.registerAgent(
                req.firstName(), req.lastName(), req.phoneNumber(), req.email(), req.password(), req.terminalCode()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthenticatedUser> login(@RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.authenticate(req.emailOrPhone(), req.password()));
    }
}
package com.sentinal.auth.controller;

import com.sentinal.auth.dto.Login;
import com.sentinal.auth.dto.Register;
import com.sentinal.auth.dto.Response;
import com.sentinal.auth.service.AuthService;
import com.sentinal.auth.service.OAuth2ExchangeCodeStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController
{
    private final AuthService authService;
    private final OAuth2ExchangeCodeStore exchangeCodeStore;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrations;

    @Autowired
    public AuthController(
            AuthService authService,
            OAuth2ExchangeCodeStore exchangeCodeStore,
            ObjectProvider<ClientRegistrationRepository> clientRegistrations
    ) {
        this.authService = authService;
        this.exchangeCodeStore = exchangeCodeStore;
        this.clientRegistrations = clientRegistrations;
    }

    @GetMapping("/test")
    public String test()
    {
        return "Auth OK";
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Register register)
    {
        return ResponseEntity.ok(authService.register(register));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Login login)
    {

        return ResponseEntity.ok(authService.login(login));
    }

    @GetMapping("/providers")
    public Map<String, Object> providers()
    {
        boolean googleEnabled = clientRegistrations != null && clientRegistrations.getIfAvailable() != null;
        return Map.of("googleEnabled", googleEnabled);
    }

    @PostMapping("/oauth2/exchange")
    public ResponseEntity<Response> exchangeOAuth2Code(@RequestBody Map<String, String> payload)
    {
        String code = payload == null ? null : payload.get("code");
        Response response = exchangeCodeStore.consumeCode(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid or expired Google sign-in code"
                ));
        return ResponseEntity.ok(response);
    }
}

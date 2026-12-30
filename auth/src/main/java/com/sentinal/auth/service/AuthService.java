package com.sentinal.auth.service;

import com.sentinal.auth.dto.Login;
import com.sentinal.auth.dto.Register;
import com.sentinal.auth.dto.Response;
import com.sentinal.auth.model.User;
import com.sentinal.auth.repository.UserRepository;
import com.sentinal.auth.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService
{
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final PwnedPasswordService pwnedPasswordService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this(userRepository, passwordEncoder, jwtUtil, null);
    }

    @Autowired
    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            PwnedPasswordService pwnedPasswordService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.pwnedPasswordService = pwnedPasswordService;
    }

    public Response register(Register request)
    {
        if(userRepository.existsByEmail(request.getEmail()))
        {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User already exists");
        }
        if (pwnedPasswordService != null && pwnedPasswordService.isCompromised(request.getPassword()))
        {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password has appeared in a known data breach. Choose a stronger password."
            );
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setUsername(request.getEmail());
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole("USER");

        user = userRepository.save(user);

        String token = jwtUtil.generateToken(
                user.getEmail(),
                user.getId(),
                user.getFirstName(),
                user.getRole()
        );

        return new Response(token, user.getEmail(), user.getFirstName(),user.getId());
    }

    public Response login(Login request)
    {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        if (user.getPassword() == null || user.getPassword().isBlank())
        {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "This account uses Google Sign-In. Please continue with Google."
            );
        }

        if(!passwordEncoder.matches(request.getPassword(), user.getPassword()))
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
        }

        return issueResponse(user);
    }

    public Response authenticateGoogleUser(
            String providerUserId,
            String email,
            boolean emailVerified,
            String firstName,
            String lastName
    ) {
        if (email == null || email.isBlank() || !emailVerified) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A verified Google email address is required");
        }
        String normalizedEmail = email.trim().toLowerCase();
        User user = (providerUserId != null && !providerUserId.isBlank()
                ? userRepository.findByAuthProviderAndProviderUserId("GOOGLE", providerUserId)
                : java.util.Optional.<User>empty())
                .or(() -> userRepository.findByEmail(normalizedEmail))
                .orElseGet(User::new);

        if (user.getId() == null) {
            user.setEmail(normalizedEmail);
            user.setUsername(normalizedEmail);
            user.setFirstName(firstName != null && !firstName.isBlank() ? firstName.trim() : fallbackFirstName(normalizedEmail));
            user.setLastName(lastName != null && !lastName.isBlank() ? lastName.trim() : null);
            user.setPassword(null);
            user.setRole("USER");
            user.setAuthProvider("GOOGLE");
            user.setProviderUserId(providerUserId);
            user = userRepository.save(user);
        } else if (user.getProviderUserId() == null && providerUserId != null && !providerUserId.isBlank()) {
            user.setProviderUserId(providerUserId);
            if ("LOCAL".equals(user.getAuthProvider()) && (user.getPassword() == null || user.getPassword().isBlank())) {
                user.setAuthProvider("GOOGLE");
            }
            user = userRepository.save(user);
        }

        return issueResponse(user);
    }

    private Response issueResponse(User user) {
        String token = jwtUtil.generateToken(
                user.getEmail(),
                user.getId(),
                user.getFirstName(),
                user.getRole()
        );
        return new Response(token, user.getEmail(), user.getFirstName(), user.getId());
    }

    private String fallbackFirstName(String email) {
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : "Operator";
    }
}

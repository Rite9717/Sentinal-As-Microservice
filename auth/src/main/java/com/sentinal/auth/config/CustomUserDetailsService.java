package com.sentinal.auth.config;

import com.sentinal.auth.model.User;
import com.sentinal.auth.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CustomUserDetailsService implements UserDetailsService
{

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository)
    {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException
    {
        Optional<User> optional = userRepository.findByEmail(email);
        User user = optional.orElseThrow(() -> new UsernameNotFoundException("User not found with this email"));
        String encodedPassword = user.getPassword() != null ? user.getPassword() : "";
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getUsername())
                .password(encodedPassword)
                .roles("USER")
                .build();
    }
}

package com.iacademy.cstimer.service;

import com.iacademy.cstimer.entity.Authority;
import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.repository.UserRepository;
import com.iacademy.cstimer.request.AuthenticationRequest;
import com.iacademy.cstimer.request.RegisterRequest;
import com.iacademy.cstimer.response.AuthenticationResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserDefaultsService userDefaults;

    public AuthenticationServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager, JwtService jwtService, UserDefaultsService userDefaults) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userDefaults = userDefaults;
    }

    @Override
    @Transactional
    public void register(RegisterRequest input) {
        if (isEmailTaken(input.getEmail().trim().toLowerCase(java.util.Locale.ROOT))) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Email already taken");
        }
        // One transaction: the user, "Session 1" and the settings row are saved together or not at all.
        User user = userRepository.save(buildNewUser(input));
        userDefaults.createFor(user);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthenticationResponse login(AuthenticationRequest request) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail().trim().toLowerCase(java.util.Locale.ROOT), request.getPassword())
        );

        User user = userRepository.findByEmail(request.getEmail().trim().toLowerCase(java.util.Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        String jwtToken = jwtService.generateToken(new HashMap<>(), user);

        return new AuthenticationResponse(jwtToken);
    }

    private boolean isEmailTaken(String email) {
        return userRepository.findByEmail(email).isPresent();
    }

    private User buildNewUser(RegisterRequest input) {
        User user = new User();
        user.setId(0);
        user.setFirstName(input.getFirstName().trim());
        user.setLastName(input.getLastName().trim());
        user.setEmail(input.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
        user.setPassword(passwordEncoder.encode(input.getPassword()));
        user.setAuthorities(initialAuthority());
        return user;
    }

    private List<Authority> initialAuthority() {
        // Public registration NEVER creates an admin, even for the first user.
        return new ArrayList<>(List.of(new Authority("ROLE_USER")));
    }
}

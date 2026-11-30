package com.iacademy.cstimer.service;

import com.iacademy.cstimer.request.AuthenticationRequest;
import com.iacademy.cstimer.request.RegisterRequest;
import com.iacademy.cstimer.response.AuthenticationResponse;

public interface AuthenticationService {
    void register(RegisterRequest input);
    AuthenticationResponse login(AuthenticationRequest request);
}

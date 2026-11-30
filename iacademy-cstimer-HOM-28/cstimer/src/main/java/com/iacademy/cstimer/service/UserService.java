package com.iacademy.cstimer.service;

import com.iacademy.cstimer.request.ProfileUpdateRequest;
import com.iacademy.cstimer.response.UserResponse;
public interface UserService {
    UserResponse getUserInfo();
    UserResponse updateProfile(ProfileUpdateRequest request);
}

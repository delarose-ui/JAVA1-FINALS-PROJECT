package com.iacademy.cstimer.service;

import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.repository.UserRepository;
import com.iacademy.cstimer.request.ProfileUpdateRequest;
import com.iacademy.cstimer.response.UserResponse;
import com.iacademy.cstimer.util.FindAuthenticatedUser;
import com.iacademy.cstimer.util.ResponseMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final FindAuthenticatedUser currentUser;
    public UserServiceImpl(UserRepository userRepository, FindAuthenticatedUser currentUser) {
        this.userRepository = userRepository; this.currentUser = currentUser;
    }
    @Override @Transactional(readOnly = true)
    public UserResponse getUserInfo() {
        User user = currentUser.getAuthenticatedUser();
        return ResponseMapper.user(user);
    }
    @Override @Transactional
    public UserResponse updateProfile(ProfileUpdateRequest request) {
        // Only the names change here: never the email, password or authorities.
        User user = currentUser.getAuthenticatedUser();
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        return ResponseMapper.user(userRepository.save(user));
    }
}

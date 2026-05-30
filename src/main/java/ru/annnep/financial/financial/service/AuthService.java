package ru.annnep.financial.financial.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.annnep.financial.financial.dto.AuthResponse;
import ru.annnep.financial.financial.dto.LoginRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.security.JwtService;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserService userService;
    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AvatarService avatarService;
    private final AchievementGrantService achievementGrantService;

    public AuthResponse register(RegisterRequest request) {
        return registerWithAvatar(request, null);
    }

    public AuthResponse registerWithAvatar(RegisterRequest request, MultipartFile avatar) {
        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .build();
        User saved = userService.create(user);
        achievementGrantService.checkAfterRegistration(saved);
        if (avatar != null && !avatar.isEmpty()) {
            avatarService.upload(saved.getId(), avatar);
        }
        String token = jwtService.generateToken(saved);
        return new AuthResponse(token, saved.getUsername());
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );
        User user = (User) userDetailsService.loadUserByUsername(request.getUsername());
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getUsername());
    }
}

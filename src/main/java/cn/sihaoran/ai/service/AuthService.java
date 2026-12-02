package cn.sihaoran.ai.service;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.config.AppProperties;
import cn.sihaoran.ai.dto.auth.AuthResponse;
import cn.sihaoran.ai.dto.auth.LoginRequest;
import cn.sihaoran.ai.dto.auth.RefreshRequest;
import cn.sihaoran.ai.dto.auth.RegisterRequest;
import cn.sihaoran.ai.entity.User;
import cn.sihaoran.ai.entity.UserRole;
import cn.sihaoran.ai.repository.UserRepository;
import cn.sihaoran.ai.security.JwtService;
import cn.sihaoran.ai.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AppProperties appProperties;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuthenticationManager authenticationManager,
                       AppProperties appProperties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.appProperties = appProperties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.getUsername().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("用户名已存在");
        }
        String email = StringUtils.hasText(request.getEmail()) ? request.getEmail().trim() : null;
        if (email != null && userRepository.existsByEmail(email)) {
            throw new BusinessException("邮箱已被注册");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setStatus(1);
        user.setRole(UserRole.USER);
        user.setTokenQuota(User.DEFAULT_TOKEN_QUOTA);
        user.setTokenUsed(0L);
        userRepository.save(user);

        return buildAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword()));

        User user = userRepository.findByUsername(request.getUsername().trim())
                .orElseThrow(() -> new BusinessException(401, "用户名或密码错误"));
        if (!user.isActive()) {
            throw new BusinessException(403, "账号已禁用");
        }
        return buildAuthResponse(user);
    }

    public AuthResponse refresh(RefreshRequest request) {
        try {
            Claims claims = jwtService.parse(request.getRefreshToken());
            if (!JwtService.TYPE_REFRESH.equals(jwtService.getType(claims))) {
                throw new BusinessException(401, "无效的 refreshToken");
            }
            Long userId = jwtService.getUserId(claims);
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new BusinessException(401, "用户不存在"));
            if (!user.isActive()) {
                throw new BusinessException(403, "账号已禁用");
            }
            return buildAuthResponse(user);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessException(401, "refreshToken 无效或已过期");
        }
    }

    public AuthResponse.UserProfile me(UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new BusinessException(404, "用户不存在"));
        return AuthResponse.UserProfile.from(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        String access = jwtService.createAccessToken(user.getId(), user.getUsername());
        String refresh = jwtService.createRefreshToken(user.getId(), user.getUsername());
        long expiresIn = appProperties.getJwt().getAccessTokenTtl().toSeconds();
        return new AuthResponse(
                access,
                refresh,
                "Bearer",
                expiresIn,
                AuthResponse.UserProfile.from(user)
        );
    }
}

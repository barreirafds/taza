package app.taza.auth;

import app.taza.security.AuthPrincipal;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/api/v1/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthService.AuthResult register(@RequestBody RegisterRequest request) {
        return authService.register(request.fullName(), request.email(), request.password(), request.businessName(), request.timezone(), request.country(), request.planCode());
    }

    @PostMapping("/api/v1/auth/login")
    public AuthService.AuthResult login(@RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }

    @PostMapping("/api/v1/auth/refresh")
    public AuthService.AuthResult refresh(@RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/api/v1/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) RefreshRequest request) {
        authService.logout(request == null ? null : request.refreshToken());
    }

    @PostMapping("/api/v1/auth/forgot-password")
    public Map<String, String> forgot(@RequestBody ForgotRequest request) {
        authService.forgotPassword(request.email());
        return Map.of("status", "accepted");
    }

    @PostMapping("/api/v1/auth/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@RequestBody ResetRequest request) {
        authService.resetPassword(request.token(), request.password());
    }

    @GetMapping("/api/v1/auth/me")
    public AuthService.AuthResult.Profile me(@AuthenticationPrincipal AuthPrincipal principal) {
        return authService.profile(principal.userId());
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 200) String fullName,
            @NotBlank @Email String email,
            @NotBlank String password,
            @NotBlank @Size(max = 200) String businessName,
            String timezone,
            String country,
            String planCode) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record ForgotRequest(@NotBlank @Email String email) {}

    public record ResetRequest(@NotBlank String token, @NotBlank String password) {}
}

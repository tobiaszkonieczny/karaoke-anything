package com.karaokeanything.backend.auth;

import com.karaokeanything.backend.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	public record RegisterRequest(
			@NotBlank @Size(min = 3, max = 50)
			@Pattern(regexp = "[A-Za-z0-9_.-]+", message = "may contain only letters, digits and _ . -")
			String username,
			@NotBlank @Size(min = 8, max = 100) String password) {
	}

	public record LoginRequest(@NotBlank String username, @NotBlank String password) {
	}

	public record TokenResponse(String token, UserResponse user) {
	}

	public record UserResponse(Long id, String username) {
		static UserResponse of(User user) {
			return new UserResponse(user.getId(), user.getUsername());
		}
	}

	/** Creates the account and logs the user in right away. */
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public TokenResponse register(@Valid @RequestBody RegisterRequest req) {
		User user = authService.register(req.username(), req.password());
		return new TokenResponse(authService.issueToken(user), UserResponse.of(user));
	}

	@PostMapping("/login")
	public TokenResponse login(@Valid @RequestBody LoginRequest req) {
		User user = authService.authenticate(req.username(), req.password());
		return new TokenResponse(authService.issueToken(user), UserResponse.of(user));
	}

	@GetMapping("/me")
	public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
		return UserResponse.of(authService.currentUser(jwt));
	}
}

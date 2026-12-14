package com.karaokeanything.backend.auth;

import com.karaokeanything.backend.common.ApiException;
import com.karaokeanything.backend.config.AppProperties;
import com.karaokeanything.backend.user.User;
import com.karaokeanything.backend.user.UserRepository;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final JwtEncoder jwtEncoder;
	private final AppProperties props;
	// Compared against when the user does not exist, so both failure paths take about as long
	private final String dummyHash;

	public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
			AppProperties props) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.jwtEncoder = jwtEncoder;
		this.props = props;
		this.dummyHash = passwordEncoder.encode("dummy-password");
	}

	@Transactional
	public User register(String username, String password) {
		if (users.existsByUsernameIgnoreCase(username)) {
			throw new ApiException(HttpStatus.CONFLICT, "This username is already taken");
		}
		return users.save(new User(username, passwordEncoder.encode(password)));
	}

	@Transactional(readOnly = true)
	public User authenticate(String username, String password) {
		User user = users.findByUsernameIgnoreCase(username).orElse(null);
		String hash = user != null ? user.getPasswordHash() : dummyHash;
		if (!passwordEncoder.matches(password, hash) || user == null) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong username or password");
		}
		return user;
	}

	public String issueToken(User user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer("karaoke-anything")
				.subject(user.getId().toString())
				.claim("username", user.getUsername())
				.issuedAt(now)
				.expiresAt(now.plus(props.jwt().ttl()))
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	/** Resolves the token's subject to a user; a token of a deleted account is rejected. */
	@Transactional(readOnly = true)
	public User currentUser(Jwt jwt) {
		return users.findById(userId(jwt))
				.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "This account no longer exists"));
	}

	public static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}
}

package com.boraerp.auth.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.boraerp.auth.exception.InvalidTokenException;
import com.boraerp.auth.exception.TokenExpiredException;
import com.boraerp.auth.exception.TokenRevokedException;
import com.boraerp.auth.service.TokenService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private final TokenService tokenService;

	public JwtAuthenticationFilter(TokenService tokenService) {
		this.tokenService = tokenService;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		String authHeader = request.getHeader("Authorization");
		if (authHeader == null || !authHeader.startsWith("Bearer ")) {
			filterChain.doFilter(request, response);
			return;
		}

		String token = authHeader.substring(7).trim();
		if (token.isEmpty()) {
			writeUnauthorized(response, request, "Invalid Token", "Bearer token is empty");
			return;
		}

		try {
			var validatedToken = tokenService.validateAccessToken(token);
			AuthenticatedUser principal = validatedToken.authenticatedUser();

			var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of());
			SecurityContextHolder.getContext().setAuthentication(authentication);
			filterChain.doFilter(request, response);
		}
		catch (TokenExpiredException ex) {
			writeUnauthorized(response, request, "Expired Token", ex.getMessage());
		}
		catch (TokenRevokedException ex) {
			writeUnauthorized(response, request, "Revoked Token", ex.getMessage());
		}
		catch (InvalidTokenException ex) {
			writeUnauthorized(response, request, "Invalid Token", ex.getMessage());
		}
	}

	private void writeUnauthorized(HttpServletResponse response, HttpServletRequest request, String title, String detail)
			throws IOException {
		SecurityContextHolder.clearContext();
		response.setStatus(HttpStatus.UNAUTHORIZED.value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

		String escapedTitle = title.replace("\"", "\\\"");
		String escapedDetail = detail.replace("\"", "\\\"");
		String escapedInstance = request.getRequestURI().replace("\"", "\\\"");
		response.getWriter().write("""
			{"type":"about:blank","title":"%s","status":401,"detail":"%s","instance":"%s"}
			""".formatted(escapedTitle, escapedDetail, escapedInstance).trim());
	}
}

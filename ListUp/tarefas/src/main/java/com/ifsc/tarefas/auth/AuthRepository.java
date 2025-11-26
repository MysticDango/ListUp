package com.ifsc.tarefas.auth;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Repository;

import com.ifsc.tarefas.model.User;
import com.ifsc.tarefas.repository.UserRepository;

@Repository
public class AuthRepository {

    // Controla apenas tokens invalidados (logout)
    private final Map<String, Instant> invalidatedTokens = new ConcurrentHashMap<>();

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public AuthRepository(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    /**
     * Faz o login, verifica usuário e senha, gera um JWT com username + role
     */
    public Optional<String> login(String username, String password) {
        return userRepository.findByUsername(username)
                .filter(u -> u.getPassword().equals(password))
                .map(u -> jwtUtil.generateToken(u.getUsername(), u.getRole()));
    }

    /**
     * Valida o token:
     * - verifica se é nulo
     * - verifica se foi "deslogado"
     * - verifica se o JWT é válido
     * - extrai username e role do token
     */
    public Optional<AuthUser> validate(String token) {
        if (token == null || token.isBlank())
            return Optional.empty();

        // Caso o usuário tenha feito logout, o token não é mais válido
        if (invalidatedTokens.containsKey(token))
            return Optional.empty();

        try {
            // extrai do JWT
            String username = jwtUtil.getSubject(token);
            String role = jwtUtil.getRole(token);

            // se o usuário existir no banco, retornamos AuthUser
            return Optional.of(new AuthUser(username, role));

        } catch (Exception e) {
            return Optional.empty(); // token inválido ou expirado
        }
    }

    /**
     * Faz logout: invalida o token
     */
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            invalidatedTokens.put(token, Instant.now());
        }
    }

    /**
     * Cadastra um usuário novo
     */
    public boolean register(String username, String password) {
        if (username == null || password == null)
            return false;

        if (userRepository.existsByUsername(username))
            return false;

        User u = new User();
        u.setUsername(username);
        u.setPassword(password);
        u.setRole("USER");

        userRepository.save(u);
        return true;
    }

    public String getRoleByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(User::getRole)
                .orElse(null);
    }
}

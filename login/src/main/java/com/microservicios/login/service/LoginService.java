package com.microservicios.login.service;

import com.google.api.client.auth.oauth2.TokenResponse;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeTokenRequest;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.microservicios.login.model.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

@Service
public class LoginService {

    private static final Logger logger = Logger.getLogger(LoginService.class.getName());

    @Value("${google.client.id}")
    private String googleClientId;

    @Value("${google.client.secret}")
    private String googleClientSecret;

    @Value("${google.redirect.uri}")
    private String googleRedirectUri;

    private final GoogleIdTokenVerifier verifier;

    @Autowired
    private StringRedisTemplate redisTemplate;

    public LoginService() {

        this.verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(),
                new GsonFactory())
                .setAudience(Collections.emptyList()) // Se configurará dinámicamente
                .build();
    }


    public User verifyGoogleToken(String idTokenString) {
        try {
            logger.info("Verificando token de Google...");

            GoogleIdTokenVerifier actualVerifier = new GoogleIdTokenVerifier.Builder(
                    new NetHttpTransport(),
                    new GsonFactory())
                    .setAudience(Collections.singletonList(googleClientId))
                    .build();

            GoogleIdToken idToken = actualVerifier.verify(idTokenString);

            if (idToken != null) {
                GoogleIdToken.Payload payload = idToken.getPayload();
                String userId = payload.getSubject();
                String email = payload.getEmail();
                Boolean emailVerified = payload.getEmailVerified();
                String name = (String) payload.get("name");
                String pictureUrl = (String) payload.get("picture");

                logger.info("Token verificado exitosamente para el usuario: " + email);

                return new User(
                        userId,
                        email,
                        name,
                        pictureUrl,
                        emailVerified != null ? emailVerified : false
                );
            } else {
                logger.warning("Token de Google inválido");
                return null;
            }
        } catch (Exception e) {
            logger.severe("Error al verificar token de Google: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }


    public TokenResponse exchangeCodeForTokens(String code, String redirectUri) throws IOException {
        return new GoogleAuthorizationCodeTokenRequest(
                new NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                googleClientId,
                googleClientSecret,
                code,
                redirectUri)
                .execute();
    }

    public User authenticateUser(String idTokenString, String accessToken, String refreshToken) {
        if (idTokenString == null || idTokenString.trim().isEmpty()) {
            logger.warning("ID Token vacío o nulo recibido");
            return null;
        }

        User user = verifyGoogleToken(idTokenString);

        if (user != null) {
            logger.info("Usuario autenticado exitosamente: " + user.getEmail());

            //Guardo los tokens en Redis
            redisTemplate.opsForValue().set("google:access_token:" + user.getEmail(), accessToken, 3600, TimeUnit.SECONDS);

            if (refreshToken != null && !refreshToken.trim().isEmpty()) { //90 dias
                redisTemplate.opsForValue().set("google:refresh_token:" + user.getEmail(), refreshToken, 90, TimeUnit.DAYS);
            }

        }

        return user;
    }

}
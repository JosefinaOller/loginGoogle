package com.microservicios.login.controller;

import com.google.api.client.auth.oauth2.TokenResponse;
import com.microservicios.login.dto.AuthResponse;
import com.microservicios.login.dto.GoogleAuthRequest;
import com.microservicios.login.model.User;
import com.microservicios.login.service.LoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.logging.Logger;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(originPatterns = "*", allowCredentials = "true")
public class LoginController {

    private static final Logger logger = Logger.getLogger(LoginController.class.getName());

    @Autowired
    private LoginService service;

    @PostMapping("/google")
    public ResponseEntity<AuthResponse> authenticateWithGoogle(
            @Valid @RequestBody GoogleAuthRequest request,
            HttpServletRequest httpReq // <-- importante
    ) {
        try {
            String redirectUri = "http://localhost:8080/api/auth/google/callback"; // o el de prod
            TokenResponse tokenResponse = service.exchangeCodeForTokens(request.getCode(), redirectUri);

            String idTokenString = tokenResponse.get("id_token").toString();
            String accessToken   = tokenResponse.getAccessToken();
            String refreshToken  = tokenResponse.getRefreshToken();

            User user = service.authenticateUser(idTokenString, accessToken, refreshToken);
            if (user == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new AuthResponse(false, "Código inválido o ID token no verificado"));
            }

            HttpSession session = httpReq.getSession(true); // <-- crea sesión
            session.setAttribute("user", user);
            session.setAttribute("accessToken", accessToken);
            session.setAttribute("refreshToken", refreshToken);
            logger.info("SESSION CREATED in POST, id=" + session.getId());

            return ResponseEntity.ok(new AuthResponse(true, "Autenticación exitosa", user));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new AuthResponse(false, "Error interno durante la autenticación"));
        }
    }

    @GetMapping("/status")
    public ResponseEntity<String> getStatus() {
        return ResponseEntity.ok("API de autenticación funcionando correctamente");
    }

    @GetMapping("/google/callback")
    public ResponseEntity<String> handleGoogleCallback(@RequestParam("code") String code,
                                                       @RequestParam(value = "error", required = false) String error,
                                                       @RequestParam(value = "state", required = false) String state,
                                                       HttpServletResponse response,
                                                       HttpSession session) {
        if (error != null) {
            logger.warning("Error en callback de Google: " + error);
            return ResponseEntity.badRequest().body("Error de autenticación: " + error);
        }

        try {
           logger.info("Callback recibido - Procesando autenticación");

            // Procesar autenticación
            String redirectUri = "http://localhost:8080/api/auth/google/callback";
            logger.info("Usando redirect_uri: " + redirectUri);
            TokenResponse tokenResponse = service.exchangeCodeForTokens(code, redirectUri);

            String idTokenString = tokenResponse.get("id_token").toString();
            String accessToken = tokenResponse.getAccessToken();
            String refreshToken = tokenResponse.getRefreshToken();

            User user = service.authenticateUser(idTokenString, accessToken, refreshToken);

            if (user != null) {
                // Guardamos el usuario en sesion
                session.setAttribute("user", user);
                session.setAttribute("accessToken", accessToken);
                session.setAttribute("refreshToken", refreshToken);

               logger.info("Autenticación exitosa para usuario: " + user.getEmail());
                //Para probar otro microservicio
               logger.info("AccessToken -> " + accessToken);
               logger.info("RefreshToken -> " + refreshToken);

                logger.info("Redirigiendo con datos del usuario en URL");

                // Redirección al frontend con datos del usuario
                return ResponseEntity.status(HttpStatus.FOUND)
                        //  .header("Location", "https://test-api-google.netlify.app/home" + userParams)
                        .header("Location", "https://test-api-google.netlify.app/dashboard?auth=success")
                        .build();

            } else {
                logger.warning("Fallo en la verificación del ID Token");

                // Redirección al frontend con error
                return ResponseEntity.status(HttpStatus.FOUND)
                        .header("Location", "https://test-api-google.netlify.app/dashboard?auth=error&message=token_verification_failed")
                        .build();
            }


        } catch (Exception e) {
           logger.severe("Error en callback: " + e.getMessage());
            e.printStackTrace();

            String errorType = "server_error";

            // Diagnóstico de errores
            if (e.getMessage().contains("401")) {
                errorType = "client_secret_error";
               logger.severe("Posible problema: Client Secret incorrecto o faltante");
            } else if (e.getMessage().contains("redirect_uri")) {
                errorType = "redirect_uri_error";
                logger.severe("Posible problema: redirect_uri no autorizado en Google Console");
            }

            // Redirección al frontend con error
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header("Location", "https://test-api-google.netlify.app/dashboard?auth=error&type=" + errorType)
                    .build();
        }
    }
    //IMPLEMENTAR LOGOUT
    @PostMapping("/logout") public ResponseEntity<Object> logout(HttpServletRequest request) {
        try{
            HttpSession session = request.getSession(false); //el parametro false evita que se cree una sesion nueva si no existe dicha sesion
            if(session != null ) {
                //Se debe agregar ademas un checkeo de access token de Google?
                session.invalidate(); //La sesion deja de ser valida y ademas se elimina
            } return ResponseEntity.ok().body("Cierre de sesion realizado correctamente.");
        } catch (Exception e){
            logger.severe("Error al logout: " + e.getMessage()); e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new Object() {
                        public final boolean success = false;
                        public final String message = "Error interno del servidor: " + e.getMessage(); }); }
    }


    // Endpoint para obtener si se logueo el usuario y retornar data
    @GetMapping("/me")
    public ResponseEntity<Object> getCurrentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false); // NO crea

        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new Object(){ public final boolean success=false; public final String message="No hay sesion activa";});
        }

        User user = (User) session.getAttribute("user");


        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new Object(){ public final boolean success=false; public final String message="No hay usuario en la sesion";});
        }

        final User u = user;
        return ResponseEntity.ok(new Object(){
            public final boolean success=true;
            public final String message="Usuario con sesion activa";
            public final User user=u;
            public final long timestamp=System.currentTimeMillis();
        });
    }
}
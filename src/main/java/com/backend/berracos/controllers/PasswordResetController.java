package com.backend.berracos.controllers;

import com.backend.berracos.services.PasswordResetService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    public PasswordResetController(
            PasswordResetService passwordResetService
    ) {
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> solicitarRecuperacion(
            @RequestBody Map<String, String> datos
    ) {

        String correo = datos.get("correo");

        if (correo == null || correo.isBlank()) {
            return ResponseEntity.badRequest().body(
                    Map.of("mensaje", "Debes proporcionar un correo.")
            );
        }

        passwordResetService.solicitarRecuperacion(correo);

        return ResponseEntity.ok(
                Map.of(
                        "mensaje",
                        "Si el correo está registrado, recibirás instrucciones para recuperar tu contraseña."
                )
        );
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> restablecerPassword(
            @RequestBody Map<String, String> datos
    ) {

        String token = datos.get("token");
        String nuevaPassword = datos.get("nuevaPassword");

        try {

            passwordResetService.restablecerPassword(
                    token,
                    nuevaPassword
            );

            return ResponseEntity.ok(
                    Map.of(
                            "mensaje",
                            "Tu contraseña fue actualizada correctamente."
                    )
            );

        } catch (IllegalArgumentException e) {

            return ResponseEntity.badRequest().body(
                    Map.of("mensaje", e.getMessage())
            );
        }
    }
}
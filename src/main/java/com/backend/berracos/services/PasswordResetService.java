package com.backend.berracos.services;

import com.backend.berracos.models.PasswordResetToken;
import com.backend.berracos.models.Usuario;
import com.backend.berracos.repositories.PasswordResetTokenRepository;
import com.backend.berracos.repositories.UsuarioRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class PasswordResetService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.frontend.url}")
    private String frontendUrl;

    public PasswordResetService(
            UsuarioRepository usuarioRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public void solicitarRecuperacion(String correo) {

        Optional<Usuario> resultado =
                usuarioRepository.findByCorreoIgnoreCase(correo.trim());

        if (resultado.isEmpty()) {
            return;
        }

        Usuario usuario = resultado.get();

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            return;
        }

        // Eliminar solicitudes anteriores del mismo usuario.
        tokenRepository.deleteByUsuario(usuario);

        // Generar un token aleatorio seguro.
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);

        String tokenOriginal = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        // Guardar únicamente el hash del token.
        PasswordResetToken nuevoToken = new PasswordResetToken();

        nuevoToken.setToken(generarHash(tokenOriginal));
        nuevoToken.setUsuario(usuario);
        nuevoToken.setFechaExpiracion(
                LocalDateTime.now().plusMinutes(15)
        );
        nuevoToken.setUsado(false);

        tokenRepository.save(nuevoToken);

        // Crear enlace de recuperación.
        String baseUrl = frontendUrl.replaceAll("/+$", "");

        String enlace = baseUrl
                + "/recuperar-password?token="
                + tokenOriginal;

        String contenidoHtml = """
                <html>
                <body style="font-family: Arial, sans-serif;">
                    <h2>Recuperación de contraseña</h2>

                    <p>Hola,</p>

                    <p>
                        Hemos recibido una solicitud para restablecer
                        la contraseña de tu cuenta de Berracos Barber.
                    </p>

                    <p>
                        Haz clic en el siguiente botón para continuar:
                    </p>

                    <a href="%s"
                       style="
                       display:inline-block;
                       padding:12px 20px;
                       background-color:#111;
                       color:white;
                       text-decoration:none;
                       border-radius:5px;">
                       Restablecer contraseña
                    </a>

                    <p>
                        Este enlace caduca en 15 minutos.
                    </p>

                    <p>
                        Si no solicitaste este cambio,
                        puedes ignorar este correo.
                    </p>

                    <p>Berracos Barber</p>
                </body>
                </html>
                """.formatted(enlace);

        emailService.enviarCorreo(
                usuario.getCorreo(),
                "Recuperación de contraseña - Berracos Barber",
                contenidoHtml
        );
    }

    @Transactional
    public void restablecerPassword(
            String tokenOriginal,
            String nuevaPassword
    ) {

        if (tokenOriginal == null || tokenOriginal.isBlank()) {
            throw new IllegalArgumentException(
                    "El token es obligatorio."
            );
        }

        if (nuevaPassword == null || nuevaPassword.length() < 8) {
            throw new IllegalArgumentException(
                    "La contraseña debe tener al menos 8 caracteres."
            );
        }

        String tokenHash = generarHash(tokenOriginal);

        PasswordResetToken token = tokenRepository
                .findByToken(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El enlace de recuperación no es válido."
                ));

        if (Boolean.TRUE.equals(token.getUsado())) {
            throw new IllegalArgumentException(
                    "Este enlace ya fue utilizado."
            );
        }

        if (token.getFechaExpiracion().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "El enlace de recuperación ha expirado."
            );
        }

        Usuario usuario = token.getUsuario();

        // Guardar la contraseña utilizando BCrypt.
        usuario.setPassword(passwordEncoder.encode(nuevaPassword));

        usuarioRepository.save(usuario);

        // Marcar como utilizado y eliminar las solicitudes anteriores.
        token.setUsado(true);
        tokenRepository.save(token);

        tokenRepository.deleteByUsuario(usuario);
    }

    private String generarHash(String valor) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    valor.getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "No se pudo generar el hash del token.",
                    e
            );
        }
    }
}

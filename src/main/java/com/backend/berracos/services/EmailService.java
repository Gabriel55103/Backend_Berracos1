package com.backend.berracos.services;

import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String correoRemitente;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void enviarCorreo(
            String destinatario,
            String asunto,
            String contenidoHtml
    ) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();

            MimeMessageHelper helper =
                    new MimeMessageHelper(mensaje, "UTF-8");

            helper.setFrom(correoRemitente);
            helper.setTo(destinatario);
            helper.setSubject(asunto);
            helper.setText(contenidoHtml, true);

            mailSender.send(mensaje);

        } catch (Exception e) {
            throw new RuntimeException(
                    "No se pudo enviar el correo electrónico.",
                    e
            );
        }
    }
}

package com.example.gestion_restaurant.util;

import com.example.gestion_restaurant.config.DatabaseConnect;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Sends transactional emails (such as password reset verification codes) via SMTP. */
public final class MailService {
    private MailService() { }

    public static void sendPasswordResetCode(String recipientEmail, String code) throws MessagingException {
        String host = DatabaseConnect.setting("restaurant.mail.host", "MAIL_HOST", "restaurant.mail.host", "smtp.gmail.com").trim();
        String port = DatabaseConnect.setting("restaurant.mail.port", "MAIL_PORT", "restaurant.mail.port", "587").trim();
        String username = DatabaseConnect.setting("restaurant.mail.user", "MAIL_USER", "restaurant.mail.user", "").trim();
        String password = DatabaseConnect.setting("restaurant.mail.password", "MAIL_PASSWORD", "restaurant.mail.password", "").replaceAll("\\s+", "");

        if (username.isEmpty() || password.isEmpty()) {
            throw new MessagingException("Configuration SMTP absente (restaurant.mail.user / restaurant.mail.password).");
        }

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", port);
        props.put("mail.smtp.ssl.trust", host);
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });

        MimeMessage message = new MimeMessage(session);
        try {
            message.setFrom(new InternetAddress(username, "Maison & Fourchette", StandardCharsets.UTF_8.name()));
        } catch (UnsupportedEncodingException ex) {
            message.setFrom(new InternetAddress(username));
        }
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail, false));
        message.setSubject("Maison & Fourchette — Code de réinitialisation", StandardCharsets.UTF_8.name());

        String text = "Maison & Fourchette\n\n"
                + "Votre code de réinitialisation : " + code + "\n"
                + "Ce code est valable pendant 15 minutes.\n\n"
                + "Si vous n'êtes pas à l'origine de cette demande, ignorez simplement cet e-mail.";

        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;color:#111318;background:#ffffff;padding:24px;max-width:480px;margin:auto;border:1px solid #e5e7eb;border-radius:12px;">
                  <p style="color:#ff5e3a;font-size:11px;font-weight:700;letter-spacing:1.6px;margin:0 0 8px;">MAISON &amp; FOURCHETTE</p>
                  <h2 style="margin:0 0 12px;color:#111318;font-size:20px;">Réinitialisation de votre mot de passe</h2>
                  <p style="color:#4b5563;font-size:14px;line-height:1.6;margin:0 0 18px;">
                    Voici votre code de vérification à saisir dans l'application mobile (valable 15 minutes) :
                  </p>
                  <div style="background:#f3f4f6;border-radius:10px;padding:14px;text-align:center;font-size:28px;font-weight:700;letter-spacing:6px;color:#111318;">
                    %s
                  </div>
                  <p style="color:#6b7280;font-size:12px;margin:18px 0 0;">
                    Si vous n'avez pas demandé cette réinitialisation, vous pouvez ignorer cet e-mail.
                  </p>
                </div>
                """.formatted(Html.escape(code));

        MimeBodyPart textPart = new MimeBodyPart();
        textPart.setText(text, StandardCharsets.UTF_8.name());
        MimeBodyPart htmlPart = new MimeBodyPart();
        htmlPart.setContent(html, "text/html; charset=UTF-8");
        MimeMultipart multipart = new MimeMultipart("alternative");
        multipart.addBodyPart(textPart);
        multipart.addBodyPart(htmlPart);

        message.setContent(multipart);
        Transport.send(message);
    }
}

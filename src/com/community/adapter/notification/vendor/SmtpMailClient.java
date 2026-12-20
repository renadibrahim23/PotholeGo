package com.community.adapter.notification.vendor;

import java.util.Properties;
import java.util.UUID;
import java.io.UnsupportedEncodingException;

import com.community.config.EnvConfig;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

// Adaptee: the mail provider's SDK (Jakarta Mail over SMTP).
// It is REAL when SMTP_HOST is set (see .env below) and simulated when it is not, so the
// app still runs for anyone without mail credentials.
//
//   SMTP_HOST      smtp.gmail.com            (required to switch to real sending)
//   SMTP_PORT      587 (STARTTLS, default) or 465 (SSL)
//   SMTP_USER      account login             (leave out for a server without login)
//   SMTP_PASSWORD  password or app password
//   SMTP_FROM      sender address shown to the recipient (defaults to SMTP_USER)
public class SmtpMailClient {
    // via: "SMTP smtp.gmail.com" for a real send, "simulated" otherwise
    public record Receipt(boolean accepted, String messageId, String error, String via) {
    }

    public Receipt sendMail(String fromAddress, String toAddress, String subject, String body) {
        if (toAddress == null || !toAddress.contains("@")) {
            return new Receipt(false, null, "Invalid recipient address", "simulated");
        }
        String host = EnvConfig.get("SMTP_HOST");
        if (host == null) {
            System.out.println("[EMAIL (simulated) to " + toAddress + "] " + subject + ": " + body);
            return new Receipt(true, "<" + UUID.randomUUID() + "@mail.potholego.sim>", null, "simulated");
        }
        return sendViaSmtp(host, fromAddress, toAddress, subject, body);
    }

    private Receipt sendViaSmtp(String host, String defaultFrom, String toAddress, String subject, String body) {
        String via = "SMTP " + host;
        String user = EnvConfig.get("SMTP_USER");
        String password = EnvConfig.get("SMTP_PASSWORD");
        String from = EnvConfig.get("SMTP_FROM") != null ? EnvConfig.get("SMTP_FROM")
                : user != null && user.contains("@") ? user : defaultFrom;
        String port = EnvConfig.get("SMTP_PORT") != null ? EnvConfig.get("SMTP_PORT") : "587";
        try {
            Properties props = new Properties();
            props.put("mail.smtp.host", host);
            props.put("mail.smtp.port", port);
            props.put("mail.smtp.connectiontimeout", "5000"); // never hang a donation for long
            props.put("mail.smtp.timeout", "10000");
            props.put("mail.smtp.writetimeout", "10000");
            if ("465".equals(port)) {
                props.put("mail.smtp.ssl.enable", "true");
            } else {
                props.put("mail.smtp.starttls.enable", "true"); // used when the server offers it
            }
            Session session;
            if (user != null && password != null) {
                props.put("mail.smtp.auth", "true");
                session = Session.getInstance(props, new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(user, password);
                    }
                });
            } else {
                session = Session.getInstance(props);
            }
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from, "PotholeGo", "UTF-8"));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toAddress, false));
            message.setSubject(subject, "UTF-8");
            message.setText(body, "UTF-8");
            Transport.send(message);
            String id = message.getMessageID();
            System.out.println("[EMAIL via " + via + " to " + toAddress + "] " + subject);
            return new Receipt(true, id != null ? id : "sent", null, via);
        }  catch (MessagingException | UnsupportedEncodingException | RuntimeException e)  {
            return new Receipt(false, null, "SMTP error: " + e.getMessage(), via);
        }
    }
}

package com.eams.eams_chatbot.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Zero-dependency SMTP email sender supporting STARTTLS (port 587) and SSL/TLS (port 465).
 * When MAIL_HOST / MAIL_USERNAME / MAIL_PASSWORD are not configured, safely logs the reset link
 * in dev logs so onboarding & forgot-password flows can be tested immediately.
 */
@Slf4j
@Service
public class EmailService {

    @Value("${mail.smtp.host:}")
    private String smtpHost;

    @Value("${mail.smtp.port:587}")
    private int smtpPort;

    @Value("${mail.smtp.username:}")
    private String smtpUsername;

    @Value("${mail.smtp.password:}")
    private String smtpPassword;

    @Value("${mail.from:}")
    private String fromAddress;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    public boolean isConfigured() {
        return smtpHost != null && !smtpHost.isBlank()
                && smtpUsername != null && !smtpUsername.isBlank()
                && smtpPassword != null && !smtpPassword.isBlank();
    }

    public String buildResetLink(String rawToken) {
        String base = (frontendUrl == null || frontendUrl.isBlank()) ? "http://localhost:3000" : frontendUrl.trim();
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base + "/reset-password?token=" + rawToken;
    }

    public void sendPasswordResetEmail(String toEmail, String recipientName, String rawToken, String purpose) {
        String link = buildResetLink(rawToken);
        boolean onboarding = "ONBOARDING".equalsIgnoreCase(purpose);
        String subject = onboarding
                ? "Welcome to EAMS - Set Your Password"
                : "EAMS - Reset Your Password";
        String name = (recipientName == null || recipientName.isBlank()) ? "there" : recipientName.trim();
        String expiryText = onboarding ? "24 hours" : "30 minutes";

        String body = onboarding
                ? "Hello " + name + ",\n\n"
                  + "Your EAMS account has been created for " + toEmail + ".\n"
                  + "Please set your password using the secure link below (valid for " + expiryText + "):\n\n"
                  + link + "\n\n"
                  + "If you did not expect this email, please contact your HR team.\n\n"
                  + "Regards,\nEAMS Team"
                : "Hello " + name + ",\n\n"
                  + "We received a request to reset your EAMS password for " + toEmail + ".\n"
                  + "Click the secure link below to choose a new password (valid for " + expiryText + "):\n\n"
                  + link + "\n\n"
                  + "If you did not request a password reset, you can safely ignore this email.\n\n"
                  + "Regards,\nEAMS Team";

        if (!isConfigured()) {
            log.warn("SMTP is not configured (set MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD). "
                    + "Password reset link for {} ({}): {}", toEmail, purpose, link);
            return;
        }

        String sender = (fromAddress == null || fromAddress.isBlank()) ? smtpUsername.trim() : fromAddress.trim();
        try {
            sendViaSmtp(sender, toEmail.trim(), subject, body);
            log.info("Sent {} email to {}", purpose, toEmail);
        } catch (IOException ex) {
            log.error("Failed to send {} email to {}: {}", purpose, toEmail, ex.getMessage());
        }
    }

    private void sendViaSmtp(String from, String to, String subject, String body) throws IOException {
        boolean implicitTls = smtpPort == 465;
        Socket socket = null;
        try {
            if (implicitTls) {
                socket = SSLSocketFactory.getDefault().createSocket();
                socket.connect(new InetSocketAddress(smtpHost.trim(), smtpPort), 10_000);
            } else {
                socket = new Socket();
                socket.connect(new InetSocketAddress(smtpHost.trim(), smtpPort), 10_000);
            }
            socket.setSoTimeout(15_000);

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            expectCode(reader, "220");
            sendCommand(writer, "EHLO eams.local");
            expectCode(reader, "250");

            if (!implicitTls) {
                sendCommand(writer, "STARTTLS");
                expectCode(reader, "220");
                SSLSocket tlsSocket = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                        .createSocket(socket, smtpHost.trim(), smtpPort, true);
                tlsSocket.startHandshake();
                socket = tlsSocket;
                reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                sendCommand(writer, "EHLO eams.local");
                expectCode(reader, "250");
            }

            sendCommand(writer, "AUTH LOGIN");
            expectCode(reader, "334");
            sendCommand(writer, Base64.getEncoder().encodeToString(smtpUsername.trim().getBytes(StandardCharsets.UTF_8)));
            expectCode(reader, "334");
            sendCommand(writer, Base64.getEncoder().encodeToString(smtpPassword.replaceAll("\\s+", "").getBytes(StandardCharsets.UTF_8)));
            expectCode(reader, "235");

            sendCommand(writer, "MAIL FROM:<" + from + ">");
            expectCode(reader, "250");
            sendCommand(writer, "RCPT TO:<" + to + ">");
            expectCode(reader, "250");
            sendCommand(writer, "DATA");
            expectCode(reader, "354");

            String message = "From: EAMS <" + from + ">\r\n"
                    + "To: <" + to + ">\r\n"
                    + "Subject: " + subject + "\r\n"
                    + "MIME-Version: 1.0\r\n"
                    + "Content-Type: text/plain; charset=UTF-8\r\n\r\n"
                    + body.replace("\r\n", "\n").replace("\n", "\r\n").replace("\r\n.", "\r\n..")
                    + "\r\n.\r\n";
            writer.write(message);
            writer.flush();
            expectCode(reader, "250");

            sendCommand(writer, "QUIT");
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // ignore close errors
                }
            }
        }
    }

    private void sendCommand(BufferedWriter writer, String command) throws IOException {
        writer.write(command + "\r\n");
        writer.flush();
    }

    private void expectCode(BufferedReader reader, String codePrefix) throws IOException {
        String line;
        String lastLine = null;
        while ((line = reader.readLine()) != null) {
            lastLine = line;
            // Multi-line SMTP responses have '-' at index 3; final line has space or end.
            if (line.length() < 4 || line.charAt(3) != '-') {
                break;
            }
        }
        if (lastLine == null || !lastLine.startsWith(codePrefix)) {
            throw new IOException("Unexpected SMTP response (expected " + codePrefix + "): " + lastLine);
        }
    }
}

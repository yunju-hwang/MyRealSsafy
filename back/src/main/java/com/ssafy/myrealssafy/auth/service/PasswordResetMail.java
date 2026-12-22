package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import jakarta.mail.MessagingException;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PasswordResetMail {

    private static final Logger LOG = LoggerFactory.getLogger(PasswordResetMail.class);
    private static final String SENDER_NAME = "MyRealSsafy";
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json;
    private final String apiKey;
    private final String sender;
    private final String resetPage;
    private final JavaMailSenderImpl smtp;

    public PasswordResetMail(JsonMapper json, @Value("${app.auth.reset-mail-api-key}") String apiKey,
                             @Value("${app.auth.reset-mail-from}") String sender,
                             @Value("${app.auth.reset-page-url}") String resetPage,
                             @Value("${app.auth.smtp-host}") String smtpHost, @Value("${app.auth.smtp-port}") int smtpPort,
                             @Value("${app.auth.smtp-username}") String smtpUsername,
                             @Value("${app.auth.smtp-password}") String smtpPassword) {
        this.json = json;
        this.apiKey = apiKey;
        this.sender = sender;
        this.resetPage = resetPage;
        this.smtp = smtp(smtpHost, smtpPort, smtpUsername.strip(), smtpPassword);
    }

    public void requireConfigured() {
        if (smtp == null && (apiKey.isBlank() || sender.isBlank())) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                    "인증 이메일을 이용할 수 없습니다.");
        }
    }

    public void send(String email, String token) {
        // URL fragment로 전달해 최초 페이지 요청 URL에 토큰이 포함되지 않도록 한다.
        // 메일 제공자의 응답 시간이나 실패로 가입 여부를 알 수 없도록 결과를 기다리지 않는다.
        CompletableFuture.runAsync(() -> deliver(email, "[MyRealSsafy] 비밀번호 재설정 안내",
                """
                안녕하세요, 여행 계획 서비스 MyRealSsafy입니다.

                비밀번호를 바꾸려면 10분 안에 아래 링크를 열어 주세요.

                %s

                직접 요청하지 않으셨다면 이 메일을 무시해 주세요. 비밀번호는 바뀌지 않습니다.

                MyRealSsafy 드림
                """.formatted(resetPage + "#token=" + token)));
    }

    /** 가입 여부와 관계없이 보내는 메일이라 실패를 그대로 알려도 된다. */
    public void sendSignupVerification(String email, String code) {
        boolean sent = deliver(email, "[MyRealSsafy] 회원가입 인증 코드 안내", """
                안녕하세요, 여행 계획 서비스 MyRealSsafy입니다.

                회원가입을 계속하려면 가입 화면에 아래 인증 코드를 입력해 주세요.

                인증 코드: %s

                코드는 10분 동안 유효하며 한 번만 사용할 수 있습니다.
                직접 요청하지 않으셨다면 이 메일을 무시해 주세요. 계정은 만들어지지 않습니다.

                MyRealSsafy 드림
                """.formatted(code));
        if (!sent) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_DELIVERY_FAILED",
                    "인증 메일을 보내지 못했습니다. 이메일 주소를 확인하고 잠시 후 다시 시도해 주세요.");
        }
    }

    private static JavaMailSenderImpl smtp(String host, int port, String username, String password) {
        if (username.isBlank() || password.isBlank()) return null;
        var mailer = new JavaMailSenderImpl();
        mailer.setHost(host);
        mailer.setPort(port);
        mailer.setUsername(username);
        // Google은 앱 비밀번호를 네 글자씩 띄워 보여준다.
        mailer.setPassword(password.replaceAll("\\s", ""));
        mailer.setDefaultEncoding("UTF-8");
        var properties = mailer.getJavaMailProperties();
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.starttls.enable", "true");
        properties.setProperty("mail.smtp.starttls.required", "true");
        properties.setProperty("mail.smtp.connectiontimeout", "5000");
        properties.setProperty("mail.smtp.timeout", "10000");
        properties.setProperty("mail.smtp.writetimeout", "10000");
        return mailer;
    }

    private boolean deliver(String email, String subject, String text) {
        return smtp != null ? deliverBySmtp(email, subject, text) : deliverByResend(email, subject, text);
    }

    private boolean deliverBySmtp(String email, String subject, String text) {
        try {
            var message = smtp.createMimeMessage();
            var helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(smtp.getUsername(), SENDER_NAME);
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText(text);
            smtp.send(message);
            return true;
        } catch (MailAuthenticationException ex) {
            LOG.warn("SMTP login failed. Check MAIL_SMTP_USERNAME and the app password in MAIL_SMTP_PASSWORD");
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            // 예외 메시지에는 수신자 주소가 들어 있을 수 있어 종류만 남긴다.
            LOG.warn("SMTP delivery failed: {}", ex.getClass().getSimpleName());
        }
        return false;
    }

    private boolean deliverByResend(String email, String subject, String text) {
        String body = json.writeValueAsString(Map.of("from", sender, "to", List.of(email),
                "subject", subject, "text", text));
        var request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try {
            int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status / 100 == 2) return true;
            LOG.warn("Resend rejected the email: HTTP {}. A 403 usually means the sender domain is not verified", status);
        } catch (IOException ex) {
            LOG.warn("Resend delivery failed: {}", ex.getClass().getSimpleName());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return false;
    }
}

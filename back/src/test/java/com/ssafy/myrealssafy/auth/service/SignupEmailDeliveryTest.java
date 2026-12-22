package com.ssafy.myrealssafy.auth.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

class SignupEmailDeliveryTest {
    @Test
    @SuppressWarnings("unchecked")
    void failedDeliveryIsReportedAndCanBeRetriedImmediately() {
        var redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(1L);
        when(values.setIfAbsent(anyString(), eq("1"), any())).thenReturn(true);
        var mail = mock(PasswordResetMail.class);
        doThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_DELIVERY_FAILED", "")).when(mail).sendSignupVerification(any(), any());
        var service = new SignupEmailVerificationService(redis, mail, "test");
        assertEquals("MAIL_DELIVERY_FAILED", assertThrows(ApiException.class, () -> service.request("a@example.com", "ip")).code());
        verify(redis).delete(argThat((List<String> keys) -> keys.size() == 2 && keys.get(1).equals(keys.get(0) + ":cooldown")));
    }

    @Test
    void refusesToSendWithoutEncryptionAndNeverLeaksPassword() throws Exception {
        try (var server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            var received = new StringBuffer();
            var thread = new Thread(() -> {
                try (var socket = server.accept(); var in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
                    var out = socket.getOutputStream();
                    out.write("220 test\r\n".getBytes());
                    for (String line; (line = in.readLine()) != null; ) {
                        received.append(line);
                        out.write((line.startsWith("EHLO") ? "250-test\r\n250 AUTH PLAIN LOGIN\r\n" : "250 ok\r\n").getBytes());
                    }
                } catch (java.io.IOException ignored) { }
            });
            thread.start();
            var mail = mail(server.getLocalPort(), "sender@example.com", "abcd efgh");
            assertDoesNotThrow(mail::requireConfigured);
            assertEquals("MAIL_DELIVERY_FAILED", assertThrows(ApiException.class,
                    () -> mail.sendSignupVerification("a@example.com", "code")).code());
            thread.join(3_000);
            assertTrue(received.toString().startsWith("EHLO") && !received.toString().contains("AUTH"));
        }
    }

    @Test
    void requiresOneMailProvider() {
        assertThrows(ApiException.class, () -> mail(587, "", "").requireConfigured());
    }

    private static PasswordResetMail mail(int port, String username, String password) {
        return new PasswordResetMail(JsonMapper.builder().build(), "", "", "http://localhost", "127.0.0.1", port, username, password);
    }
}

package com.ssafy.myrealssafy.media;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;
import okhttp3.Dns;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 사용자가 붙여넣은 웹 이미지 주소를 내려받는다. 서버 내부망으로 요청을 보내는 데 악용되지 않도록 공인 주소만 허용한다. */
@Component
class RemoteImages {
    private static final Pattern DATA_URL = Pattern.compile("data:image/[a-z0-9.+-]{1,20};base64,", Pattern.CASE_INSENSITIVE);
    private static final int MAX_REDIRECTS = 3;
    private final Semaphore slots = new Semaphore(8);
    private final OkHttpClient http = new OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
            .followRedirects(false).followSslRedirects(false)
            .connectTimeout(Duration.ofSeconds(3)).readTimeout(Duration.ofSeconds(5)).callTimeout(Duration.ofSeconds(8))
            // 검사한 주소로 그대로 접속하므로 검사 뒤 DNS 응답을 바꿔도 우회할 수 없다.
            .dns(RemoteImages::publicAddresses)
            .addNetworkInterceptor(chain -> {
                var connection = chain.connection();
                if (connection == null || !isPublic(connection.route().socketAddress().getAddress())) throw new IOException("blocked address");
                return chain.proceed(chain.request());
            }).build();

    byte[] fetch(String value) {
        String text = value.strip();
        var data = DATA_URL.matcher(text);
        if (data.lookingAt()) return decode(text.substring(data.end()));
        var url = HttpUrl.parse(text);
        if (!slots.tryAcquire()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_DOWNLOAD_BUSY", "이미지를 가져오는 요청이 많습니다. 잠시 후 다시 시도해 주세요.");
        }
        try {
            for (int attempt = 0; attempt <= MAX_REDIRECTS; attempt++) {
                requireAllowed(url);
                var request = new Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (compatible; ImageFetcher/1.0)")
                        .header("Accept", "image/webp,image/png,image/jpeg,image/gif;q=0.9").build();
                try (var response = http.newCall(request).execute()) {
                    if (response.isRedirect()) {
                        url = url.resolve(response.header("Location", ""));
                        continue;
                    }
                    if (!response.isSuccessful() || response.body() == null) throw failed();
                    if (response.body().contentLength() > LocalImages.MAX_BYTES) throw LocalImages.tooLarge();
                    // 길이를 알려주지 않거나 압축된 응답도 상한까지만 읽는다.
                    byte[] bytes = response.body().byteStream().readNBytes((int) LocalImages.MAX_BYTES + 1);
                    if (bytes.length > LocalImages.MAX_BYTES) throw LocalImages.tooLarge();
                    return bytes;
                }
            }
            throw failed();
        } catch (IOException ex) {
            throw failed();
        } finally {
            slots.release();
        }
    }

    private static byte[] decode(String encoded) {
        try {
            byte[] bytes = Base64.getMimeDecoder().decode(encoded);
            if (bytes.length > LocalImages.MAX_BYTES) throw LocalImages.tooLarge();
            return bytes;
        } catch (IllegalArgumentException ex) {
            throw invalidUrl();
        }
    }

    static void requireAllowed(HttpUrl url) {
        if (url == null || !url.username().isEmpty() || !url.password().isEmpty() || (url.port() != 80 && url.port() != 443)) throw invalidUrl();
        // IP를 직접 적은 주소는 DNS 조회를 거치지 않으므로 여기서 확인한다.
        String host = url.host();
        if (host.contains(":") || host.matches("[0-9.]+")) {
            try {
                if (!isPublic(InetAddress.getByName(host))) throw invalidUrl();
            } catch (UnknownHostException ex) {
                throw invalidUrl();
            }
        }
    }

    private static List<InetAddress> publicAddresses(String host) throws UnknownHostException {
        var addresses = Dns.SYSTEM.lookup(host);
        if (addresses.isEmpty() || !addresses.stream().allMatch(RemoteImages::isPublic)) throw new UnknownHostException("blocked address");
        return addresses;
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                || address.isMulticastAddress()) return false;
        byte[] raw = address.getAddress();
        int a = raw[0] & 0xff, b = raw[1] & 0xff, c = raw[2] & 0xff;
        if (address instanceof Inet4Address) {
            return a != 0 && a < 240 && !(a == 100 && b >= 64 && b < 128) && !(a == 192 && b == 0 && (c == 0 || c == 2))
                    && !(a == 198 && (b == 18 || b == 19 || (b == 51 && c == 100))) && !(a == 203 && b == 0 && c == 113);
        }
        // 전역 IPv6(2000::/3)만 허용하고, IPv4를 감싸는 6to4·Teredo와 문서용 대역은 제외한다.
        int second = (c << 8) | (raw[3] & 0xff);
        return (a & 0xe0) == 0x20 && !(a == 0x20 && b == 0x02) && !(a == 0x20 && b == 0x01 && (second == 0 || second == 0x0db8));
    }

    private static ApiException invalidUrl() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE_URL", "http 또는 https로 시작하는 이미지 주소를 확인해 주세요.");
    }

    private static ApiException failed() {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "IMAGE_DOWNLOAD_FAILED",
                "이 주소에서 이미지를 가져오지 못했습니다. 이미지를 복사해 붙여넣거나 저장한 뒤 업로드해 주세요.");
    }
}

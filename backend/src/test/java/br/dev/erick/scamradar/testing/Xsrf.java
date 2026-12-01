package br.dev.erick.scamradar.testing;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.Arrays;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Sends the CSRF token the way the Angular front does (XSRF-TOKEN cookie echoed in the X-XSRF-TOKEN header).
 * Spring Security's csrf() test helper is avoided on purpose: it swaps the cookie repository of the shared context.
 */
public final class Xsrf {

    private static final String TOKEN = "test-xsrf-token";

    private Xsrf() {}

    public static RequestPostProcessor xsrf() {
        return request -> {
            var cookies = new ArrayList<Cookie>();
            if (request.getCookies() != null) {
                cookies.addAll(Arrays.asList(request.getCookies()));
            }
            cookies.add(new Cookie("XSRF-TOKEN", TOKEN));
            request.setCookies(cookies.toArray(Cookie[]::new));
            request.addHeader("X-XSRF-TOKEN", TOKEN);
            return request;
        };
    }
}

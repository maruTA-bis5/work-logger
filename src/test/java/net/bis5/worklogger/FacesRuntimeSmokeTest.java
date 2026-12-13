package net.bis5.worklogger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class FacesRuntimeSmokeTest {

    @TestHTTPResource
    URL baseUrl;

    private HttpResponse<String> get(String path) throws Exception {
        var client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).followRedirects(HttpClient.Redirect.NEVER).build();
        var request = HttpRequest.newBuilder(URI.create(baseUrl.toString() + path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void loginPageRendersWithPrimeFaces() throws Exception {
        var response = get("login.xhtml");

        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.body().contains("j_security_check"), response.body());
        assertTrue(response.body().contains("ui-inputfield") || response.body().contains("ui-inputtext"),
                response.body());
    }

    @Test
    void protectedPageRequiresAuthentication() throws Exception {
        var response = get("index.xhtml");

        assertEquals(401, response.statusCode());
        assertEquals("/login.xhtml", response.headers().firstValue("Location").orElse(null));
    }
}

package com.sentinal.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PwnedPasswordServiceTest {

    @Test
    void detectsCompromisedPasswordUsingKAnonymityPrefix() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String sha1 = PwnedPasswordService.sha1HexUpper("password123");
        String prefix = sha1.substring(0, 5);
        String suffix = sha1.substring(5);

        server.expect(requestTo("https://api.pwnedpasswords.com/range/" + prefix))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Add-Padding", "true"))
                .andRespond(withSuccess(
                        "00000000000000000000000000000000000:0\n" + suffix + ":14285\n",
                        MediaType.TEXT_PLAIN
                ));

        PwnedPasswordService service = new PwnedPasswordService(
                builder.build(),
                true,
                "https://api.pwnedpasswords.com/range"
        );

        assertThat(service.isCompromised("password123")).isTrue();
        server.verify();
    }

    @Test
    void allowsNonCompromisedPasswordAndFailsOpenOnErrors() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String prefix = PwnedPasswordService.sha1HexUpper("unique-correct-horse").substring(0, 5);

        server.expect(requestTo("https://api.pwnedpasswords.com/range/" + prefix))
                .andRespond(withSuccess("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA:2\n", MediaType.TEXT_PLAIN));
        server.expect(requestTo("https://api.pwnedpasswords.com/range/" + prefix))
                .andRespond(withServerError());

        PwnedPasswordService service = new PwnedPasswordService(
                builder.build(),
                true,
                "https://api.pwnedpasswords.com/range"
        );

        assertThat(service.isCompromised("unique-correct-horse")).isFalse();
        assertThat(service.isCompromised("unique-correct-horse")).isFalse();
        server.verify();
    }

    @Test
    void skipsLookupWhenDisabled() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PwnedPasswordService service = new PwnedPasswordService(
                builder.build(),
                false,
                "https://api.pwnedpasswords.com/range"
        );

        assertThat(service.isCompromised("password123")).isFalse();
        server.verify();
    }
}

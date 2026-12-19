package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.ClientPlatform;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class ClientPlatformTest {

    @ParameterizedTest
    @CsvSource({
            "WEB, WEB",
            "web, WEB",
            "IOS, IOS",
            "ios, IOS",
            "ANDROID, ANDROID",
            "ANDROID_TV, ANDROID_TV",
            "APPLE_TV, APPLE_TV",
            "tvOS, APPLE_TV",
            "  apple_tv  , APPLE_TV",
            "UNKNOWN_CLIENT, WEB"
    })
    void shouldResolveClientPlatformFromHeader_whenHeaderProvided(
            final String headerValue,
            final ClientPlatform expected) {
        // Given / When
        final ClientPlatform resolved = ClientPlatform.fromHeader(headerValue);

        // Then
        assertThat(resolved).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void shouldDefaultToWeb_whenHeaderIsNullOrBlank(final String headerValue) {
        // Given / When
        final ClientPlatform resolved = ClientPlatform.fromHeader(headerValue);

        // Then
        assertThat(resolved).isEqualTo(ClientPlatform.WEB);
    }

    @ParameterizedTest
    @CsvSource({
            "WEB, false, false",
            "IOS, false, true",
            "ANDROID, false, false",
            "ANDROID_TV, true, false",
            "APPLE_TV, true, true"
    })
    void shouldClassifyPlatformCapabilities_whenQueried(
            final ClientPlatform platform,
            final boolean expectedTv,
            final boolean expectedApple) {
        // Given / When / Then
        assertThat(platform.isTvPlatform()).isEqualTo(expectedTv);
        assertThat(platform.isApplePlatform()).isEqualTo(expectedApple);
    }
}

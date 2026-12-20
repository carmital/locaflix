package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.locaflix.server.config.LocaflixAppProperties;
import com.locaflix.server.config.LocaflixNetworkProperties;
import com.locaflix.server.service.MdnsService;
import javax.jmdns.JmDNS;
import javax.jmdns.ServiceInfo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.env.MockEnvironment;

class MdnsServiceTest {

    @Test
    void shouldRegisterLocaflixMdnsServiceAndCloseCleanly_whenEnabled() throws Exception {
        // Given
        final JmDNS jmDns = mock(JmDNS.class);
        final LocaflixNetworkProperties networkProps = new LocaflixNetworkProperties(
                true, "_locaflix._tcp.local.", "LocaflixHome");
        final LocaflixAppProperties appProps = new LocaflixAppProperties("0.1.0", "Locaflix Home Server");
        final MdnsService mdnsService = new MdnsService(networkProps, appProps, new MockEnvironment(), _ -> jmDns);

        // When
        final boolean started = mdnsService.registerService(8080);
        final boolean isRegisteredWhileRunning = mdnsService.isRegistered();
        mdnsService.shutdown();

        // Then
        assertThat(started).isTrue();
        assertThat(isRegisteredWhileRunning).isTrue();
        assertThat(mdnsService.isRegistered()).isFalse();

        final ArgumentCaptor<ServiceInfo> infoCaptor = ArgumentCaptor.forClass(ServiceInfo.class);
        verify(jmDns).registerService(infoCaptor.capture());
        assertThat(infoCaptor.getValue().getType()).isEqualTo("_locaflix._tcp.local.");
        assertThat(infoCaptor.getValue().getName()).isEqualTo("LocaflixHome");
        assertThat(infoCaptor.getValue().getPort()).isEqualTo(8080);

        verify(jmDns).unregisterAllServices();
        verify(jmDns).close();
    }

    @Test
    void shouldSkipRegistration_whenMdnsIsDisabled() throws Exception {
        // Given
        final JmDNS jmDns = mock(JmDNS.class);
        final LocaflixNetworkProperties networkProps = new LocaflixNetworkProperties(
                false, "_locaflix._tcp.local.", "LocaflixHome");
        final LocaflixAppProperties appProps = new LocaflixAppProperties("0.1.0", "Locaflix Home Server");
        final MdnsService mdnsService = new MdnsService(networkProps, appProps, new MockEnvironment(), _ -> jmDns);

        // When
        final boolean started = mdnsService.registerService(8080);

        // Then
        assertThat(started).isFalse();
        assertThat(mdnsService.isRegistered()).isFalse();
        verify(jmDns, never()).registerService(any());
    }
}

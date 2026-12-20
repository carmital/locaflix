package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixAppProperties;
import com.locaflix.server.config.LocaflixNetworkProperties;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.jmdns.JmDNS;
import javax.jmdns.ServiceInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class MdnsService {

    @FunctionalInterface
    public interface JmDnsFactory {
        JmDNS create(final InetAddress address) throws IOException;
    }

    private final LocaflixNetworkProperties networkProperties;
    private final LocaflixAppProperties appProperties;
    private final Environment environment;
    private final JmDnsFactory jmDnsFactory;

    private final AtomicBoolean registered = new AtomicBoolean(false);
    private volatile JmDNS jmDns;

    @Autowired
    public MdnsService(
            final LocaflixNetworkProperties networkProperties,
            final LocaflixAppProperties appProperties,
            final Environment environment) {
        this(networkProperties, appProperties, environment, JmDNS::create);
    }

    public MdnsService(
            final LocaflixNetworkProperties networkProperties,
            final LocaflixAppProperties appProperties,
            final Environment environment,
            final JmDnsFactory jmDnsFactory) {
        this.networkProperties = networkProperties;
        this.appProperties = appProperties;
        this.environment = environment;
        this.jmDnsFactory = jmDnsFactory;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void announceOnStartup() {
        if (!networkProperties.mdnsEnabled()) {
            log.debug("mDNS announcer disabled by configuration");
            return;
        }
        final int port = environment.getProperty("local.server.port", Integer.class,
                environment.getProperty("server.port", Integer.class, 8080));
        registerService(port);
    }

    public boolean registerService(final int port) {
        if (!networkProperties.mdnsEnabled()) {
            return false;
        }
        if (!registered.compareAndSet(false, true)) {
            return true;
        }
        try {
            final InetAddress lanAddress = resolveLanAddress();
            final JmDNS instance = jmDnsFactory.create(lanAddress);
            this.jmDns = instance;

            final Map<String, String> txtProperties = Map.of(
                    "version", appProperties.version(),
                    "serverName", appProperties.serverName(),
                    "healthPath", "/api/v1/health");
            final ServiceInfo serviceInfo = ServiceInfo.create(
                    networkProperties.mdnsServiceType(),
                    networkProperties.mdnsServiceName(),
                    port,
                    0,
                    0,
                    txtProperties);

            instance.registerService(serviceInfo);
            log.info("Announced mDNS service type={} name={} host={} port={}",
                    networkProperties.mdnsServiceType(),
                    networkProperties.mdnsServiceName(),
                    lanAddress.getHostAddress(),
                    port);
            return true;
        } catch (final IOException ex) {
            registered.set(false);
            log.warn("Failed to start mDNS announcer: {}", ex.getMessage());
            return false;
        }
    }

    @PreDestroy
    public void shutdown() {
        final JmDNS instance = this.jmDns;
        this.jmDns = null;
        registered.set(false);
        if (instance != null) {
            try {
                instance.unregisterAllServices();
                instance.close();
                log.info("Closed mDNS announcer cleanly");
            } catch (final IOException ex) {
                log.debug("Error closing JmDNS instance: {}", ex.getMessage());
            }
        }
    }

    public boolean isRegistered() {
        return registered.get();
    }

    private static InetAddress resolveLanAddress() throws IOException {
        final Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        if (interfaces != null) {
            while (interfaces.hasMoreElements()) {
                final NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) {
                    continue;
                }
                final Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    final InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        return addr;
                    }
                }
            }
        }
        return InetAddress.getLocalHost();
    }
}

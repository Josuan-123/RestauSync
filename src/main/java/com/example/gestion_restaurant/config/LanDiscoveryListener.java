package com.example.gestion_restaurant.config;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import javax.jmdns.JmDNS;
import javax.jmdns.ServiceInfo;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Advertises the current WildFly address via DNS-SD and rebinds when the PC changes networks. */
@WebListener
public class LanDiscoveryListener implements ServletContextListener {
    private static final String SERVICE_TYPE = "_restaurant._tcp.local.";
    private final AtomicBoolean running = new AtomicBoolean();
    private final Map<String, JmDNS> advertisements = new ConcurrentHashMap<>();
    private Thread watcher;
    private ServletContext context;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        context = event.getServletContext();
        running.set(true);
        watcher = new Thread(this::watchInterfaces, "maison-fourchette-network-discovery");
        watcher.setDaemon(true);
        watcher.start();
        context.log("Découverte mobile locale activée (mDNS, service " + SERVICE_TYPE + ")");
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        running.set(false);
        if (watcher != null) watcher.interrupt();
        closeAll();
    }

    private void watchInterfaces() {
        while (running.get()) {
            try {
                refreshAdvertisements();
                Thread.sleep(4_000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception ex) {
                context.log("Impossible de publier la découverte mobile sur le réseau", ex);
                try { Thread.sleep(4_000); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); break; }
            }
        }
    }

    private synchronized void refreshAdvertisements() throws Exception {
        Map<String, InetAddress> addresses = localAddresses();
        for (String existing : advertisements.keySet()) {
            if (!addresses.containsKey(existing)) close(existing);
        }
        int httpPort = advertisedHttpPort();
        String contextPath = context.getContextPath().isEmpty() ? "/" : context.getContextPath();
        for (Map.Entry<String, InetAddress> entry : addresses.entrySet()) {
            if (advertisements.containsKey(entry.getKey())) continue;
            try {
                String instance = "maison-fourchette-" + entry.getKey().replace('.', '-');
                JmDNS dns = JmDNS.create(entry.getValue(), instance);
                Map<String, String> properties = new LinkedHashMap<>();
                properties.put("app", "maison-fourchette");
                properties.put("api", "/api/v1");
                properties.put("context", contextPath);
                properties.put("currency", "MGA");
                ServiceInfo service = ServiceInfo.create(SERVICE_TYPE, "MaisonFourchette-" + entry.getKey().replace('.', '-'), httpPort, 0, 0, properties);
                dns.registerService(service);
                advertisements.put(entry.getKey(), dns);
                context.log("API client annoncée sur " + entry.getKey() + ":" + httpPort + contextPath);
            } catch (Exception ex) {
                context.log("Interface ignorée pour la découverte mobile: " + entry.getKey(), ex);
            }
        }
    }

    /** WildFly listens on jboss.http.port + port-offset. 8080 is often already taken on this PC. */
    private int advertisedHttpPort() {
        Integer explicit = Integer.getInteger("restaurant.http.port");
        if (explicit != null && explicit > 0 && explicit < 65536) return explicit;
        int base = Integer.getInteger("jboss.http.port", 8080);
        int offset = Integer.getInteger("jboss.socket.binding.port-offset", 0);
        return base + offset;
    }

    private Map<String, InetAddress> localAddresses() throws Exception {
        Map<String, InetAddress> found = new LinkedHashMap<>();
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        if (interfaces == null) return found;
        for (NetworkInterface nic : Collections.list(interfaces)) {
            if (!reachableLan(nic)) continue;
            for (InetAddress address : Collections.list(nic.getInetAddresses())) {
                if (address instanceof Inet4Address && isLanAddress(address)) {
                    found.put(address.getHostAddress(), address);
                }
            }
        }
        return found;
    }

    private boolean reachableLan(NetworkInterface nic) throws Exception {
        if (!nic.isUp() || nic.isLoopback() || nic.isPointToPoint() || nic.isVirtual()) return false;
        String label = (nic.getName() + " " + nic.getDisplayName()).toLowerCase(Locale.ROOT);
        for (String token : new String[]{"virtual", "hyper-v", "vethernet", "wsl", "docker", "vmware",
                "virtualbox", "vbox", "bluetooth", "tunnel", "teredo", "loopback", "npcap", "miniport"}) {
            if (label.contains(token)) return false;
        }
        return true;
    }

    private boolean isLanAddress(InetAddress address) {
        if (address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isAnyLocalAddress()) return false;
        byte[] raw = address.getAddress();
        int first = raw[0] & 0xff;
        int second = raw[1] & 0xff;
        if (first == 10 || (first == 192 && second == 168)) return true;
        return first == 172 && second >= 16 && second <= 31;
    }

    private synchronized void close(String key) {
        JmDNS dns = advertisements.remove(key);
        if (dns != null) try { dns.close(); } catch (Exception ex) { context.log("Fermeture mDNS impossible", ex); }
    }

    private synchronized void closeAll() {
        for (String key : advertisements.keySet().toArray(String[]::new)) close(key);
    }
}

package com.limelight.computers;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Prancheta: descobre se um endereço passa pelo cabo ou pelo Wi-Fi, e acha o PC pelo cabo.
 *
 * Com a "Ancoragem USB" ligada, o tablet cria uma rede só dele com o PC. O Android não mostra essa
 * rede no ConnectivityManager e o Artemis não a procura: ele fica no endereço salvo, que costuma ser
 * o do Wi-Fi. Aqui a interface do cabo é lida direto do sistema.
 */
public final class CableLink {
    public enum Kind { CABLE, WIFI }

    private static final int CONNECT_TIMEOUT_MS = 250;
    private static final int SCAN_THREADS = 64;
    private static final long RESCAN_MS = 10_000;

    /** Interface de cabo com IPv4. */
    static final class Link {
        final String name;
        final byte[] self;
        final int prefix;

        Link(String name, byte[] self, int prefix) {
            this.name = name;
            this.self = self;
            this.prefix = prefix;
        }

        String key() {
            return name + "/" + ipString(self) + "/" + prefix;
        }
    }

    private static String scannedKey;
    private static long scannedAt;
    private static List<String> scannedHosts = Collections.emptyList();

    private CableLink() {}

    /** Rede criada pelo próprio tablet no cabo USB: do outro lado só existe o PC. */
    static boolean isTetherName(String name) {
        return name.startsWith("rndis") || name.startsWith("ncm") || name.startsWith("usb");
    }

    static Kind kindOfInterface(String name) {
        if (isTetherName(name) || name.startsWith("eth")) return Kind.CABLE;
        if (name.contains("wlan")) return Kind.WIFI;
        return null;
    }

    static boolean sameNetwork(byte[] a, byte[] b, int prefix) {
        if (a.length != b.length || prefix <= 0 || prefix > a.length * 8) return false;
        for (int bit = 0; bit < prefix; bit++) {
            int mask = 0x80 >> (bit % 8);
            if ((a[bit / 8] & mask) != (b[bit / 8] & mask)) return false;
        }
        return true;
    }

    private static String ipString(byte[] ip) {
        return (ip[0] & 0xff) + "." + (ip[1] & 0xff) + "." + (ip[2] & 0xff) + "." + (ip[3] & 0xff);
    }

    /** Só aceita IP escrito por extenso: um nome exigiria DNS, que não pode rodar na tela. */
    private static byte[] parseLiteral(String address) {
        if (address == null) return null;
        String host = address.replace("[", "").replace("]", "");
        int scope = host.indexOf('%');
        if (scope >= 0) host = host.substring(0, scope);
        if (!host.matches("\\d{1,3}(\\.\\d{1,3}){3}") && !host.contains(":")) return null;
        try {
            return InetAddress.getByName(host).getAddress();
        } catch (Exception e) {
            return null;
        }
    }

    /** Por onde passa a conexão com este endereço, ou null se não der para saber. */
    public static Kind kindOf(String address) {
        byte[] target = parseLiteral(address);
        if (target == null) return null;
        Kind best = null;
        int bestPrefix = 0;
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                Kind kind = kindOfInterface(nif.getName());
                if (kind == null || !nif.isUp()) continue;
                for (InterfaceAddress ia : nif.getInterfaceAddresses()) {
                    int prefix = ia.getNetworkPrefixLength();
                    // fe80:: existe em toda interface, então não diz por onde passa
                    if (ia.getAddress().isLinkLocalAddress() && !(ia.getAddress() instanceof Inet4Address)) continue;
                    if (prefix > bestPrefix && sameNetwork(target, ia.getAddress().getAddress(), prefix)) {
                        best = kind;
                        bestPrefix = prefix;
                    }
                }
            }
        } catch (Exception e) {
            return null;
        }
        return best;
    }

    private static List<Link> tetherLinks() {
        List<Link> links = new ArrayList<>();
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!isTetherName(nif.getName()) || !nif.isUp()) continue;
                for (InterfaceAddress ia : nif.getInterfaceAddresses()) {
                    if (ia.getAddress() instanceof Inet4Address) {
                        links.add(new Link(nif.getName(), ia.getAddress().getAddress(), ia.getNetworkPrefixLength()));
                    }
                }
            }
        } catch (Exception e) {
            // Sem lista de interfaces: segue pelo caminho normal do Artemis
        }
        return links;
    }

    /** Endereços na ponta do cabo USB com a porta do Sunshine aberta. Lista vazia se não há cabo. */
    public static synchronized List<String> hostsOnCable(int port) throws InterruptedException {
        List<Link> links = tetherLinks();
        if (links.isEmpty()) {
            scannedKey = null;
            return Collections.emptyList();
        }

        StringBuilder key = new StringBuilder().append(port);
        for (Link link : links) key.append('|').append(link.key());

        long now = System.nanoTime() / 1_000_000L;
        boolean sameCable = key.toString().equals(scannedKey);
        if (sameCable && (!scannedHosts.isEmpty() || now - scannedAt < RESCAN_MS)) {
            return scannedHosts;
        }

        List<String> found = new ArrayList<>();
        for (Link link : links) found.addAll(scan(link, port));
        scannedKey = key.toString();
        scannedAt = System.nanoTime() / 1_000_000L;
        scannedHosts = found;
        return found;
    }

    /** O PC achado antes parou de responder: procura de novo depois do intervalo. */
    public static synchronized void forgetHosts() {
        scannedHosts = Collections.emptyList();
    }

    static List<String> scan(Link link, int port) throws InterruptedException {
        List<String> found = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool = Executors.newFixedThreadPool(SCAN_THREADS);
        try {
            for (int last = 1; last < 255; last++) {
                byte[] ip = link.self.clone();
                if ((ip[3] & 0xff) == last) continue; // o próprio tablet
                ip[3] = (byte) last;
                if (!sameNetwork(ip, link.self, link.prefix)) continue;
                String host = ipString(ip);
                pool.execute(() -> {
                    try (Socket socket = new Socket()) {
                        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
                        found.add(host);
                    } catch (Exception ignored) {
                        // Ninguém nesse endereço
                    }
                });
            }
            pool.shutdown();
            pool.awaitTermination(3, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        return new ArrayList<>(found);
    }
}

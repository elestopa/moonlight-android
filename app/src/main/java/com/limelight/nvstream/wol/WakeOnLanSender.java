package com.limelight.nvstream.wol;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import java.io.IOException;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

import android.util.Base64;

import com.limelight.LimeLog;
import com.limelight.nvstream.http.ComputerDetails;

public class WakeOnLanSender {
    // These ports will always be tried as-is.
    private static final int[] STATIC_PORTS_TO_TRY = new int[] {
        9, // Standard WOL port (privileged port)
        47009, // Port opened by Moonlight Internet Hosting Tool for WoL (non-privileged port)
    };

    // These ports will be offset by the base port number (47989) to support alternate ports.
    private static final int[] DYNAMIC_PORTS_TO_TRY = new int[] {
        47998, 47999, 48000, 48002, 48010, // Ports opened by GFE
    };

    // Optional Wake-on-LAN port forwarded on the user's router (0 = none). Read from the
    // settings before each send; see sendWolPacket(Context, ComputerDetails).
    private static int extraPort = 0;

    // The port and address are no longer in the settings (adding the PC by its DDNS name or
    // public IP does the same), but values saved by older versions are still used.
    public static final String PREF_WOL_PORT = "edit_wol_port";
    public static final String PREF_WOL_HOST = "edit_wol_host";
    public static final String PREF_WOL_URL = "edit_wol_url";

    // Don't hit the relay again for the same PC within this time (the shortcut
    // path retries the wake up to 10 times while it polls).
    private static final long RELAY_MIN_INTERVAL_MS = 20000;
    private static final Map<String, Long> lastRelayCall = new HashMap<>();

    /** Result of a wake attempt through the HTTP relay. */
    public enum RelayResult { NOT_CONFIGURED, SKIPPED_RECENT, OK, FAILED }

    private static void sendPacketsForAddress(InetAddress address, int httpPort, DatagramSocket sock, byte[] payload) throws IOException {
        IOException lastException = null;
        boolean sentWolPacket = false;

        // Try the user's forwarded port first
        if (extraPort > 0 && extraPort <= 65535) {
            try {
                DatagramPacket dp = new DatagramPacket(payload, payload.length);
                dp.setAddress(address);
                dp.setPort(extraPort);
                sock.send(dp);
                sentWolPacket = true;
            } catch (IOException e) {
                e.printStackTrace();
                lastException = e;
            }
        }

        // Try the static ports
        for (int port : STATIC_PORTS_TO_TRY) {
            try {
                DatagramPacket dp = new DatagramPacket(payload, payload.length);
                dp.setAddress(address);
                dp.setPort(port);
                sock.send(dp);
                sentWolPacket = true;
            } catch (IOException e) {
                e.printStackTrace();
                lastException = e;
            }
        }

        // Try the dynamic ports
        for (int port : DYNAMIC_PORTS_TO_TRY) {
            try {
                DatagramPacket dp = new DatagramPacket(payload, payload.length);
                dp.setAddress(address);
                dp.setPort((port - 47989) + httpPort);
                sock.send(dp);
                sentWolPacket = true;
            } catch (IOException e) {
                e.printStackTrace();
                lastException = e;
            }
        }

        if (!sentWolPacket) {
            throw lastException;
        }
    }
    
    /**
     * Sends the magic packet using the optional settings for waking the PC over the
     * Internet: an extra UDP port forwarded on the router and an extra address
     * (DDNS name or public IP). Both are empty by default. Also calls the HTTP
     * relay when one is set (see sendViaRelay). Blocking: call it off the UI thread.
     */
    public static RelayResult sendWolPacket(Context context, ComputerDetails computer) throws IOException {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        int port = 0;
        try {
            port = Integer.parseInt(prefs.getString(PREF_WOL_PORT, "0").trim());
        } catch (NumberFormatException ignored) {
        }
        String host = prefs.getString(PREF_WOL_HOST, "").trim();

        IOException udpException = null;
        try {
            sendWolPacket(computer, host.isEmpty() ? null : host, port);
        } catch (IOException e) {
            udpException = e;
        }

        // The magic packet can't cross the router on its own, so also ask the
        // always-on device at home (if configured) to send it for us.
        RelayResult relay = sendViaRelay(prefs.getString(PREF_WOL_URL, ""), computer);
        if (udpException != null && relay != RelayResult.OK && relay != RelayResult.SKIPPED_RECENT) {
            throw udpException;
        }
        return relay;
    }

    /**
     * Asks a device that is always on at home (Home Assistant, a router, a Raspberry Pi...)
     * to send the magic packet.
     * Sends an HTTP POST with a JSON body {"mac": "...", "name": "..."}, then a plain GET if the
     * POST isn't accepted.
     * {mac} and {name} in the URL are replaced too, and user:password@ in the URL is sent
     * as HTTP Basic authentication. Blocking: call it off the UI thread.
     */
    public static RelayResult sendViaRelay(String urlTemplate, ComputerDetails computer) {
        if (urlTemplate == null || urlTemplate.trim().isEmpty() || computer.macAddress == null) {
            return RelayResult.NOT_CONFIGURED;
        }

        String mac = computer.macAddress.toUpperCase(Locale.ROOT);
        synchronized (lastRelayCall) {
            Long last = lastRelayCall.get(mac);
            long now = System.currentTimeMillis();
            if (last != null && now - last < RELAY_MIN_INTERVAL_MS) {
                return RelayResult.SKIPPED_RECENT;
            }
            lastRelayCall.put(mac, now);
        }

        String name = computer.name != null ? computer.name : "";
        try {
            String urlString = urlTemplate.trim()
                    .replace("{mac}", mac)
                    .replace("{name}", java.net.URLEncoder.encode(name, "UTF-8"));
            if (!urlString.contains("://")) {
                urlString = "http://" + urlString;
            }
            URL url = new URL(urlString);

            // POST with JSON for Home Assistant and similar. Some services and simple
            // web scripts only take a plain GET,
            // so fall back to it if the POST isn't accepted.
            for (String method : new String[] {"POST", "GET"}) {
                int code = relayRequest(url, method, mac, name);
                LimeLog.info("WoL relay answered HTTP " + code + " to " + method);
                if (code >= 200 && code < 300) {
                    return RelayResult.OK;
                }
            }
        } catch (Exception e) {
            LimeLog.warning("WoL relay failed: " + e);
        }

        // Let the user retry right away after a failure
        synchronized (lastRelayCall) {
            lastRelayCall.remove(mac);
        }
        return RelayResult.FAILED;
    }

    private static int relayRequest(URL url, String method, String mac, String name) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        try {
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestMethod(method);
            if (url.getUserInfo() != null) {
                String auth = Base64.encodeToString(
                        java.net.URLDecoder.decode(url.getUserInfo(), "UTF-8").getBytes(StandardCharsets.UTF_8),
                        Base64.NO_WRAP);
                conn.setRequestProperty("Authorization", "Basic " + auth);
            }

            if ("POST".equals(method)) {
                String body = "{\"mac\":\"" + mac + "\",\"name\":\"" + jsonEscape(name) + "\"}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(bytes);
                }
            }

            return conn.getResponseCode();
        } finally {
            conn.disconnect();
        }
    }

    private static String jsonEscape(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c < 0x20) {
                sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static void sendWolPacket(ComputerDetails computer) throws IOException {
        sendWolPacket(computer, null, 0);
    }

    public static synchronized void sendWolPacket(ComputerDetails computer, String extraHost, int port) throws IOException {
        extraPort = port;
        byte[] payload = createWolPayload(computer);
        IOException lastException = null;
        boolean sentWolPacket = false;

        try (final DatagramSocket sock = new DatagramSocket(0)) {
            // Try all resolved remote and local addresses and broadcast addresses.
            // The broadcast address is required to avoid stale ARP cache entries
            // making the sleeping machine unreachable.
            ComputerDetails.AddressTuple extraAddress = null;
            if (extraHost != null) {
                int httpPort = computer.manualAddress != null ? computer.manualAddress.port :
                        computer.remoteAddress != null ? computer.remoteAddress.port : 47989;
                extraAddress = new ComputerDetails.AddressTuple(extraHost, httpPort);
            }
            for (ComputerDetails.AddressTuple address : new ComputerDetails.AddressTuple[] {
                    computer.localAddress, computer.remoteAddress,
                    computer.manualAddress, computer.ipv6Address,
                    extraAddress,
            }) {
                if (address == null) {
                    continue;
                }

                try {
                    sendPacketsForAddress(InetAddress.getByName("255.255.255.255"), address.port, sock, payload);
                    sentWolPacket = true;
                } catch (IOException e) {
                    e.printStackTrace();
                    lastException = e;
                }

                try {
                    for (InetAddress resolvedAddress : InetAddress.getAllByName(address.address)) {
                        try {
                            sendPacketsForAddress(resolvedAddress, address.port, sock, payload);
                            sentWolPacket = true;
                        } catch (IOException e) {
                            e.printStackTrace();
                            lastException = e;
                        }
                    }
                } catch (IOException e) {
                    // We may have addresses that don't resolve on this subnet,
                    // but don't throw and exit the whole function if that happens.
                    // We'll throw it at the end if we didn't send a single packet.
                    e.printStackTrace();
                    lastException = e;
                }
            }
        }

        // Propagate the DNS resolution exception if we didn't
        // manage to get a single packet out to the host.
        if (!sentWolPacket && lastException != null) {
            throw lastException;
        }
    }
    
    private static byte[] macStringToBytes(String macAddress) {
        byte[] macBytes = new byte[6];

        try (@SuppressWarnings("resource")
             final Scanner scan = new Scanner(macAddress).useDelimiter(":")
        ) {
            for (int i = 0; i < macBytes.length && scan.hasNext(); i++) {
                try {
                    macBytes[i] = (byte) Integer.parseInt(scan.next(), 16);
                } catch (NumberFormatException e) {
                    LimeLog.warning("Malformed MAC address: " + macAddress + " (index: " + i + ")");
                    break;
                }
            }
            return macBytes;
        }
    }
    
    private static byte[] createWolPayload(ComputerDetails computer) {
        byte[] payload = new byte[102];
        byte[] macAddress = macStringToBytes(computer.macAddress);
        int i;
        
        // 6 bytes of FF
        for (i = 0; i < 6; i++) {
            payload[i] = (byte)0xFF;
        }
        
        // 16 repetitions of the MAC address
        for (int j = 0; j < 16; j++) {
            System.arraycopy(macAddress, 0, payload, i, macAddress.length);
            i += macAddress.length;
        }
        
        return payload;
    }
}

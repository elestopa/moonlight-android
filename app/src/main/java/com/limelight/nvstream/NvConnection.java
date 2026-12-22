package com.limelight.nvstream;

import static java.lang.Thread.sleep;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.IpPrefix;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.RouteInfo;
import android.os.Build;
import android.os.SystemClock;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Objects;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.Semaphore;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

import org.xmlpull.v1.XmlPullParserException;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.nvstream.av.audio.AudioRenderer;
import com.limelight.nvstream.av.video.VideoDecoderRenderer;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.HostHttpResponseException;
import com.limelight.nvstream.http.LimelightCryptoProvider;
import com.limelight.nvstream.http.NvApp;
import com.limelight.nvstream.http.NvHTTP;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.nvstream.input.MouseButtonPacket;
import com.limelight.nvstream.jni.MoonBridge;

public class NvConnection {
    // Context parameters
    private LimelightCryptoProvider cryptoProvider;
    private String uniqueId;
    private ConnectionContext context;
    private static Semaphore connectionAllowed = new Semaphore(1);
    private final boolean isMonkey;
    private final Context appContext;

    public NvConnection(Context appContext, ComputerDetails.AddressTuple host, int httpsPort, String uniqueId, StreamConfiguration config, LimelightCryptoProvider cryptoProvider, X509Certificate serverCert)
    {
        this.appContext = appContext;
        this.cryptoProvider = cryptoProvider;
        this.uniqueId = uniqueId;

        this.context = new ConnectionContext();
        this.context.serverAddress = host;
        this.context.httpsPort = httpsPort;
        this.context.streamConfig = config;
        this.context.serverCert = serverCert;

        // This is unique per connection
        this.context.riKey = generateRiAesKey();
        this.context.riKeyId = generateRiKeyId();

        this.isMonkey = ActivityManager.isUserAMonkey();
    }
    
    private static SecretKey generateRiAesKey() {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");

            // RI keys are 128 bits
            keyGen.init(128);

            return keyGen.generateKey();
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }
    
    private static int generateRiKeyId() {
        return new SecureRandom().nextInt();
    }

    // stop() can arrive at any point of start(): before the connection is allowed to begin, while
    // it is being established, after it failed or once it is running.
    private final Object stateLock = new Object();
    private boolean stopRequested;
    private boolean holdsConnection; // We own the connectionAllowed permit

    public void stop() {
        synchronized (stateLock) {
            stopRequested = true;
            if (!holdsConnection) {
                // It didn't get to start (start() will notice and give up) or it already ended
                return;
            }
        }

        // Interrupt any pending connection. This is thread-safe.
        MoonBridge.interruptConnection();

        // Moonlight-core is not thread-safe with respect to connection start and stop, so
        // we must not invoke that functionality in parallel.
        synchronized (MoonBridge.class) {
            synchronized (stateLock) {
                if (!holdsConnection) {
                    // The attempt failed while we waited, so there's nothing left to stop
                    return;
                }
                holdsConnection = false;
            }

            MoonBridge.stopConnection();
            MoonBridge.cleanupBridge();
        }

        // Now a pending connection can be processed
        connectionAllowed.release();
    }

    private boolean isStopRequested() {
        synchronized (stateLock) {
            return stopRequested;
        }
    }

    // Cached result of resolveServerAddress() so connection type detection doesn't
    // perform the DNS lookup and TCP probe more than once per stream start.
    private InetAddress resolvedServerAddress;

    private InetAddress resolveServerAddress() throws IOException {
        if (resolvedServerAddress == null) {
            resolvedServerAddress = resolveServerAddressUncached();
        }
        return resolvedServerAddress;
    }

    private InetAddress resolveServerAddressUncached() throws IOException {
        // Try to find an address that works for this host
        InetAddress[] addrs = InetAddress.getAllByName(context.serverAddress.address);
        for (InetAddress addr : addrs) {
            try (Socket s = new Socket()) {
                s.setSoLinger(true, 0);
                s.connect(new InetSocketAddress(addr, context.serverAddress.port), 1000);
                return addr;
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        // If we made it here, we didn't manage to find a working address. If DNS returned any
        // address, we'll use the first available address and hope for the best.
        if (addrs.length > 0) {
            return addrs[0];
        }
        else {
            throw new IOException("No addresses found for "+context.serverAddress);
        }
    }

    private static boolean routeIsOnLink(RouteInfo route) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return !route.hasGateway();
        }
        InetAddress gateway = route.getGateway();
        return gateway == null || gateway.isAnyLocalAddress();
    }

    private boolean isServerOnLinkOnUnderlyingNetwork(ConnectivityManager connMgr) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false;
        }

        InetAddress serverAddress;
        try {
            serverAddress = resolveServerAddress();
        } catch (IOException e) {
            return false;
        }

        // Only LAN addresses can be reached outside of the tunnel. This also excludes
        // Tailscale's 100.64.0.0/10 addresses, which always go through the VPN.
        if (!isPrivateNetworkAddress(serverAddress)) {
            return false;
        }

        // If the VPN itself routes this address (e.g. a Tailscale subnet router for the home LAN
        // while we're on a remote network that happens to use the same subnet), the traffic
        // goes through the tunnel and must be treated as remote.
        Network activeNetwork = connMgr.getActiveNetwork();
        LinkProperties vpnProps = activeNetwork != null ? connMgr.getLinkProperties(activeNetwork) : null;
        if (vpnProps != null) {
            for (RouteInfo route : vpnProps.getRoutes()) {
                if (route.getDestination().getPrefixLength() > 0 && route.matches(serverAddress)) {
                    return false;
                }
            }
        }

        for (Network net : connMgr.getAllNetworks()) {
            NetworkCapabilities caps = connMgr.getNetworkCapabilities(net);
            if (caps == null || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                continue;
            }

            LinkProperties props = connMgr.getLinkProperties(net);
            if (props == null) {
                continue;
            }

            for (RouteInfo route : props.getRoutes()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && route.getType() != RouteInfo.RTN_UNICAST) {
                    continue;
                }
                if (route.matches(serverAddress) && routeIsOnLink(route)) {
                    return true;
                }
            }
        }

        return false;
    }

    private int detectServerConnectionType() {
        ConnectivityManager connMgr = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Network activeNetwork = connMgr.getActiveNetwork();
            if (activeNetwork != null) {
                NetworkCapabilities netCaps = connMgr.getNetworkCapabilities(activeNetwork);
                if (netCaps != null) {
                    if (netCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                            !netCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                        // An always-on VPN like Tailscale or ZeroTier stays the active network
                        // even at home. If the PC's LAN address is on-link on an underlying
                        // Wi-Fi/Ethernet network, the traffic doesn't go through the tunnel,
                        // so don't apply remote limits to a LAN stream.
                        if (isServerOnLinkOnUnderlyingNetwork(connMgr)) {
                            return StreamConfiguration.STREAM_CFG_LOCAL;
                        }

                        // VPNs are treated as remote connections
                        return StreamConfiguration.STREAM_CFG_REMOTE;
                    }
                    else if (netCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        // Cellular is always treated as remote to avoid any possible
                        // issues with 464XLAT or similar technologies.
                        return StreamConfiguration.STREAM_CFG_REMOTE;
                    }
                }

                // Check if the server address is on-link
                LinkProperties linkProperties = connMgr.getLinkProperties(activeNetwork);
                if (linkProperties != null) {
                    InetAddress serverAddress;
                    try {
                        serverAddress = resolveServerAddress();
                    } catch (IOException e) {
                        e.printStackTrace();

                        // We can't decide without being able to resolve the server address
                        return StreamConfiguration.STREAM_CFG_AUTO;
                    }

                    // If the address is in the NAT64 prefix, always treat it as remote
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        IpPrefix nat64Prefix = linkProperties.getNat64Prefix();
                        if (nat64Prefix != null && nat64Prefix.contains(serverAddress)) {
                            return StreamConfiguration.STREAM_CFG_REMOTE;
                        }
                    }

                    for (RouteInfo route : linkProperties.getRoutes()) {
                        // Skip non-unicast routes (which are all we get prior to Android 13)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && route.getType() != RouteInfo.RTN_UNICAST) {
                            continue;
                        }

                        // Find the first route that matches this address
                        if (route.matches(serverAddress)) {
                            // If there's no gateway, this is an on-link destination
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                // We want to use hasGateway() because getGateway() doesn't adhere
                                // to documented behavior of returning null for on-link addresses.
                                if (!route.hasGateway()) {
                                    return StreamConfiguration.STREAM_CFG_LOCAL;
                                }
                            }
                            else {
                                // getGateway() is documented to return null for on-link destinations,
                                // but it actually returns the unspecified address (0.0.0.0 or ::).
                                InetAddress gateway = route.getGateway();
                                if (gateway == null || gateway.isAnyLocalAddress()) {
                                    return StreamConfiguration.STREAM_CFG_LOCAL;
                                }
                            }

                            // We _should_ stop after the first matching route, but for some reason
                            // Android doesn't always report IPv6 routes in descending order of
                            // specificity and metric. To handle that case, we enumerate all matching
                            // routes, assuming that an on-link route will always be preferred.
                        }
                    }
                }
            }
        }
        else {
            NetworkInfo activeNetworkInfo = connMgr.getActiveNetworkInfo();
            if (activeNetworkInfo != null) {
                switch (activeNetworkInfo.getType()) {
                    case ConnectivityManager.TYPE_VPN:
                    case ConnectivityManager.TYPE_MOBILE:
                    case ConnectivityManager.TYPE_MOBILE_DUN:
                    case ConnectivityManager.TYPE_MOBILE_HIPRI:
                    case ConnectivityManager.TYPE_MOBILE_MMS:
                    case ConnectivityManager.TYPE_MOBILE_SUPL:
                    case ConnectivityManager.TYPE_WIMAX:
                        // VPNs and cellular connections are always remote connections
                        return StreamConfiguration.STREAM_CFG_REMOTE;
                }
            }
        }

        // If we can't determine the connection type, let moonlight-common-c decide.
        return StreamConfiguration.STREAM_CFG_AUTO;
    }

    // Mirrors isPrivateNetworkAddress() in moonlight-common-c so the Java side reaches the
    // same local/remote verdict that the native code would, but early enough to apply
    // remote-only settings (bitrate cap, packet size) before the stream starts.
    static boolean isPrivateNetworkAddress(InetAddress addr) {
        byte[] b = addr.getAddress();
        if (addr instanceof Inet4Address) {
            int a0 = b[0] & 0xFF, a1 = b[1] & 0xFF;
            return a0 == 10 ||                              // 10.0.0.0/8
                    (a0 == 172 && (a1 & 0xF0) == 16) ||     // 172.16.0.0/12
                    (a0 == 192 && a1 == 168) ||             // 192.168.0.0/16
                    (a0 == 169 && a1 == 254) ||             // 169.254.0.0/16
                    addr.isLoopbackAddress();
        }
        else if (addr instanceof Inet6Address) {
            int a0 = b[0] & 0xFF, a1 = b[1] & 0xFF;
            return (a0 == 0xFE && (a1 & 0xC0) == 0x80) ||   // fe80::/10
                    (a0 == 0xFE && (a1 & 0xC0) == 0xC0) ||  // fec0::/10
                    (a0 & 0xFE) == 0xFC ||                  // fc00::/7
                    addr.isLoopbackAddress();
        }
        return false;
    }

    // Called when detectServerConnectionType() couldn't decide. This is the common case when
    // playing over the Internet on Wi-Fi: the server only matches the default route, which
    // has a gateway, so the route check above is inconclusive.
    private int classifyByServerAddress() {
        InetAddress serverAddress;
        try {
            serverAddress = resolveServerAddress();
        } catch (IOException e) {
            return StreamConfiguration.STREAM_CFG_AUTO;
        }

        if (serverAddress instanceof Inet6Address && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // We can't rule out a NAT64-synthesized address without getNat64Prefix(),
            // so leave the decision to moonlight-common-c.
            return StreamConfiguration.STREAM_CFG_AUTO;
        }

        return isPrivateNetworkAddress(serverAddress) ?
                StreamConfiguration.STREAM_CFG_LOCAL : StreamConfiguration.STREAM_CFG_REMOTE;
    }

    // Packet size for remote streams. 1024 bytes is the conservative IPv4 default. We can
    // safely use 1184 when the path guarantees a 1280 byte MTU: native IPv6 (minimum MTU
    // 1280 per RFC 8200) or a VPN tunnel interface with MTU >= 1280 (Tailscale/WireGuard
    // use 1280, ZeroTier 2800). Bigger packets mean ~15% fewer packets per frame, so less
    // per-packet overhead and fewer FEC shards lost to a single burst.
    private int getRemotePacketSize() {
        final int conservative = 1024;
        final int mtu1280Safe = 1184;

        InetAddress serverAddress = resolvedServerAddress;
        if (serverAddress == null) {
            return conservative;
        }

        ConnectivityManager connMgr = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network activeNetwork = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? connMgr.getActiveNetwork() : null;
        LinkProperties linkProperties = activeNetwork != null ? connMgr.getLinkProperties(activeNetwork) : null;
        NetworkCapabilities netCaps = activeNetwork != null ? connMgr.getNetworkCapabilities(activeNetwork) : null;

        if (serverAddress instanceof Inet6Address) {
            // With a hostname (e.g. DDNS) that has both A and AAAA records, moonlight-common-c
            // does its own lookup and may end up on IPv4, so only trust IPv6 when the address
            // is a literal or the name has no IPv4 records at all.
            try {
                for (InetAddress addr : InetAddress.getAllByName(context.serverAddress.address)) {
                    if (addr instanceof Inet4Address) {
                        return conservative;
                    }
                }
            } catch (IOException e) {
                return conservative;
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && linkProperties != null) {
                IpPrefix nat64Prefix = linkProperties.getNat64Prefix();
                if (nat64Prefix == null || !nat64Prefix.contains(serverAddress)) {
                    return mtu1280Safe;
                }
            }
            return conservative;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && netCaps != null && linkProperties != null &&
                netCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                linkProperties.getMtu() >= 1280) {
            return mtu1280Safe;
        }

        return conservative;
    }
    
    public int getNegotiatedBitrate() {
        return context.negotiatedBitrate;
    }

    public boolean isRemoteConnection() {
        return context.negotiatedRemoteStreaming == StreamConfiguration.STREAM_CFG_REMOTE;
    }

    private boolean startApp() throws XmlPullParserException, IOException
    {
        NvHTTP h = new NvHTTP(context.serverAddress, context.httpsPort, uniqueId, context.serverCert, cryptoProvider);

        String serverInfo = h.getServerInfo(true);
        
        context.serverAppVersion = h.getServerVersion(serverInfo);
        if (context.serverAppVersion == null) {
            context.connListener.displayMessage("Server version malformed");
            return false;
        }

        ComputerDetails details = h.getComputerDetails(serverInfo);
        context.isNvidiaServerSoftware = details.nvidiaServer;

        // May be missing for older servers
        context.serverGfeVersion = h.getGfeVersion(serverInfo);
                
        if (h.getPairState(serverInfo) != PairingManager.PairState.PAIRED) {
            context.connListener.displayMessage("Device not paired with computer");
            return false;
        }

        context.serverCodecModeSupport = (int)h.getServerCodecModeSupport(serverInfo);

        context.negotiatedHdr = (context.streamConfig.getSupportedVideoFormats() & MoonBridge.VIDEO_FORMAT_MASK_10BIT) != 0;
        if ((context.serverCodecModeSupport & 0x20200) == 0 && context.negotiatedHdr) {
            context.connListener.displayTransientMessage("Your PC GPU does not support streaming HDR. The stream will be SDR.");
            context.negotiatedHdr = false;
        }
        
        //
        // Decide on negotiated stream parameters now
        //
        
        // Check for a supported stream resolution
        if ((context.streamConfig.getWidth() > 4096 || context.streamConfig.getHeight() > 4096) &&
                (h.getServerCodecModeSupport(serverInfo) & 0x200) == 0 && context.isNvidiaServerSoftware) {
            context.connListener.displayMessage("Your host PC does not support streaming at resolutions above 4K.");
            return false;
        }
        else if ((context.streamConfig.getWidth() > 4096 || context.streamConfig.getHeight() > 4096) &&
                (context.streamConfig.getSupportedVideoFormats() & ~MoonBridge.VIDEO_FORMAT_MASK_H264) == 0) {
            context.connListener.displayMessage("Your streaming device must support HEVC or AV1 to stream at resolutions above 4K.");
            return false;
        }
        else if (context.streamConfig.getHeight() >= 2160 && !h.supports4K(serverInfo)) {
            // Client wants 4K but the server can't do it
            context.connListener.displayTransientMessage("You must update GeForce Experience to stream in 4K. The stream will be 1080p.");
            
            // Lower resolution to 1080p
            context.negotiatedWidth = 1920;
            context.negotiatedHeight = 1080;
        }
        else {
            // Take what the client wanted
            context.negotiatedWidth = context.streamConfig.getWidth();
            context.negotiatedHeight = context.streamConfig.getHeight();
        }

        // We will perform some connection type detection if the caller asked for it
        if (context.streamConfig.getRemote() == StreamConfiguration.STREAM_CFG_AUTO) {
            context.negotiatedRemoteStreaming = detectServerConnectionType();
            if (context.negotiatedRemoteStreaming == StreamConfiguration.STREAM_CFG_AUTO) {
                context.negotiatedRemoteStreaming = classifyByServerAddress();
            }
            context.negotiatedPacketSize =
                    context.negotiatedRemoteStreaming == StreamConfiguration.STREAM_CFG_REMOTE ?
                            getRemotePacketSize() : context.streamConfig.getMaxPacketSize();
        }
        else {
            context.negotiatedRemoteStreaming = context.streamConfig.getRemote();
            context.negotiatedPacketSize = context.streamConfig.getMaxPacketSize();
        }

        // Same bitrate at home and away: the PC is the same whatever address reached it
        context.negotiatedBitrate = context.streamConfig.getBitrate();

        LimeLog.info("Connection type: " +
                (context.negotiatedRemoteStreaming == StreamConfiguration.STREAM_CFG_REMOTE ? "remote" :
                        context.negotiatedRemoteStreaming == StreamConfiguration.STREAM_CFG_LOCAL ? "local" : "auto") +
                ", packet size: " + context.negotiatedPacketSize +
                ", bitrate: " + context.negotiatedBitrate + " Kbps");
        
        //
        // Video stream format will be decided during the RTSP handshake
        //
        
        NvApp app = context.streamConfig.getApp();
        
        // If the client did not provide an exact app ID, do a lookup with the applist
        if (!context.streamConfig.getApp().isInitialized()) {
            LimeLog.info("Using deprecated app lookup method - Please specify an app ID in your StreamConfiguration instead");
            app = h.getAppByName(context.streamConfig.getApp().getAppName());
            if (app == null) {
                context.connListener.displayMessage("The app " + context.streamConfig.getApp().getAppName() + " is not in GFE app list");
                return false;
            }
        }
        
        // If there's a game running, resume it
        if (h.getCurrentGame(serverInfo) != 0 || (h.getCurrentGameUUID(serverInfo) != null && !h.getCurrentGameUUID(serverInfo).isEmpty())) {
            try {
                if (h.getCurrentGame(serverInfo) == app.getAppId() || Objects.equals(h.getCurrentGameUUID(serverInfo), app.getAppUUID())) {
                    if (!h.launchApp(context, "resume", app.getAppUUID(), app.getAppId(), context.negotiatedHdr)) {
                        context.connListener.displayMessage("Failed to resume existing session");
                        return false;
                    }
                } else if (Objects.equals(NvApp.REMOTE_INPUT_UUID, app.getAppUUID())) {
                    // When launching InputOnly, we shouldn't try terminating the current running app
                    return launchNotRunningApp(h, context);
                } else {
                    return quitAndLaunch(h, context);
                }
            } catch (HostHttpResponseException e) {
                if (e.getErrorCode() == 470) {
                    // This is the error you get when you try to resume a session that's not yours.
                    // Because this is fairly common, we'll display a more detailed message.
                    context.connListener.displayMessage("This session wasn't started by this device," +
                            " so it cannot be resumed. End streaming on the original " +
                            "device or the PC itself and try again. (Error code: "+e.getErrorCode()+")");
                    return false;
                }
                else if (e.getErrorCode() == 525) {
                    context.connListener.displayMessage("The application is minimized. Resume it on the PC manually or " +
                            "quit the session and start streaming again.");
                    return false;
                } else {
                    throw e;
                }
            }
            
            LimeLog.info("Resumed existing game session");
            return true;
        }
        else {
            return launchNotRunningApp(h, context);
        }
    }

    protected boolean quitAndLaunch(NvHTTP h, ConnectionContext context) throws IOException,
            XmlPullParserException {
        try {
            if (!h.quitApp()) {
                context.connListener.displayMessage("Failed to quit previous session! You must quit it manually");
                return false;
            } 
        } catch (HostHttpResponseException e) {
            if (e.getErrorCode() == 599) {
                context.connListener.displayMessage("This session wasn't started by this device," +
                        " so it cannot be quit. End streaming on the original " +
                        "device or the PC itself. (Error code: "+e.getErrorCode()+")");
                return false;
            }
            else {
                throw e;
            }
        }

        return launchNotRunningApp(h, context);
    }
    
    private boolean launchNotRunningApp(NvHTTP h, ConnectionContext context)
            throws IOException, XmlPullParserException {
        // Launch the app since it's not running
        if (!h.launchApp(context, "launch", context.streamConfig.getApp().getAppUUID(), context.streamConfig.getApp().getAppId(), context.negotiatedHdr)) {
            context.connListener.displayMessage("Failed to launch application");
            return false;
        }
        
        LimeLog.info("Launched new game session");
        
        return true;
    }

    public void start(final AudioRenderer audioRenderer, final VideoDecoderRenderer videoDecoderRenderer, final NvConnectionListener connectionListener)
    {
        new Thread(new Runnable() {
            public void run() {
                context.connListener = connectionListener;
                context.videoCapabilities = videoDecoderRenderer.getCapabilities();

                String appName = context.streamConfig.getApp().getAppName();

                context.connListener.stageStarting(appName);

                int tryCount = 0;

                do {
                    if (isStopRequested()) {
                        return;
                    }

                    boolean retry = false;
                    try {
                        if (!startApp()) {
                            retry = context.connListener.stageFailed(appName, 0, 0);
                            if (!retry) {
                                return;
                            }
                        }
                        context.connListener.stageComplete(appName);
                    } catch (HostHttpResponseException e) {
                        e.printStackTrace();
                        context.connListener.displayMessage(e.getMessage());
                        retry = context.connListener.stageFailed(appName, 0, e.getErrorCode());
                        if (!retry) {
                            return;
                        }
                    } catch (XmlPullParserException | IOException e) {
                        e.printStackTrace();
                        context.connListener.displayMessage(e.getMessage());
                        retry = context.connListener.stageFailed(appName, MoonBridge.ML_PORT_FLAG_TCP_47984 | MoonBridge.ML_PORT_FLAG_TCP_47989, tryCount < 2 ? 0 : -408);
                        if (!retry) {
                            return;
                        }
                    }

                    if (!retry) break;
                    tryCount += 1;

                    try {
                        sleep(2000);
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    }
                } while (tryCount < 5);

                if (tryCount >= 5) {
                    context.connListener.stageFailed(appName, 0, -408);
                    return;
                }

                ByteBuffer ib = ByteBuffer.allocate(16);
                ib.putInt(context.riKeyId);

                // Acquire the connection semaphore to ensure we only have one
                // connection going at once.
                try {
                    connectionAllowed.acquire();
                } catch (InterruptedException e) {
                    context.connListener.displayMessage(e.getMessage());
                    context.connListener.stageFailed(appName, 0, 0);
                    return;
                }

                synchronized (stateLock) {
                    if (stopRequested) {
                        // The user left while we were talking to the PC
                        connectionAllowed.release();
                        return;
                    }
                    holdsConnection = true;
                }

                // Moonlight-core is not thread-safe with respect to connection start and stop, so
                // we must not invoke that functionality in parallel.
                synchronized (MoonBridge.class) {
                    synchronized (stateLock) {
                        if (!holdsConnection) {
                            // stop() got here first and already released the semaphore
                            return;
                        }
                    }

                    MoonBridge.setupBridge(videoDecoderRenderer, audioRenderer, connectionListener);
                    int ret = MoonBridge.startConnection(context.serverAddress.address,
                            context.serverAppVersion, context.serverGfeVersion, context.rtspSessionUrl,
                            context.serverCodecModeSupport,
                            context.negotiatedWidth, context.negotiatedHeight,
                            context.streamConfig.getRefreshRate(), context.negotiatedBitrate,
                            context.negotiatedPacketSize, context.negotiatedRemoteStreaming,
                            context.streamConfig.getAudioConfiguration().toInt(),
                            context.streamConfig.getSupportedVideoFormats(),
                            context.streamConfig.getClientRefreshRateX100(),
                            context.riKey.getEncoded(), ib.array(),
                            context.videoCapabilities,
                            context.streamConfig.getColorSpace(),
                            context.streamConfig.getColorRange());
                    if (ret != 0) {
                        // LiStartConnection() failed, so the caller is not expected
                        // to stop the connection themselves. We need to release their
                        // semaphore count for them.
                        synchronized (stateLock) {
                            holdsConnection = false;
                        }
                        connectionAllowed.release();
                        return;
                    }
                }
            }
        }).start();
    }

    // Desconectar si no se usa: cuándo se envió la última entrada real al PC (elapsedRealtime).
    // Los sensores de movimiento y la batería del mando no cuentan como uso.
    private volatile long lastUserInputAtMs = SystemClock.elapsedRealtime();
    private int lastControllerButtons;
    private byte lastLeftTrigger, lastRightTrigger;
    private short lastLeftStickX, lastLeftStickY, lastRightStickX, lastRightStickY;

    private void markUserInput() {
        lastUserInputAtMs = SystemClock.elapsedRealtime();
    }

    public long getLastUserInputAtMs() {
        return lastUserInputAtMs;
    }

    public void sendExecServerCmd(final int cmdId) {
        if (!isMonkey) {
            MoonBridge.sendExecServerCmd(cmdId);
        }
    }
    
    public void sendMouseMove(final short deltaX, final short deltaY)
    {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseMove(deltaX, deltaY);
        }
    }

    public void sendMousePosition(short x, short y, short referenceWidth, short referenceHeight)
    {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMousePosition(x, y, referenceWidth, referenceHeight);
        }
    }

    public void sendMouseMoveAsMousePosition(short deltaX, short deltaY, short referenceWidth, short referenceHeight)
    {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseMoveAsMousePosition(deltaX, deltaY, referenceWidth, referenceHeight);
        }
    }

    public void sendMouseButtonDown(final byte mouseButton)
    {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseButton(MouseButtonPacket.PRESS_EVENT, mouseButton);
        }
    }
    
    public void sendMouseButtonUp(final byte mouseButton)
    {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseButton(MouseButtonPacket.RELEASE_EVENT, mouseButton);
        }
    }
    
    public void sendControllerInput(final short controllerNumber,
            final short activeGamepadMask, final int buttonFlags,
            final byte leftTrigger, final byte rightTrigger,
            final short leftStickX, final short leftStickY,
            final short rightStickX, final short rightStickY)
    {
        // Ignore repeats of the same state (some pads resend it without anyone touching them)
        if (buttonFlags != lastControllerButtons || leftTrigger != lastLeftTrigger || rightTrigger != lastRightTrigger ||
                leftStickX != lastLeftStickX || leftStickY != lastLeftStickY ||
                rightStickX != lastRightStickX || rightStickY != lastRightStickY) {
            lastControllerButtons = buttonFlags;
            lastLeftTrigger = leftTrigger;
            lastRightTrigger = rightTrigger;
            lastLeftStickX = leftStickX;
            lastLeftStickY = leftStickY;
            lastRightStickX = rightStickX;
            lastRightStickY = rightStickY;
            markUserInput();
        }
        if (!isMonkey) {
            MoonBridge.sendMultiControllerInput(controllerNumber, activeGamepadMask, buttonFlags,
                    leftTrigger, rightTrigger, leftStickX, leftStickY, rightStickX, rightStickY);
        }
    }

    public void sendKeyboardInput(final short keyMap, final byte keyDirection, final byte modifier, final byte flags) {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendKeyboardInput(keyMap, keyDirection, modifier, flags);
        }
    }
    
    public void sendMouseScroll(final byte scrollClicks) {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseHighResScroll((short)(scrollClicks * 120)); // WHEEL_DELTA
        }
    }

    public void sendMouseHScroll(final byte scrollClicks) {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseHighResHScroll((short)(scrollClicks * 120)); // WHEEL_DELTA
        }
    }

    public void sendMouseHighResScroll(final short scrollAmount) {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseHighResScroll(scrollAmount);
        }
    }

    public void sendMouseHighResHScroll(final short scrollAmount) {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendMouseHighResHScroll(scrollAmount);
        }
    }

    public int sendTouchEvent(byte eventType, int pointerId, float x, float y, float pressureOrDistance,
                              float contactAreaMajor, float contactAreaMinor, short rotation) {
        markUserInput();
        if (!isMonkey) {
            return MoonBridge.sendTouchEvent(eventType, pointerId, x, y, pressureOrDistance,
                    contactAreaMajor, contactAreaMinor, rotation);
        }
        else {
            return MoonBridge.LI_ERR_UNSUPPORTED;
        }
    }

    public int sendPenEvent(byte eventType, byte toolType, byte penButtons, float x, float y,
                            float pressureOrDistance, float contactAreaMajor, float contactAreaMinor,
                            short rotation, byte tilt) {
        markUserInput();
        if (!isMonkey) {
            return MoonBridge.sendPenEvent(eventType, toolType, penButtons, x, y, pressureOrDistance,
                    contactAreaMajor, contactAreaMinor, rotation, tilt);
        }
        else {
            return MoonBridge.LI_ERR_UNSUPPORTED;
        }
    }

    public int sendControllerArrivalEvent(byte controllerNumber, short activeGamepadMask, byte type,
                                          int supportedButtonFlags, short capabilities) {
        return MoonBridge.sendControllerArrivalEvent(controllerNumber, activeGamepadMask, type, supportedButtonFlags, capabilities);
    }

    public int sendControllerTouchEvent(byte controllerNumber, byte eventType, int pointerId,
                                        float x, float y, float pressure) {
        markUserInput();
        if (!isMonkey) {
            return MoonBridge.sendControllerTouchEvent(controllerNumber, eventType, pointerId, x, y, pressure);
        }
        else {
            return MoonBridge.LI_ERR_UNSUPPORTED;
        }
    }

    public int sendControllerMotionEvent(byte controllerNumber, byte motionType,
                                         float x, float y, float z) {
        if (!isMonkey) {
            return MoonBridge.sendControllerMotionEvent(controllerNumber, motionType, x, y, z);
        }
        else {
            return MoonBridge.LI_ERR_UNSUPPORTED;
        }
    }

    public void sendControllerBatteryEvent(byte controllerNumber, byte batteryState, byte batteryPercentage) {
        MoonBridge.sendControllerBatteryEvent(controllerNumber, batteryState, batteryPercentage);
    }

    public void sendUtf8Text(final String text) {
        markUserInput();
        if (!isMonkey) {
            MoonBridge.sendUtf8Text(text);
        }
    }

    public static String findExternalAddressForMdns(String stunHostname, int stunPort) {
        return MoonBridge.findExternalAddressIP4(stunHostname, stunPort);
    }
}

package com.watchdog.service;

import java.net.InetAddress;
import java.net.URI;

/** SSRF protection: users may only monitor public http(s) addresses. */
public final class UrlGuard {

    private UrlGuard() {}

    public static void assertPublic(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equals("http") || scheme.equals("https"))) {
                throw new IllegalArgumentException("Only http and https URLs are allowed");
            }
            if (uri.getHost() == null) {
                throw new IllegalArgumentException("URL has no host");
            }
            for (InetAddress a : InetAddress.getAllByName(uri.getHost())) {
                if (a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isSiteLocalAddress()
                        || a.isLinkLocalAddress() || a.isMulticastAddress()) {
                    throw new IllegalArgumentException("Private or internal addresses are not allowed");
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not resolve that URL");
        }
    }
}

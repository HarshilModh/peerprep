package com.peerprep.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "peerprep.auth")
public record AuthProperties(boolean cookieSecure) {}

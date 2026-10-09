package com.peerprep.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// [Spring] @ConfigurationProperties binds peerprep.jwt.* from application.yml into this record
// at startup (constructor binding — records make the config immutable). Values like "15m" are
// converted to Duration automatically. Registered via @ConfigurationPropertiesScan on the app.
@ConfigurationProperties(prefix = "peerprep.jwt")
public record JwtProperties(String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {}

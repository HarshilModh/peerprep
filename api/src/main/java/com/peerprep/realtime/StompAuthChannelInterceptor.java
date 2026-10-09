package com.peerprep.realtime;

import com.peerprep.auth.JwtService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Authenticates the STOMP CONNECT frame: the browser WebSocket API cannot set HTTP headers, so the
 * JWT arrives as a STOMP header instead. The Principal set here is what routes /user/queue/...
 * messages to the right person. A bad/missing token throws, which rejects the connection.
 */
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

  private static final String BEARER_PREFIX = "Bearer ";

  private final JwtService jwtService;

  @Override
  public Message<?> preSend(Message<?> message, MessageChannel channel) {
    StompHeaderAccessor accessor =
        MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
    if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
      String header = accessor.getFirstNativeHeader("Authorization");
      if (header == null || !header.startsWith(BEARER_PREFIX)) {
        throw new IllegalArgumentException("Missing Authorization header on STOMP CONNECT");
      }
      UUID userId = jwtService.parseUserId(header.substring(BEARER_PREFIX.length()));
      accessor.setUser(
          new UsernamePasswordAuthenticationToken(
              userId.toString(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }
    return message;
  }
}

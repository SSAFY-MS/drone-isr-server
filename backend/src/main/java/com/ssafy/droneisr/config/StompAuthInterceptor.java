package com.ssafy.droneisr.config;

import lombok.RequiredArgsConstructor;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

// STOMP 접속(CONNECT) 때 토큰을 검사한다. 브라우저 WebSocket은 HTTP 헤더를 붙일 수 없어서
// 대시보드는 CONNECT 프레임 헤더에 "Authorization: Bearer 토큰"을 넣는다. 틀리면 접속을 끊는다
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    private final JwtDecoder jwtDecoder;
    private final MemberAuthenticationConverter memberConverter;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() != StompCommand.CONNECT) {
            return message;   // CONNECT 뒤의 구독, 메시지는 이미 검사한 접속이다
        }
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessageDeliveryException("로그인이 필요하다");
        }
        try {
            // 서명, 만료를 본 뒤 회원이 있고 ACTIVE인지도 본다(탈퇴한 계정의 토큰으로는 실시간 알림을 받지 못한다)
            accessor.setUser(memberConverter.convert(jwtDecoder.decode(header.substring("Bearer ".length()))));
        } catch (JwtException | AuthenticationException e) {
            throw new MessageDeliveryException("토큰이 유효하지 않다");
        }
        return message;
    }
}

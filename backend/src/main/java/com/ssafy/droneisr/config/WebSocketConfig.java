package com.ssafy.droneisr.config;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

// 대시보드 실시간 푸시(STOMP). 대시보드가 /ws로 접속해 /topic/... 을 구독하면 서버가 보내는 메시지를 받는다
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthInterceptor stompAuthInterceptor;

    // 대시보드가 처음 접속하는 주소. 대시보드(Vite 개발 서버 5173)에서 오는 접속만 허용한다
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOrigins("http://localhost:5173");
    }

    // /topic으로 시작하는 곳에 보내면 그 토픽을 구독한 대시보드 모두에게 전달된다(스프링 내장 브로커)
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
    }

    // 대시보드에서 들어오는 STOMP 프레임은 토큰 검사를 먼저 거친다(로그인 필요, 04-api 5절)
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthInterceptor);
    }
}

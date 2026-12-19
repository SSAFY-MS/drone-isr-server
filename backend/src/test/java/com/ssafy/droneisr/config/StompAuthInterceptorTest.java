package com.ssafy.droneisr.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.droneisr.auth.dto.LoginRequest;
import com.ssafy.droneisr.auth.service.AuthService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.ActiveProfiles;

/** STOMP CONNECT 프레임의 토큰 검사(04-api 5절: /ws는 로그인 필요). 토큰은 실제 로그인으로 받는다. */
@SpringBootTest
@ActiveProfiles("test")
class StompAuthInterceptorTest {

    @Autowired StompAuthInterceptor interceptor;
    @Autowired AuthService authService;

    @Test
    void 토큰이_없으면_접속을_거절한다() {
        assertThatThrownBy(() -> connect(null)).isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void 토큰이_틀리면_접속을_거절한다() {
        assertThatThrownBy(() -> connect("Bearer not-a-token")).isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void 유효한_토큰이면_접속하고_누구인지_기억한다() {
        String token = authService.login(new LoginRequest("commander", "commander1234")).accessToken();

        Message<?> accepted = connect("Bearer " + token);

        assertThat(StompHeaderAccessor.wrap(accepted).getUser().getName()).isEqualTo("commander");
    }

    @Test
    void CONNECT가_아닌_프레임은_그대로_통과한다() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        Message<byte[]> subscribe = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(subscribe, null)).isSameAs(subscribe);
    }

    // 대시보드가 보내는 CONNECT 프레임을 흉내 낸다
    private Message<?> connect(String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (authorization != null) {
            accessor.addNativeHeader("Authorization", authorization);
        }
        accessor.setLeaveMutable(true);   // 검사기가 접속한 사용자를 헤더에 적을 수 있게
        return interceptor.preSend(MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders()), null);
    }
}

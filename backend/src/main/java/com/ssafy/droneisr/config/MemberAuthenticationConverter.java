package com.ssafy.droneisr.config;

import java.util.List;

import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * 서명과 만료 검사를 통과한 토큰을 로그인 정보로 바꾼다. 토큰의 아이디(sub)로 회원을 읽어
 * 없거나 탈퇴(INACTIVE)했으면 401, 있으면 DB의 권한을 ROLE_ADMIN / ROLE_COMMANDER로 붙인다.
 * 그래서 관리자가 권한을 바꾸거나 탈퇴 처리하면 이미 받은 토큰도 다음 요청부터 바로 반영된다.
 * HTTP 요청(SecurityConfig)과 STOMP 접속(StompAuthInterceptor)이 함께 쓴다.
 */
@Component
@RequiredArgsConstructor
public class MemberAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final MemberRepository memberRepository;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Member member = memberRepository.findByUsername(jwt.getSubject())
                .filter(Member::isActive)
                .orElseThrow(() -> new InvalidBearerTokenException("사용할 수 없는 계정이다"));
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + member.getRole().name())),
                member.getUsername());
    }
}

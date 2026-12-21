package com.ssafy.droneisr.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;

import com.ssafy.droneisr.auth.dto.LoginRequest;
import com.ssafy.droneisr.auth.dto.LoginResponse;
import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.config.AuthProperties;

import lombok.RequiredArgsConstructor;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

// 지휘관 로그인. 아이디, 비밀번호가 설정값과 맞으면 JWT를 만들어 준다. AuthController가 부른다
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthProperties props;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;

    // 아이디나 비밀번호가 틀리면 어느 쪽이 틀렸는지 알려 주지 않고 같은 401을 준다
    public LoginResponse login(LoginRequest req) {
        if (!same(req.username(), props.username()) || !same(req.password(), props.password())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "아이디 또는 비밀번호가 틀렸다");
        }
        return new LoginResponse(issueToken(), props.username(), props.name());
    }

    // 토큰 안에 아이디(sub)와 이름(name), 만료 시각(exp)을 넣고 서명한다. 서버는 토큰을 따로 저장하지 않는다
    private String issueToken() {
        Instant now = Instant.now(clock);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(props.username())
                .claim("name", props.name())
                .issuedAt(now)
                .expiresAt(now.plus(props.tokenTtl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    // 문자열 비교를 글자 수와 상관없이 같은 시간에 끝낸다(처리 시간으로 비밀번호를 짐작하지 못하게)
    private static boolean same(String input, String expected) {
        return MessageDigest.isEqual(input.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }
}

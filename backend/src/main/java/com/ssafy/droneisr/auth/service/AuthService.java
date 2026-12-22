package com.ssafy.droneisr.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import com.ssafy.droneisr.auth.dto.LoginRequest;
import com.ssafy.droneisr.auth.dto.LoginResponse;
import com.ssafy.droneisr.auth.dto.MeResponse;
import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.config.AuthProperties;
import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 로그인(F1309). 회원(member)의 아이디, 비밀번호가 맞고 ACTIVE이면 JWT를 만들어 준다. AuthController가 부른다
@Service
@RequiredArgsConstructor
public class AuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties props;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;

    // 없는 아이디, 틀린 비밀번호, 탈퇴한 계정 모두 같은 401이다(어느 쪽인지 알려 주지 않는다)
    // 없는 아이디도 해시 비교를 한 번 해서 처리 시간으로 아이디가 있는지 짐작하지 못하게 한다
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest req) {
        Optional<Member> found = memberRepository.findByUsername(req.username());
        String hash = found.map(Member::getPasswordHash).orElse(DUMMY_HASH);
        boolean matches = passwordEncoder.matches(req.password(), hash);
        if (found.isEmpty() || !matches || !found.get().isActive()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "아이디 또는 비밀번호가 틀렸다");
        }
        Member member = found.get();
        return new LoginResponse(issueToken(member), member.getUsername(), member.getName(), member.getRole());
    }

    // 본인 정보(F1306). 권한은 토큰이 아니라 DB의 지금 값이다
    @Transactional(readOnly = true)
    public MeResponse me(String username) {
        return memberRepository.findByUsername(username).map(MeResponse::of)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.defaultMessage()));
    }

    // 토큰 안에 아이디(sub)와 이름(name), 만료 시각(exp)을 넣고 서명한다. 권한은 넣지 않는다:
    // 요청마다 DB에서 읽어(MemberAuthenticationConverter) 권한 변경과 탈퇴가 바로 반영되게 한다
    private String issueToken(Member member) {
        Instant now = Instant.now(clock);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(member.getUsername())
                .claim("name", member.getName())
                .issuedAt(now)
                .expiresAt(now.plus(props.tokenTtl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    // 어떤 비밀번호와도 맞지 않는 BCrypt 형식 해시(없는 아이디의 비교용)
    private static final String DUMMY_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5BWX4Z5n0Y1lL1dJx8d1kWb0F9y2u";
}

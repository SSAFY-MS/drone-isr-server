package com.ssafy.droneisr.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.ssafy.droneisr.auth.dto.LoginRequest;
import com.ssafy.droneisr.auth.dto.LoginResponse;
import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.config.AuthProperties;
import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.domain.MemberRole;
import com.ssafy.droneisr.member.domain.MemberStatus;
import com.ssafy.droneisr.member.repository.MemberRepository;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** 로그인 판단과 토큰 내용. 스프링 없이 AuthService와 메모리 저장소만 만들어 본다. */
class AuthServiceTest {

    private static final String SECRET = "test-secret-0123456789abcdef0123456789";
    private static final Instant NOW = Instant.parse("2026-12-19T00:00:00Z");
    private static final AuthProperties PROPS = new AuthProperties("commander", "pass1234", "지휘관A",
            "admin", "admin1234", "관리자", SECRET, Duration.ofHours(8));

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);   // 테스트라 빠르게
    private final MemoryMembers members = new MemoryMembers();
    private final SecretKeySpec key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    private final AuthService authService = new AuthService(members, encoder, PROPS,
            new NimbusJwtEncoder(new ImmutableSecret<>(key)), Clock.fixed(NOW, ZoneOffset.UTC));

    AuthServiceTest() {
        members.insert(Member.join("commander", encoder.encode("pass1234"), "지휘관A", MemberRole.COMMANDER, NOW));
    }

    @Test
    void 맞으면_아이디와_이름과_권한과_토큰을_준다() {
        LoginResponse res = authService.login(new LoginRequest("commander", "pass1234"));

        assertThat(res.username()).isEqualTo("commander");
        assertThat(res.name()).isEqualTo("지휘관A");
        assertThat(res.role()).isEqualTo(MemberRole.COMMANDER);
        assertThat(res.accessToken()).isNotBlank();
    }

    @Test
    void 토큰에는_아이디_이름_발급과_만료_시각이_들어가고_서버_키로_서명된다() {
        String token = authService.login(new LoginRequest("commander", "pass1234")).accessToken();

        // 같은 키로 검사해 서명을 확인한다. 만료 검사는 실제 시계 기준이라 여기서는 끈다(내용만 본다)
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        Jwt jwt = decoder.decode(token);

        assertThat(jwt.getSubject()).isEqualTo("commander");
        assertThat(jwt.getClaimAsString("name")).isEqualTo("지휘관A");
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(8)));
    }

    @Test
    void 비밀번호가_틀리면_UNAUTHORIZED다() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("commander", "wrong")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void 아이디가_틀려도_같은_UNAUTHORIZED다() {
        // 어느 쪽이 틀렸는지 알려 주지 않는다
        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody", "pass1234")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("아이디 또는 비밀번호가 틀렸다");
    }

    @Test
    void 탈퇴한_계정은_비밀번호가_맞아도_같은_UNAUTHORIZED다() {
        Member member = members.findByUsername("commander").orElseThrow();
        member.changeStatus(MemberStatus.INACTIVE, NOW);

        assertThatThrownBy(() -> authService.login(new LoginRequest("commander", "pass1234")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("아이디 또는 비밀번호가 틀렸다");
    }

    // 회원 저장소의 메모리 구현(이 테스트에서만 쓴다)
    private static final class MemoryMembers implements MemberRepository {

        private final List<Member> rows = new ArrayList<>();

        @Override
        public Optional<Member> findById(Long id) {
            return rows.stream().filter(m -> id.equals(m.getId())).findFirst();
        }

        @Override
        public Optional<Member> findByUsername(String username) {
            return rows.stream().filter(m -> m.getUsername().equals(username)).findFirst();
        }

        @Override
        public boolean existsByUsername(String username) {
            return findByUsername(username).isPresent();
        }

        @Override
        public List<Member> findAllByOrderByIdAsc() {
            return List.copyOf(rows);
        }

        @Override
        public void insert(Member member) {
            rows.add(member);
        }

        @Override
        public void update(Member member) {
        }
    }
}

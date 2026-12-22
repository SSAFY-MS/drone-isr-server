package com.ssafy.droneisr.member.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.domain.MemberRole;
import com.ssafy.droneisr.member.domain.MemberStatus;
import com.ssafy.droneisr.member.dto.MemberCreateRequest;
import com.ssafy.droneisr.member.dto.MemberResponse;
import com.ssafy.droneisr.member.dto.MemberUpdateRequest;
import com.ssafy.droneisr.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 관리(F1305~F1308). 관리자만 부른다(SecurityConfig가 /api/members/**를 ADMIN으로 막는다).
 * 관리자가 자기 계정의 권한을 내리거나 탈퇴 처리하면 관리자가 아무도 없게 될 수 있어 막는다.
 */
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<MemberResponse> list() {
        return memberRepository.findAllByOrderByIdAsc().stream().map(MemberResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public MemberResponse get(Long id) {
        return MemberResponse.of(find(id));
    }

    @Transactional
    public MemberResponse create(MemberCreateRequest req) {
        if (memberRepository.existsByUsername(req.username())) {
            throw new BusinessException(ErrorCode.USERNAME_TAKEN, "이미 쓰는 아이디다: " + req.username());
        }
        Member member = Member.join(req.username(), passwordEncoder.encode(req.password()), req.name().strip(),
                req.role(), Instant.now(clock));
        memberRepository.insert(member);
        return MemberResponse.of(member);
    }

    @Transactional
    public MemberResponse update(Long id, MemberUpdateRequest req, String actorUsername) {
        Member member = find(id);
        boolean self = member.getUsername().equals(actorUsername);
        if (self && ((req.role() != null && req.role() != member.getRole())
                || (req.status() != null && req.status() != member.getStatus()))) {
            throw new BusinessException(ErrorCode.SELF_CHANGE_NOT_ALLOWED, ErrorCode.SELF_CHANGE_NOT_ALLOWED.defaultMessage());
        }
        Instant now = Instant.now(clock);
        if (req.name() != null) {
            member.rename(req.name().strip(), now);
        }
        if (req.role() != null) {
            member.changeRole(req.role(), now);
        }
        if (req.password() != null) {
            member.changePassword(passwordEncoder.encode(req.password()), now);
        }
        if (req.status() != null) {
            member.changeStatus(req.status(), now);
        }
        memberRepository.update(member);
        return MemberResponse.of(member);
    }

    // 탈퇴 처리(F1308). 행은 지우지 않고 INACTIVE로 바꾼다. 이미 INACTIVE여도 같은 결과(204)다
    @Transactional
    public void deactivate(Long id, String actorUsername) {
        Member member = find(id);
        if (member.getUsername().equals(actorUsername)) {
            throw new BusinessException(ErrorCode.SELF_CHANGE_NOT_ALLOWED, ErrorCode.SELF_CHANGE_NOT_ALLOWED.defaultMessage());
        }
        if (member.isActive()) {
            member.changeStatus(MemberStatus.INACTIVE, Instant.now(clock));
            memberRepository.update(member);
        }
    }

    // 기동할 때 설정의 계정이 없으면 만든다(MemberSeeder). 이미 있으면 비밀번호도 건드리지 않는다
    @Transactional
    public boolean seedIfAbsent(String username, String rawPassword, String name, MemberRole role) {
        if (memberRepository.existsByUsername(username)) {
            return false;
        }
        memberRepository.insert(Member.join(username, passwordEncoder.encode(rawPassword), name, role, Instant.now(clock)));
        return true;
    }

    private Member find(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "없는 회원이다: " + id));
    }
}

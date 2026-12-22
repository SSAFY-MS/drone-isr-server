package com.ssafy.droneisr.member.controller;

import java.net.URI;
import java.util.List;

import com.ssafy.droneisr.member.dto.MemberCreateRequest;
import com.ssafy.droneisr.member.dto.MemberResponse;
import com.ssafy.droneisr.member.dto.MemberUpdateRequest;
import com.ssafy.droneisr.member.service.MemberService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 회원 관리(F1305~F1308). 관리자(ADMIN)만 부른다. 아니면 403 FORBIDDEN(SecurityConfig)
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @GetMapping
    public List<MemberResponse> list() {
        return memberService.list();
    }

    @GetMapping("/{id}")
    public MemberResponse get(@PathVariable Long id) {
        return memberService.get(id);
    }

    // 가입 처리. 201 + 만든 회원. 아이디가 이미 있으면 409 USERNAME_TAKEN
    @PostMapping
    public ResponseEntity<MemberResponse> create(@Valid @RequestBody MemberCreateRequest request) {
        MemberResponse created = memberService.create(request);
        return ResponseEntity.created(URI.create("/api/members/" + created.id())).body(created);
    }

    // 이름, 권한, 비밀번호, 상태 수정. 자기 권한·상태를 바꾸려 하면 409 SELF_CHANGE_NOT_ALLOWED
    @PatchMapping("/{id}")
    public MemberResponse update(@PathVariable Long id, @Valid @RequestBody MemberUpdateRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        return memberService.update(id, request, jwt.getSubject());
    }

    // 탈퇴 처리(비활성화). 204. 자기 계정은 409
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        memberService.deactivate(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}

package com.ssafy.droneisr.member.repository;

import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.member.domain.Member;

/**
 * 회원 저장소. 구현은 {@code isr.persistence} 스위치로 하나만 뜬다
 * (mybatis: {@code mybatis.MemberMapper}, jpa: {@code jpa.MemberJpaRepository}).
 * 값을 바꾼 뒤에는 {@link #update}를 불러야 한다(MyBatis에는 변경 감지가 없다).
 */
public interface MemberRepository {

    Optional<Member> findById(Long id);

    Optional<Member> findByUsername(String username);

    boolean existsByUsername(String username);

    /** 가입 순(id). */
    List<Member> findAllByOrderByIdAsc();

    void insert(Member member);

    /** 이름, 권한, 비밀번호 해시, 상태, 수정 시각을 저장한다. 아이디와 가입 시각은 바꾸지 않는다. */
    void update(Member member);
}

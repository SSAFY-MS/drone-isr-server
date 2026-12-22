package com.ssafy.droneisr.member.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.repository.MemberRepository;

/** {@link MemberRepository}의 JPA 구현({@code isr.persistence=jpa}일 때만 뜬다). */
public interface MemberJpaRepository extends JpaRepository<Member, Long>, MemberRepository {

    @Override
    default void insert(Member member) {
        save(member);
    }

    // 같은 트랜잭션에서 읽은 엔티티라 변경 감지로 커밋 때 UPDATE된다
    @Override
    default void update(Member member) {
        save(member);
    }
}

package com.ssafy.droneisr.member.repository.mybatis;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.droneisr.member.repository.MemberRepository;

/** {@link MemberRepository}의 MyBatis 구현({@code isr.persistence=mybatis}일 때만 뜬다). SQL은 resources/mapper/member/MemberMapper.xml에 있다. */
@Mapper
public interface MemberMapper extends MemberRepository {
}

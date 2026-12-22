package com.ssafy.droneisr.drone.repository.mybatis;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.droneisr.drone.repository.LinkEventRepository;

/** {@link LinkEventRepository}의 MyBatis 구현({@code isr.persistence=mybatis}일 때만 뜬다). SQL은 resources/mapper/drone/LinkEventMapper.xml에 있다. */
@Mapper
public interface LinkEventMapper extends LinkEventRepository {
}

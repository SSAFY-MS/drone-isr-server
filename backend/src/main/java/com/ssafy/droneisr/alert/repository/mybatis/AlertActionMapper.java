package com.ssafy.droneisr.alert.repository.mybatis;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.droneisr.alert.repository.AlertActionRepository;

/** {@link AlertActionRepository}의 MyBatis 구현({@code isr.persistence=mybatis}일 때만 뜬다). SQL은 resources/mapper/alert/AlertActionMapper.xml에 있다. */
@Mapper
public interface AlertActionMapper extends AlertActionRepository {
}

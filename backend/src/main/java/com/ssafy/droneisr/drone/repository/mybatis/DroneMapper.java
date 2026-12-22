package com.ssafy.droneisr.drone.repository.mybatis;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.droneisr.drone.repository.DroneRepository;

/** {@link DroneRepository}의 MyBatis 구현({@code isr.persistence=mybatis}일 때만 뜬다). SQL은 resources/mapper/drone/DroneMapper.xml에 있다. */
@Mapper
public interface DroneMapper extends DroneRepository {
}

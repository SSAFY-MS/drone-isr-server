package com.ssafy.droneisr.video.repository.mybatis;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.droneisr.video.repository.VideoConnectionRepository;

/** {@link VideoConnectionRepository}의 MyBatis 구현({@code isr.persistence=mybatis}일 때만 뜬다). SQL은 resources/mapper/video/VideoConnectionMapper.xml에 있다. */
@Mapper
public interface VideoConnectionMapper extends VideoConnectionRepository {
}

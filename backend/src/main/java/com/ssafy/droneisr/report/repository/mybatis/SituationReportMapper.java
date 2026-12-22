package com.ssafy.droneisr.report.repository.mybatis;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.droneisr.report.repository.SituationReportRepository;

/** {@link SituationReportRepository}의 MyBatis 구현({@code isr.persistence=mybatis}일 때만 뜬다). SQL은 resources/mapper/report/SituationReportMapper.xml에 있다. */
@Mapper
public interface SituationReportMapper extends SituationReportRepository {
}

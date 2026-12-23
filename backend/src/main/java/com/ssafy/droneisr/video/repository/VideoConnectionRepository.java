package com.ssafy.droneisr.video.repository;

import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.video.domain.VideoConnection;

/** 영상 연결 저장소. 구현은 드론 저장소와 같이 {@code isr.persistence} 스위치로 고른다. */
public interface VideoConnectionRepository {

    /** 칸 번호 순. 드론과 등록자를 함께 읽는다. */
    List<VideoConnection> findAllByOrderBySlotAsc();

    Optional<VideoConnection> findByDroneId(String droneId);

    /** 드론이나 칸 번호가 이미 있으면 DataIntegrityViolationException. */
    void insert(VideoConnection connection);

    void deleteByDroneId(String droneId);
}

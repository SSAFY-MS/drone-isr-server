package com.ssafy.droneisr.video.repository.jpa;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ssafy.droneisr.video.domain.VideoConnection;
import com.ssafy.droneisr.video.repository.VideoConnectionRepository;

/** {@link VideoConnectionRepository}의 JPA 구현({@code isr.persistence=jpa}일 때만 뜬다). */
public interface VideoConnectionJpaRepository extends JpaRepository<VideoConnection, Long>, VideoConnectionRepository {

    @Override
    @EntityGraph(attributePaths = {"drone", "registeredBy"})
    List<VideoConnection> findAllByOrderBySlotAsc();

    @Override
    @Query("select c from VideoConnection c where c.drone.droneId = :droneId")
    Optional<VideoConnection> findByDroneId(@Param("droneId") String droneId);

    @Override
    default void insert(VideoConnection connection) {
        save(connection);
    }

    // flush: 앞서 한 변경을 먼저 보낸다. clear: 지운 연결이 영속성 컨텍스트에 남지 않게 한다
    @Override
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from VideoConnection c where c.drone.droneId = :droneId")
    void deleteByDroneId(@Param("droneId") String droneId);
}

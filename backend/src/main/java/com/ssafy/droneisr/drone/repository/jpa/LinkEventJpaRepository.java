package com.ssafy.droneisr.drone.repository.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ssafy.droneisr.drone.domain.LinkEvent;
import com.ssafy.droneisr.drone.repository.LinkEventRepository;

/** {@link LinkEventRepository}의 JPA 구현({@code isr.persistence=jpa}일 때만 뜬다). */
public interface LinkEventJpaRepository extends JpaRepository<LinkEvent, Long>, LinkEventRepository {

    List<LinkEvent> findByDrone_DroneIdOrderByChangedAtAsc(String droneId);

    @Override
    @Modifying
    @Query("delete from LinkEvent e where e.drone.droneId = :droneId")
    void deleteByDroneId(@Param("droneId") String droneId);

    @Override
    default void insert(LinkEvent event) {
        save(event);
    }

    @Override
    default List<LinkEvent> findByDroneIdOrderByChangedAtAsc(String droneId) {
        return findByDrone_DroneIdOrderByChangedAtAsc(droneId);
    }
}

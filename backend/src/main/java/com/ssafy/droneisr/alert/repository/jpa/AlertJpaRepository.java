package com.ssafy.droneisr.alert.repository.jpa;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.dto.AlertSearchCondition;
import com.ssafy.droneisr.alert.repository.AlertRepository;

/** {@link AlertRepository}의 JPA 구현({@code isr.persistence=jpa}일 때만 뜬다). */
public interface AlertJpaRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert>, AlertRepository {

    Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "detectedAt").and(Sort.by(Sort.Direction.DESC, "id"));

    boolean existsByDrone_DroneIdAndTrackIdAndFrameId(String droneId, int trackId, int frameId);

    @Override
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Alert a where a.id = :id")
    Optional<Alert> findByIdForUpdate(@Param("id") Long id);

    boolean existsByDrone_DroneId(String droneId);

    @Override
    default boolean existsByDroneId(String droneId) {
        return existsByDrone_DroneId(droneId);
    }

    @Override
    default boolean existsByIdempotencyKey(String droneId, int trackId, int frameId) {
        return existsByDrone_DroneIdAndTrackIdAndFrameId(droneId, trackId, frameId);
    }

    @Override
    default void insert(Alert alert) {
        save(alert);
    }

    @Override
    default void update(Alert alert) {
        save(alert);
    }

    // offset은 서비스가 page * limit으로 넘기므로 나누어떨어진다
    @Override
    default List<Alert> search(AlertSearchCondition cond, int offset, int limit) {
        return findAll(AlertSpecifications.matches(cond), PageRequest.of(offset / limit, limit, NEWEST_FIRST)).getContent();
    }

    @Override
    default long countMatching(AlertSearchCondition cond) {
        return count(AlertSpecifications.matches(cond));
    }

    @Override
    default List<Alert> findAll() {
        return findAll(Sort.by("id"));
    }
}

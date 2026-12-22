package com.ssafy.droneisr.alert.repository.jpa;

import java.util.ArrayList;
import java.util.List;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.dto.AlertSearchCondition;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

/** GET /api/alerts의 선택 조건을 쿼리 조건으로 바꾼다. 값이 없는 조건은 걸지 않는다. */
public final class AlertSpecifications {

    private AlertSpecifications() {
    }

    public static Specification<Alert> matches(AlertSearchCondition cond) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (cond.droneId() != null && !cond.droneId().isBlank()) {
                predicates.add(cb.equal(root.get("drone").get("droneId"), cond.droneId()));
            }
            if (cond.status() != null) {
                predicates.add(cb.equal(root.get("status"), cond.status()));
            }
            if (cond.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("detectedAt"), cond.from().toInstant()));
            }
            if (cond.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("detectedAt"), cond.to().toInstant()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}

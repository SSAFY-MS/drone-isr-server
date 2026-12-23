package com.ssafy.droneisr.drone.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.dto.DroneCreateRequest;
import com.ssafy.droneisr.drone.dto.DroneResponse;
import com.ssafy.droneisr.drone.dto.DroneUpdateRequest;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.drone.repository.LinkEventRepository;
import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.domain.MemberRole;
import com.ssafy.droneisr.member.repository.MemberRepository;
import com.ssafy.droneisr.video.repository.VideoConnectionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 드론 관리(도메인 데이터 F1301~F1304).
 * <ul>
 *   <li>등록: 로그인한 사람 누구나. 등록한 회원을 남긴다</li>
 *   <li>수정·삭제: 등록한 사람 또는 관리자. 초기 드론(등록자 없음)은 관리자만. 아니면 403 FORBIDDEN</li>
 *   <li>삭제: 경보 기록이 있으면 409 DRONE_HAS_ALERTS(경보 이력을 지키려고). 연결 이력과 영상 연결은 함께 지운다</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class DroneService {

    private final DroneRepository droneRepository;
    private final AlertRepository alertRepository;
    private final LinkEventRepository linkEventRepository;
    private final VideoConnectionRepository videoConnectionRepository;
    private final MemberRepository memberRepository;
    private final LinkMonitor linkMonitor;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<DroneResponse> list(String actorUsername) {
        Member actor = actor(actorUsername);
        return droneRepository.findAllByOrderByDroneIdAsc().stream()
                .map(d -> DroneResponse.of(d, canEdit(actor, d)))
                .toList();
    }

    @Transactional(readOnly = true)
    public DroneResponse get(String droneId, String actorUsername) {
        Drone drone = find(droneId);
        return DroneResponse.of(drone, canEdit(actor(actorUsername), drone));
    }

    @Transactional
    public DroneResponse create(DroneCreateRequest req, String actorUsername) {
        if (droneRepository.existsById(req.droneId())) {
            throw new BusinessException(ErrorCode.DRONE_ID_TAKEN, "이미 등록된 드론 ID다: " + req.droneId());
        }
        Member actor = actor(actorUsername);
        Drone drone = Drone.register(req.droneId(), req.name().strip(), blankToNull(req.model()),
                blankToNull(req.memo()), actor, Instant.now(clock));
        droneRepository.insert(drone);
        linkMonitor.track(drone.getDroneId());
        return DroneResponse.of(drone, true);
    }

    @Transactional
    public DroneResponse update(String droneId, DroneUpdateRequest req, String actorUsername) {
        Drone drone = find(droneId);
        Member actor = actor(actorUsername);
        requireEditable(actor, drone);
        drone.edit(req.name().strip(), blankToNull(req.model()), blankToNull(req.memo()), Instant.now(clock));
        droneRepository.update(drone);
        return DroneResponse.of(drone, true);
    }

    @Transactional
    public void delete(String droneId, String actorUsername) {
        Drone drone = find(droneId);
        requireEditable(actor(actorUsername), drone);
        if (alertRepository.existsByDroneId(droneId)) {
            throw new BusinessException(ErrorCode.DRONE_HAS_ALERTS,
                    "경보 기록이 있는 드론은 삭제할 수 없다(경보 이력을 남기려고): " + droneId);
        }
        linkMonitor.forget(droneId);
        linkEventRepository.deleteByDroneId(droneId);
        videoConnectionRepository.deleteByDroneId(droneId);
        droneRepository.deleteById(droneId);
    }

    private static boolean canEdit(Member actor, Drone drone) {
        if (actor.getRole() == MemberRole.ADMIN) {
            return true;
        }
        Member owner = drone.getRegisteredBy();
        return owner != null && owner.getId().equals(actor.getId());
    }

    private static void requireEditable(Member actor, Drone drone) {
        if (!canEdit(actor, drone)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "등록한 사람이나 관리자만 수정·삭제할 수 있다");
        }
    }

    private Drone find(String droneId) {
        return droneRepository.findById(droneId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DRONE_NOT_FOUND, "없는 드론이다: " + droneId));
    }

    // 로그인 검사(MemberAuthenticationConverter)를 통과했으므로 있어야 한다
    private Member actor(String username) {
        return memberRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.defaultMessage()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}

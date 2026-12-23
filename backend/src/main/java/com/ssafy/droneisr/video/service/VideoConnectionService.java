package com.ssafy.droneisr.video.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.config.IsrProperties;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.domain.MemberRole;
import com.ssafy.droneisr.member.repository.MemberRepository;
import com.ssafy.droneisr.video.domain.VideoConnection;
import com.ssafy.droneisr.video.dto.VideoConnectionCreateRequest;
import com.ssafy.droneisr.video.dto.VideoConnectionListResponse;
import com.ssafy.droneisr.video.dto.VideoConnectionResponse;
import com.ssafy.droneisr.video.repository.VideoConnectionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 영상 연결 관리(F13). 드론을 등록해도 영상은 나오지 않고, 연결을 따로 등록해야 관제 화면에 나온다.
 * <ul>
 *   <li>최대 수: {@code isr.max-video-connections}. 넘으면 409 VIDEO_CONNECTION_LIMIT</li>
 *   <li>등록: 로그인한 사람 누구나. 비어 있는 가장 작은 칸 번호를 준다</li>
 *   <li>해제: 연결한 사람 또는 관리자. 드론과 경보는 그대로 남는다</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class VideoConnectionService {

    private final VideoConnectionRepository connectionRepository;
    private final DroneRepository droneRepository;
    private final MemberRepository memberRepository;
    private final IsrProperties props;
    private final Clock clock;

    @Transactional(readOnly = true)
    public VideoConnectionListResponse list(String actorUsername) {
        Member actor = actor(actorUsername);
        return new VideoConnectionListResponse(props.maxVideoConnections(),
                connectionRepository.findAllByOrderBySlotAsc().stream()
                        .map(c -> VideoConnectionResponse.of(c, canRemove(actor, c)))
                        .toList());
    }

    @Transactional
    public VideoConnectionResponse create(VideoConnectionCreateRequest req, String actorUsername) {
        Drone drone = droneRepository.findById(req.droneId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DRONE_NOT_FOUND, "없는 드론이다: " + req.droneId()));
        List<VideoConnection> current = connectionRepository.findAllByOrderBySlotAsc();
        if (current.stream().anyMatch(c -> c.getDrone().getDroneId().equals(req.droneId()))) {
            throw new BusinessException(ErrorCode.VIDEO_ALREADY_CONNECTED, "이미 영상을 연결한 드론이다: " + req.droneId());
        }
        int max = props.maxVideoConnections();
        if (current.size() >= max) {
            throw new BusinessException(ErrorCode.VIDEO_CONNECTION_LIMIT, "영상은 최대 " + max + "개까지 연결할 수 있다");
        }
        var used = current.stream().map(VideoConnection::getSlot).collect(Collectors.toSet());
        int slot = IntStream.rangeClosed(1, max).filter(i -> !used.contains(i)).findFirst().orElseThrow(
                () -> new BusinessException(ErrorCode.VIDEO_CONNECTION_LIMIT, "비어 있는 칸이 없다"));
        VideoConnection connection = VideoConnection.of(drone, slot, req.streamUrl(), actor(actorUsername), Instant.now(clock));
        try {
            connectionRepository.insert(connection);
        } catch (DataIntegrityViolationException e) {
            // 다른 사람이 같은 순간에 같은 드론이나 같은 칸을 등록했다(유일 제약)
            throw new BusinessException(ErrorCode.VIDEO_CONNECTION_CONFLICT, ErrorCode.VIDEO_CONNECTION_CONFLICT.defaultMessage());
        }
        return VideoConnectionResponse.of(connection, true);
    }

    @Transactional
    public void delete(String droneId, String actorUsername) {
        VideoConnection connection = connectionRepository.findByDroneId(droneId)
                .orElseThrow(() -> new BusinessException(ErrorCode.VIDEO_CONNECTION_NOT_FOUND, "연결하지 않은 드론이다: " + droneId));
        if (!canRemove(actor(actorUsername), connection)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "연결한 사람이나 관리자만 해제할 수 있다");
        }
        connectionRepository.deleteByDroneId(droneId);
    }

    private static boolean canRemove(Member actor, VideoConnection connection) {
        return actor.getRole() == MemberRole.ADMIN || connection.getRegisteredBy().getId().equals(actor.getId());
    }

    // 로그인 검사(MemberAuthenticationConverter)를 통과했으므로 있어야 한다
    private Member actor(String username) {
        return memberRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.defaultMessage()));
    }
}

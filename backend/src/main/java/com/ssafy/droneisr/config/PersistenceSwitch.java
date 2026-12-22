package com.ssafy.droneisr.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * DB 접근 방식 스위치 {@code isr.persistence}(mybatis | jpa, 기본 mybatis)를 읽어 쓰지 않는 쪽의 자동 설정을 끈다.
 *
 * <ul>
 *   <li>mybatis: Hibernate(JPA)와 Spring Data JPA 리포지토리를 끈다. 매퍼({@code repository.mybatis})가 저장소가 되고,
 *       스키마는 {@code db/schema-*.sql}로 만든다({@link MyBatisConfig})</li>
 *   <li>jpa: MyBatis를 끈다. Spring Data JPA 리포지토리({@code repository.jpa})가 저장소가 되고,
 *       스키마는 지금처럼 {@code spring.jpa.hibernate.ddl-auto}로 만든다</li>
 * </ul>
 *
 * 서비스는 두 방식이 함께 구현하는 저장소 인터페이스({@code repository} 패키지)만 알아 스위치를 바꿔도 코드는 그대로다.
 * 자동 설정은 설정값으로 켜고 끌 수 없어, 설정 파일을 읽은 뒤 {@code spring.autoconfigure.exclude}를 더한다.
 * META-INF/spring.factories에 등록한다.
 */
public class PersistenceSwitch implements EnvironmentPostProcessor {

    public static final String PROPERTY = "isr.persistence";
    public static final String MYBATIS = "mybatis";
    public static final String JPA = "jpa";

    private static final String EXCLUDE = "spring.autoconfigure.exclude";

    private static final List<String> JPA_AUTO_CONFIGS = List.of(
            "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration");

    private static final List<String> MYBATIS_AUTO_CONFIGS = List.of(
            "org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration",
            "org.mybatis.spring.boot.autoconfigure.MybatisLanguageDriverAutoConfiguration");

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String mode = environment.getProperty(PROPERTY, MYBATIS).trim().toLowerCase();
        List<String> off = switch (mode) {
            case MYBATIS -> JPA_AUTO_CONFIGS;
            case JPA -> MYBATIS_AUTO_CONFIGS;
            default -> throw new IllegalStateException(
                    PROPERTY + "는 mybatis 또는 jpa여야 한다: " + environment.getProperty(PROPERTY));
        };
        // 이미 적힌 제외 목록이 있으면 지우지 않고 뒤에 더한다
        List<String> excludes = new ArrayList<>();
        String existing = environment.getProperty(EXCLUDE);
        if (existing != null && !existing.isBlank()) {
            Arrays.stream(existing.split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(excludes::add);
        }
        excludes.addAll(off);
        environment.getPropertySources().addFirst(new MapPropertySource("isrPersistenceSwitch",
                Map.of(PROPERTY, mode, EXCLUDE, String.join(",", excludes))));
    }
}

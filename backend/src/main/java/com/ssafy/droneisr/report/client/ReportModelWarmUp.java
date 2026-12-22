package com.ssafy.droneisr.report.client;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 앱이 뜬 직후 보고 모델을 Ollama 메모리에 올리고 한 번 생성해 둔다. 첫 보고가 모델 로딩과 첫 생성(합쳐 약 1분) 때문에 제한 시간을 넘기지 않게 한다.
 * 별도 스레드에서 하므로 Ollama가 꺼져 있어도 시작이 늦어지지 않는다. 테스트에서는 타이머와 함께 꺼진다.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "isr", name = "scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class ReportModelWarmUp {

    private final OllamaReportClient client;

    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        Thread thread = new Thread(client::warmUp, "report-warm-up");
        thread.setDaemon(true);
        thread.start();
    }
}

package com.ssafy.droneisr.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OllamaChatClientCleanTest {

    @Test
    void 추론_뒤에_닫는_태그가_오면_그_뒤만_답으로_본다() {
        assertThat(OllamaChatClient.clean("자료를 보면 2명이다.\n</think>\n\n회원은 2명입니다."))
                .isEqualTo("회원은 2명입니다.");
    }

    @Test
    void 추론_블록이_통째로_있으면_지우고_없으면_그대로() {
        assertThat(OllamaChatClient.clean("<think>생각</think> 답")).isEqualTo("답");
        assertThat(OllamaChatClient.clean("  그냥 답  ")).isEqualTo("그냥 답");
        assertThat(OllamaChatClient.clean("추론만\n</think>\n")).isEmpty();
    }
}

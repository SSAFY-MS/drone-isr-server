package com.ssafy.droneisr.ai.client;

/** 생성형 AI에 질의 프롬프트를 보내고 답을 받는다. 실패하면 {@link AiChatFailedException}. 테스트에서는 가짜로 바꾼다. */
public interface AiChatClient {

    /** 시스템 지시, 자료, 질문으로 답을 만든다. */
    String answer(String system, String context, String question);

    /** 답에 쓴 모델 이름. */
    String model();
}

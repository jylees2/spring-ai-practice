package com.jscode.chat.service;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.Null;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;

@Service
public class ChatService {
    private final ChatClient chatClient;

    /**
     * 생성자 주입 시 기본적으로 ChatClient 는 빌더 패턴으로 생성
     * 이때 우리가 사용할 기본적인 어드바이저를 넣어줌
     * @param chatClientBuilder
     * @param advisors
     */
    public ChatService(ChatClient.Builder chatClientBuilder, Advisor[] advisors) {
        this.chatClient = chatClientBuilder.defaultAdvisors(advisors).build();
    }

    /**
     * 사용자에게 질문을 받을 때에는 String보다는 Prompt가 좋음. 시스템 프롬프트를 위함.
     */
    public Flux<String> stream(Prompt prompt, String conversationId) {
        return prepareRequest(prompt, conversationId)
                .stream()
                .content();
    }

    public @Nullable ChatResponse call(Prompt prompt, String conversationId) {
        return prepareRequest(prompt, conversationId)
                .call()
                .chatResponse();
    }

    /**
     * 요청 전 준비 과정
     * 어드바이저 등록. 어드바이저 스펙에 내가 받아온 conversationId를 주입해줌
     */
    public ChatClient.ChatClientRequestSpec prepareRequest(Prompt prompt, String conversationId) {
        // advisorSpec: advisor 를 관리하는 관리자 느낌
        // 모든 대화를 가져올 수 없으므로 conversationId가 무조건 필요하며 이 설정을 advisorSpec의 param이 설정해줌
        return chatClient.prompt(prompt)
                .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId));
    }

    // cs 처리해보기
    // 1. 긴급도, 문의 카테고리 Enum 정의
    public enum Urgency {LOW, NORMAL, HIGH, URGENT}
    public enum Category {REFUND, SHIPPING, DEFECT, INQUIRY}

    // 2. 응답 레코드 정의
    public record CsEvaluation(
            Category category,
            Urgency urgency,
            List<String> keywords // 예: [배송지연, 환불요청, 파손]
    ) {}

    public CsEvaluation csEvaluation(Prompt prompt, String conversationId) {
        return prepareRequest(prompt, conversationId)
                .call()
                .entity(CsEvaluation.class); // Structured Output Converter. entity 로 원하는 객체 타입 지정
    }
}

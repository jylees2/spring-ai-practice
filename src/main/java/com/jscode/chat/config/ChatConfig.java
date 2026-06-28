package com.jscode.chat.config;

import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatConfig {

    /**
     * AI에게 어떤 프롬프트를 보낼 예정인지 로그를 남는 어드바이저
     * AI에게 답변을 받으면 사용자에게 최종 반환하기 전에 개입하여 어떤 답변을 사용했고 시간, 토큰을 얼마나 사용했는지 등을 로그로 출력
     * 어드바이저들을 거치며 최종 완성된 요청이 실제 AI 모델에게 전송됨
     */
    @Bean
    public SimpleLoggerAdvisor simpleLoggerAdvisor() {
        return SimpleLoggerAdvisor.builder().build(); // order 값이 0
    }

    /**
     * LLM API는 무상태로 동작하기 때문에 과거에 나누었던 대화 기록을 프롬프트에 덧붙여서 전달
     * ChatMemory: 과거에 나누었던 대화 기록 전체를 메모리에 저장
     */
    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder().maxMessages(10).build();
    }

    /**
     * 해당 어드바이저가 대답을 가로채서 기존의 대화기록을 끼워넣어서 최종 프롬프트를 AI에게 전달
     */
    @Bean
    public MessageChatMemoryAdvisor messageChatMemoryAdvisor(ChatMemory chatMemory) {
        return MessageChatMemoryAdvisor.builder(chatMemory).build();
    }
}

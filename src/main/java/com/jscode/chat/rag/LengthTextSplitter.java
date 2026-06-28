package com.jscode.chat.rag;

import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/*
    글자수 기반 슬라이딩 윈도우 텍스트 분할기
    긴 문서를 지정된 글자수(chunkSize)만큼 자르되,
    문맥이 끊기지 않도록 이전 조각과 일정 부분을 겹치게(chunkOverlap) 자르는 클래스
    ETL 파이프라인 - Transform
 */
public class LengthTextSplitter extends TextSplitter {

    private final int chunkSize; //  한 조각 (chunk)의 최대 글자 수
    private final int chunkOverlap; // 다음 조각과 겹치게 할 글자 수

    public LengthTextSplitter(int chunkSize, int chunkOverlap) {
        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
    }

    /**
     * Extract
     * @param text
     * @return
     */
    @Override
    protected List<String> splitText(String text) {
        // 1. 잘라낼 조각들을 담을 빈 리스트 생성
        List<String> chunks = new ArrayList<>();

        // 2. 넘어온 텍스트가 비어있거나, 공백뿐이라면 자를 게 없으므로 그대로 리턴
        if (!StringUtils.hasText(text)) {
            return chunks;
        }

        int textLength = text.length();

        // 3. 자르기 시작할 '시작점(인덱스)'를 0으로 세팅
        int chunkStart = 0;

        // 4. 끝까지 반복해서 자르기
        while (chunkStart < textLength) {
            // [끝 점 계산] 자를 조각의 끝점 계산
            // (시작점 + 자를 크기)를 하되, 만약 남은 글자가 부족해서 전체 길이를 넘어가버리면 전체 길이에서 딱 멈추기
            int chunkEnd = Math.min(chunkStart + chunkSize, textLength);

            // [자르기]
            String slicedText = text.substring(chunkStart, chunkEnd); // "안녕하세요", "세요반갑습" , ...
            chunks.add(slicedText);

            // [다음 시작점 계산]
            // 방금 자른 조각의 '끝점'에서 '겹칠 크기(overlap)'만큼 뒤로 되돌아간 곳이 다음 번 시작점이 됨
            int nextStart = chunkEnd - chunkOverlap;

            // 남은 텍스트가 너무 짧거나 설정 오류로 인해 다음 시작점이 제자리에서 머물거나 뒤로 밀리면 무한 루프에 빠짐
            if (nextStart <= chunkStart) {
                break;
            }

            // [위치 이동] 시작점을 방금 계산한 다음 시작점으로 이동시키고 다음 루프를 돌기
            chunkStart = nextStart;
        }

        // 5. 리스트 반환
        return chunks;
    }
}

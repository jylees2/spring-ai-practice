package com.jscode.chat.rag;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.document.DocumentTransformer;
import org.springframework.ai.document.DocumentWriter;
import org.springframework.ai.model.transformer.KeywordMetadataEnricher;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class RagConfig {

    // 사용할 documentReaders 설정하여 ETL 중 Extract 작업 진행
    @Bean
    public List<DocumentReader> documentReaders(@Value("${app.rag.documents-location-pattern}") String documentLocationPattern) throws IOException {
        // 1. 설정한 경로 패턴에 맞는 팡리 찾기
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources(documentLocationPattern);// 이 패턴에 맞는, 이 위치에 맞는 파일을 찾아오는 것

        // 2. 찾아온 파일들을 담을 빈 리스트 생성
        List<DocumentReader> readers = new ArrayList<>();

        // 3. 파일의 개수만큼 for문을 돌리면서 tika로 포장해 리스트에 넣기
        for (Resource resource : resources) {
            readers.add(new TikaDocumentReader(resource));
        }

        // 4. 리스트 반환
        return readers;
    }


    /**
     * transform
     */
    @Bean
    public DocumentTransformer textSplitter() {
        return new LengthTextSplitter(200, 100);
    }

    /**
     * 문서에서 키워드만 읽고 뽑아줄 수 있는 트랜스포머
     */
    @Bean
    public DocumentTransformer keywordMetadataEnricher(ChatModel chatModel) {
        return new KeywordMetadataEnricher(chatModel, 4);
    }

    /**
     * ETL 파이프라인 - LOAD
     * vector store에 적재하기 전 어떤 데이터가 적재되는지 확인
     */
    @Bean
    public DocumentWriter jsonConsoleDocumentWriter(ObjectMapper objectMapper) {
        // 앞 단계에서 가공되어 넘어온 문서 조각 리스트 (documents)를 받아서 로직 실행
        return documents -> {
            // 1. 현재 들어온 총 문서 조각(Chunk)의 개수가 몇 개인지 콘솔에 명확하게 표기
            System.out.println("===== 저장할 문서 조각 개수 : " + documents.size() + " =====");

            try {
                // 들여쓰기와 줄바꿈이 적용된 JSON 문자열
                String jsonString = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(documents);
                System.out.println(jsonString);
            } catch (Exception e) {
                System.out.println("JSON 파싱 시 오류가 발생했습니다.");
            }
        };
    }

    @ConditionalOnProperty(prefix = "app.etl.pipeline", name = "init", havingValue = "true")
    @Order(1) // 다른 실행 코드들보다 가장 먼저 파이프라인 가동
    @Bean
    public ApplicationRunner initEtlPipeline(
            List<DocumentReader> documentReaders, // 1. Extract
            DocumentTransformer textSplitter, // 2. Transform
            DocumentTransformer keywordMetadataEnricher,
            List<DocumentWriter> documentWriters // 3. Load (콘솔 출력기, VectorDB))
    ) {

        return args -> {
            System.out.println("[System] ETL 파이프라인 가동 시작");
            // 1. 등록된 모든 파일 리더기들을 하나씩 꺼내서 실행
            for (DocumentReader reader : documentReaders) {
                // 1. Extract 원본 파일에서 거대한 텍스트 덩어리를 읽어오기
                List<Document> rawDocuments = reader.get();
                System.out.println("[Extract] 파일 읽기 완료");
                // 2. Transform 읽어온 문서를 AI가 소화하기 좋게 조각조각 자르기
                List<Document> chunkedDocuments = textSplitter.apply(rawDocuments);
                System.out.println("[Transform] 문서 분할 완료");

                // 키워드 추출기 이어서 적용. 필수는 아님
                chunkedDocuments = keywordMetadataEnricher.apply(chunkedDocuments);

                // 3. [Load] 가공된 문서 조각들을 준비된 모든 저장소에 집어 넣음
                for (DocumentWriter writer : documentWriters) {
                    writer.accept(chunkedDocuments);
                }
                System.out.println("[Load] 저장소 적재 완료");
            }

            System.out.println("[System] ETL 파이프라인 적재 종료");
        };
    }
}

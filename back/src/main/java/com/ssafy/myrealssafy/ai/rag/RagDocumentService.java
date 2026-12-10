package com.ssafy.myrealssafy.ai.rag;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

@Service
public class RagDocumentService {
    private static final int MAX_FILE_BYTES = 64 * 1024;
    private static final int MAX_CHUNKS = 40;
    private final RagDocumentMapper mapper;
    private final ObjectProvider<EmbeddingModel> models;
    private final JsonMapper json;
    private final TransactionTemplate transaction;
    private final String modelName;

    RagDocumentService(RagDocumentMapper mapper, ObjectProvider<EmbeddingModel> models, JsonMapper json,
                       PlatformTransactionManager manager, @Value("${spring.ai.openai.embedding.model}") String modelName) {
        this.mapper = mapper;
        this.models = models;
        this.json = json;
        this.transaction = new TransactionTemplate(manager);
        this.modelName = modelName;
    }

    Indexed index(String title, MultipartFile file) {
        var chunks = split(read(file));
        if (chunks.isEmpty() || chunks.size() > MAX_CHUNKS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "내용이 있는 짧은 문서를 등록해 주세요.");
        }
        // 외부 임베딩 요청은 DB 트랜잭션 밖에서 하고 문서와 청크는 함께 저장한다.
        var vectors = embed(chunks);
        return transaction.execute(status -> {
            Map<String, Object> row = new HashMap<>(Map.of("title", title.strip(), "chunkCount", chunks.size()));
            if (mapper.insertDocument(row) != 1 || !(row.get("documentId") instanceof Number key)) {
                throw new IllegalStateException("문서를 저장하지 못했습니다.");
            }
            long id = key.longValue();
            for (int i = 0; i < chunks.size(); i++) {
                if (mapper.insertChunk(id, i + 1, chunks.get(i), json.writeValueAsString(vectors.get(i)), modelName) != 1) {
                    throw new IllegalStateException("문서 조각을 저장하지 못했습니다.");
                }
            }
            return new Indexed(id, title.strip(), chunks.size());
        });
    }

    List<RagDocumentMapper.Document> list() {
        return mapper.list();
    }

    void delete(long id) {
        if (mapper.delete(id) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "문서를 찾을 수 없습니다.");
        }
    }

    public List<Excerpt> search(String question) {
        var chunks = mapper.findChunks(modelName);
        if (chunks.isEmpty()) return List.of();
        if (chunks.size() > 1000) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "등록 문서가 검색 한도를 초과했습니다.");
        }
        float[] query = embed(List.of(question)).get(0);
        return chunks.stream().map(row -> new Match(row, cosine(query, json.readValue(row.embedding(), float[].class))))
                .filter(match -> match.score() >= 0.35)
                .sorted(Comparator.comparingDouble(Match::score).reversed())
                .limit(3)
                .map(match -> new Excerpt(match.row().documentId(), match.row().title(),
                        match.row().chunkNumber(), match.row().content()))
                .toList();
    }

    private List<float[]> embed(List<String> chunks) {
        var model = models.getIfAvailable();
        if (model == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "임베딩 모델이 설정되지 않았습니다.");
        }
        try {
            var result = model.embed(chunks);
            if (result.size() != chunks.size() || result.stream().anyMatch(vector -> cosine(vector, vector) == 0)) {
                throw new IllegalStateException("임베딩 응답 형식 오류");
            }
            return result;
        } catch (RuntimeException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_ERROR", "임베딩 모델의 응답을 처리하지 못했습니다.");
        }
    }

    private static String read(MultipartFile file) {
        String name = file.getOriginalFilename();
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".txt") && !lower.endsWith(".md")) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE_TYPE", "UTF-8 TXT 또는 MD 문서를 올려 주세요.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", "파일은 64 KiB 이하여야 합니다.");
        }
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file.getBytes())).toString();
            if (text.indexOf(0) == -1) return text.replaceFirst("^\uFEFF", "");
        } catch (IOException ex) {
            // 바이트가 UTF-8 규격에 맞지 않거나 파일을 읽지 못한 경우도 같은 오류로 응답한다.
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "UTF-8 텍스트를 읽을 수 없습니다.");
    }

    static List<String> split(String text) {
        int[] points = text.strip().codePoints().toArray();
        var chunks = new ArrayList<String>();
        for (int start = 0; start < points.length; start += 700) {
            int count = Math.min(800, points.length - start);
            String chunk = new String(points, start, count).strip();
            if (!chunk.isEmpty()) chunks.add(chunk);
            if (start + count == points.length) break;
        }
        return chunks;
    }

    static double cosine(float[] left, float[] right) {
        if (left.length != right.length) return 0;
        double dot = 0;
        double a = 0;
        double b = 0;
        for (int i = 0; i < left.length; i++) {
            double x = left[i];
            double y = right[i];
            dot += x * y;
            a += x * x;
            b += y * y;
        }
        return a > 0 && b > 0 && Double.isFinite(dot) && Double.isFinite(a) && Double.isFinite(b)
                ? dot / Math.sqrt(a * b) : 0;
    }

    record Indexed(long documentId, String title, int chunkCount) {}
    private record Match(RagDocumentMapper.Chunk row, double score) {}
    public record Excerpt(long documentId, String title, int chunkNumber, String content) {}
}

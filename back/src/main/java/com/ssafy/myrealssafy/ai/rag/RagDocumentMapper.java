package com.ssafy.myrealssafy.ai.rag;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
interface RagDocumentMapper {
    @Insert("INSERT INTO rag_documents (title, chunk_count) VALUES (#{title}, #{chunkCount})")
    @Options(useGeneratedKeys = true, keyProperty = "documentId", keyColumn = "document_id")
    int insertDocument(Map<String, Object> row);

    @Insert("""
            INSERT INTO rag_chunks (document_id, chunk_number, content, embedding, embedding_model)
            VALUES (#{id}, #{number}, #{content}, #{embedding}, #{model})
            """)
    int insertChunk(@Param("id") long id, @Param("number") int number, @Param("content") String content,
                    @Param("embedding") String embedding, @Param("model") String model);

    @Select("""
            SELECT document_id, title, chunk_count, created_at
            FROM rag_documents ORDER BY document_id DESC LIMIT 100
            """)
    List<Document> list();

    @Delete("DELETE FROM rag_documents WHERE document_id = #{id}")
    int delete(long id);

    @Select("""
            SELECT c.document_id, d.title, c.chunk_number, c.content, CAST(c.embedding AS CHAR) AS embedding
            FROM rag_chunks c JOIN rag_documents d ON c.document_id = d.document_id
            WHERE c.embedding_model = #{model}
            ORDER BY c.document_id, c.chunk_number LIMIT 1001
            """)
    List<Chunk> findChunks(String model);

    record Document(long documentId, String title, int chunkCount, LocalDateTime createdAt) {}
    record Chunk(long documentId, String title, int chunkNumber, String content, String embedding) {}
}

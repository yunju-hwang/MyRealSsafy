CREATE TABLE rag_documents (
    document_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    chunk_count INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rag_chunks (
    document_id BIGINT NOT NULL,
    chunk_number INT NOT NULL,
    content TEXT NOT NULL,
    embedding JSON NOT NULL,
    embedding_model VARCHAR(100) NOT NULL,
    PRIMARY KEY (document_id, chunk_number),
    CONSTRAINT fk_rag_chunk_document FOREIGN KEY (document_id)
        REFERENCES rag_documents (document_id) ON DELETE CASCADE,
    INDEX ix_rag_embedding_model (embedding_model)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

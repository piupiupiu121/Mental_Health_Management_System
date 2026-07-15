package com.mindbridge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    /** Embedding 服务地址 */
    private String embeddingUrl = "http://localhost:5000";

    /** Chroma 向量数据库地址 */
    private String chromaUrl = "http://localhost:8000";

    /** Chroma 集合名称 */
    private String chromaCollection = "psy_knowledge";

    /** Chroma 集合 UUID（自 0.5.x 起要求使用 UUID） */
    private String chromaCollectionUuid = "41e34c4c-4bc9-4e27-a158-398a2ef07bb6";

    /** 检索 Top-K 数量 */
    private int topK = 3;
}

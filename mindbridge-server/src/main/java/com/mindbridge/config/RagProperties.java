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

    /** 检索 Top-K 数量 */
    private int topK = 3;
}

package com.mindbridge.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindbridge.config.RagProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
public class RAGService {
    private static final Logger log = LoggerFactory.getLogger(RAGService.class);

    @Autowired
    private RagProperties ragProperties;

    @Autowired
    private RestTemplate restTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 缓存集合的 UUID
    private volatile String collectionUuid;

    /**
     * 获取指定集合的 UUID，先从 Chroma 查询，并缓存结果
     */
    private String getCollectionUuid(String collectionName) {
        if (collectionUuid != null) {
            return collectionUuid;
        }
        synchronized (this) {
            if (collectionUuid != null) {
                return collectionUuid;
            }
            String listUrl = ragProperties.getChromaUrl() + "/api/v2/collections";
            log.info("[RAG] 获取集合列表：{}", listUrl);
            try {
                ResponseEntity<String> resp = restTemplate.getForEntity(listUrl, String.class);
                if (resp.getStatusCode().is2xxSuccessful() && resp.hasBody()) {
                    JsonNode root = objectMapper.readTree(resp.getBody());
                    if (root.isArray()) {
                        for (JsonNode col : root) {
                            if (collectionName.equals(col.path("name").asText())) {
                                collectionUuid = col.path("id").asText();
                                log.info("[RAG] 集合 '{}' 的 UUID = {}", collectionName, collectionUuid);
                                return collectionUuid;
                            }
                        }
                    }
                }
                throw new RuntimeException("未找到集合: " + collectionName);
            } catch (Exception e) {
                log.error("[RAG] 获取集合 UUID 失败", e);
                throw new RuntimeException("无法获取集合 UUID", e);
            }
        }
    }

    public List<Float> embed(String text) {
        String url = ragProperties.getEmbeddingUrl() + "/embed";
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be empty");
        }
        log.info("[RAG] 开始向量化查询文本: \"{}\"", text.length() > 50 ? text.substring(0, 50) + "..." : text);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, String> body = Collections.singletonMap("text", text);
        HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
            if (!response.getStatusCode().is2xxSuccessful() || !response.hasBody()) {
                throw new RuntimeException("Embedding service returned " + response.getStatusCode());
            }
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode embNode = root.get("embedding");
            if (embNode == null || !embNode.isArray()) {
                throw new RuntimeException("Invalid embedding response: missing embedding array");
            }
            List<Float> embedding = new ArrayList<>();
            for (JsonNode v : embNode) { embedding.add((float) v.asDouble()); }
            log.info("[RAG] 向量化成功，维度: {}", embedding.size());
            return embedding;
        } catch (JsonProcessingException e) {
            log.error("[RAG] 解析 embedding 响应 JSON 失败: {}", e.getMessage());
            throw new RuntimeException("Failed to parse embedding response: " + e.getMessage(), e);
        }
    }

    public List<String> retrieve(String query, int topK) {
        if (query == null || query.trim().isEmpty()) {
            log.warn("[RAG] 查询文本为空，返回空列表");
            return Collections.emptyList();
        }
        log.info("[RAG] 开始检索 topK={}, query=\"{}\"", topK, query.length() > 30 ? query.substring(0, 30) + "..." : query);
        List<Float> queryEmbedding = embed(query);
        // 使用集合 UUID 而非名称
        String uuid = getCollectionUuid(ragProperties.getChromaCollection());
        String url = ragProperties.getChromaUrl() + "/api/v1/collections/" + uuid + "/query";
        log.info("[RAG] 请求 Chroma URL: {}", url);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("query_embeddings", Collections.singletonList(queryEmbedding));
        requestBody.put("n_results", topK);
        requestBody.put("include", Arrays.asList("documents", "metadatas", "distances"));
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
            if (!response.getStatusCode().is2xxSuccessful() || !response.hasBody()) {
                log.warn("[RAG] Chroma 查询失败，HTTP Status: {}", response.getStatusCode());
                return Collections.emptyList();
            }
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode documents = root.path("documents");
            if (!documents.isArray() || documents.size() == 0) {
                log.warn("[RAG] Chroma 返回结果中无 documents 字段或为空");
                return Collections.emptyList();
            }
            JsonNode firstBatch = documents.get(0);
            List<String> results = new ArrayList<>();
            if (firstBatch != null && firstBatch.isArray()) {
                for (JsonNode doc : firstBatch) {
                    if (doc != null && !doc.isNull()) { results.add(doc.asText()); }
                }
            }
            log.info("[RAG] 检索成功，共 {} 条文档", results.size());
            for (int i = 0; i < results.size(); i++) {
                String doc = results.get(i);
                // 修复从 Chroma 返回时可能出现的中文乱码（ISO-8859-1 -> UTF-8 重编码）
                try {
                    byte[] bytes = doc.getBytes("ISO-8859-1");
                    doc = new String(bytes, "UTF-8");
                } catch (Exception ignored) {
                }
                String preview = doc;
                if (preview.length() > 100) { preview = preview.substring(0, 100) + "..."; }
                log.info("[RAG]   文档[{}]: {}", i, preview);
            }
            return results;
        } catch (Exception e) {
            log.error("[RAG] Chroma 查询异常: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            return Collections.emptyList();
        }
    }

    public List<String> retrieve(String query) {
        return retrieve(query, ragProperties.getTopK());
    }
    /** 新增或更新一条知识库向量，返回 Chroma 向量ID。 */
    public String upsertKnowledge(Long docId, String title, String content, String category,
                                  String tags, String source, String oldEmbeddingId) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("知识内容不能为空");
        }
        List<Float> embedding = embed(title == null ? content : title + "\n" + content);
        String uuid = getCollectionUuid(ragProperties.getChromaCollection());
        if (oldEmbeddingId != null && !oldEmbeddingId.isBlank()) {
            deleteKnowledge(oldEmbeddingId, uuid);
        }
        String chromaId = UUID.randomUUID().toString();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("doc_id", String.valueOf(docId));
        metadata.put("title", title);
        metadata.put("category", category);
        metadata.put("tags", tags);
        metadata.put("source", source);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ids", Collections.singletonList(chromaId));
        payload.put("embeddings", Collections.singletonList(embedding));
        payload.put("documents", Collections.singletonList(content));
        payload.put("metadatas", Collections.singletonList(metadata));
        String url = ragProperties.getChromaUrl() + "/api/v1/collections/" + uuid + "/add";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST,
                    new HttpEntity<>(payload, headers), String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new RuntimeException("Chroma 写入失败: " + response.getStatusCode());
            }
            return chromaId;
        } catch (Exception e) {
            log.error("[RAG] 写入知识库失败: docId={}", docId, e);
            throw new RuntimeException("知识库向量同步失败: " + e.getMessage(), e);
        }
    }

    private void deleteKnowledge(String chromaId, String collectionUuid) {
        String url = ragProperties.getChromaUrl() + "/api/v1/collections/" + collectionUuid + "/delete";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = Collections.singletonMap("ids", Collections.singletonList(chromaId));
        try {
            restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
        } catch (Exception e) {
            log.warn("[RAG] 删除旧向量失败，继续写入新向量: {}", chromaId);
        }
    }
}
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
    @Autowired private RagProperties ragProperties;
    @Autowired private RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<Float> embed(String text) {
        String url = ragProperties.getEmbeddingUrl() + "/embed";
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be empty");
        }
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
            return embedding;
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to parse embedding response: " + e.getMessage(), e);
        }
    }

    public List<String> retrieve(String query, int topK) {
        if (query == null || query.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<Float> queryEmbedding = embed(query);
        String collectionUuid = ragProperties.getChromaCollectionUuid();
        String url = ragProperties.getChromaUrl() + "/api/v1/collections/" + collectionUuid + "/query";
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
                log.warn("Chroma query failed: {}", response.getStatusCode());
                return Collections.emptyList();
            }
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode documents = root.path("documents");
            if (!documents.isArray() || documents.size() == 0) {
                return Collections.emptyList();
            }
            JsonNode firstBatch = documents.get(0);
            List<String> results = new ArrayList<>();
            if (firstBatch != null && firstBatch.isArray()) {
                for (JsonNode doc : firstBatch) {
                    if (doc != null && !doc.isNull()) { results.add(doc.asText()); }
                }
            }
            log.info("RAG retrieved {} documents for query: {}", results.size(), query);
            return results;
        } catch (Exception e) {
            log.error("Chroma query error: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    public List<String> retrieve(String query) {
        return retrieve(query, ragProperties.getTopK());
    }
}

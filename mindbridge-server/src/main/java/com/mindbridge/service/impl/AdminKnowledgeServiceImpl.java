package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mindbridge.dto.AdminKnowledgeRequest;
import com.mindbridge.entity.KnowledgeBase;
import com.mindbridge.mapper.KnowledgeBaseMapper;
import com.mindbridge.service.AdminKnowledgeService;
import com.mindbridge.service.RAGService;
import com.mindbridge.vo.AdminKnowledgeSyncVO;
import com.mindbridge.vo.AdminKnowledgeVO;
import com.mindbridge.vo.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AdminKnowledgeServiceImpl implements AdminKnowledgeService {

    @Autowired
    private KnowledgeBaseMapper knowledgeMapper;

    @Autowired
    private RAGService ragService;

    @Override
    public PageResult<AdminKnowledgeVO> list(String category, String status, String keyword, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = Math.max(1, Math.min(size, 100));
        LambdaQueryWrapper<KnowledgeBase> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(category)) wrapper.eq(KnowledgeBase::getCategory, category.trim());
        if (StringUtils.hasText(status)) wrapper.eq(KnowledgeBase::getStatus, status.trim());
        if (StringUtils.hasText(keyword)) wrapper.and(w -> w.like(KnowledgeBase::getTitle, keyword.trim())
                .or().like(KnowledgeBase::getContent, keyword.trim())
                .or().like(KnowledgeBase::getTags, keyword.trim()));
        wrapper.orderByDesc(KnowledgeBase::getUpdateTime).orderByDesc(KnowledgeBase::getId);
        Page<KnowledgeBase> result = knowledgeMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AdminKnowledgeVO> items = result.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return PageResult.of(pageNo, pageSize, result.getTotal(), items);
    }

    @Override
    public AdminKnowledgeVO detail(Long id) {
        return toVO(requireKnowledge(id));
    }

    @Override
    public Long create(AdminKnowledgeRequest request) {
        KnowledgeBase knowledge = new KnowledgeBase();
        apply(knowledge, request);
        knowledge.setStatus("pending_sync");
        knowledge.setVersion(1);
        knowledge.setCreateTime(LocalDateTime.now());
        knowledge.setUpdateTime(LocalDateTime.now());
        knowledgeMapper.insert(knowledge);
        return knowledge.getId();
    }

    @Override
    public void update(Long id, AdminKnowledgeRequest request) {
        KnowledgeBase knowledge = requireKnowledge(id);
        apply(knowledge, request);
        knowledge.setStatus("pending_sync");
        knowledge.setVersion((knowledge.getVersion() == null ? 1 : knowledge.getVersion()) + 1);
        knowledge.setUpdateTime(LocalDateTime.now());
        knowledgeMapper.updateById(knowledge);
    }

    @Override
    public void updateStatus(Long id, String status) {
        if (!StringUtils.hasText(status) || !List.of("active", "inactive", "pending_sync").contains(status)) {
            throw new IllegalArgumentException("知识库状态不合法");
        }
        KnowledgeBase knowledge = requireKnowledge(id);
        knowledge.setStatus(status);
        knowledge.setUpdateTime(LocalDateTime.now());
        knowledgeMapper.updateById(knowledge);
    }

    @Override
    public String syncOne(Long id) {
        KnowledgeBase knowledge = requireKnowledge(id);
        if ("inactive".equals(knowledge.getStatus())) throw new IllegalArgumentException("已停用知识不能同步");
        String embeddingId = ragService.upsertKnowledge(knowledge.getId(), knowledge.getTitle(), knowledge.getContent(),
                knowledge.getCategory(), knowledge.getTags(), knowledge.getSource(), knowledge.getEmbeddingId());
        knowledge.setEmbeddingId(embeddingId);
        knowledge.setStatus("active");
        knowledge.setUpdateTime(LocalDateTime.now());
        knowledgeMapper.updateById(knowledge);
        return embeddingId;
    }

    @Override
    public AdminKnowledgeSyncVO syncAll() {
        List<KnowledgeBase> records = knowledgeMapper.selectList(new LambdaQueryWrapper<KnowledgeBase>()
                .in(KnowledgeBase::getStatus, "active", "pending_sync")
                .orderByAsc(KnowledgeBase::getId));
        AdminKnowledgeSyncVO result = new AdminKnowledgeSyncVO();
        result.setTotal(records.size());
        int success = 0;
        for (KnowledgeBase record : records) {
            try {
                syncOne(record.getId());
                success++;
            } catch (Exception e) {
                result.getErrors().add("ID " + record.getId() + ": " + e.getMessage());
            }
        }
        result.setSuccess(success);
        result.setFailed(records.size() - success);
        return result;
    }

    private void apply(KnowledgeBase knowledge, AdminKnowledgeRequest request) {
        knowledge.setTitle(request.getTitle().trim());
        knowledge.setContent(request.getContent().trim());
        knowledge.setCategory(normalize(request.getCategory()));
        knowledge.setTags(normalize(request.getTags()));
        knowledge.setSource(normalize(request.getSource()));
    }

    private KnowledgeBase requireKnowledge(Long id) {
        KnowledgeBase knowledge = id == null ? null : knowledgeMapper.selectById(id);
        if (knowledge == null) throw new IllegalArgumentException("知识条目不存在");
        return knowledge;
    }

    private AdminKnowledgeVO toVO(KnowledgeBase knowledge) {
        AdminKnowledgeVO vo = new AdminKnowledgeVO();
        vo.setId(knowledge.getId());
        vo.setTitle(knowledge.getTitle());
        vo.setContent(knowledge.getContent());
        vo.setCategory(knowledge.getCategory());
        vo.setTags(knowledge.getTags());
        vo.setSource(knowledge.getSource());
        vo.setStatus(knowledge.getStatus());
        vo.setEmbeddingId(knowledge.getEmbeddingId());
        vo.setVersion(knowledge.getVersion());
        vo.setSynced("active".equals(knowledge.getStatus()) && StringUtils.hasText(knowledge.getEmbeddingId()));
        vo.setCreateTime(knowledge.getCreateTime());
        vo.setUpdateTime(knowledge.getUpdateTime());
        return vo;
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
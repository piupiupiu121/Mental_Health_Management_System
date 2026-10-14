package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import com.mindbridge.dto.AdminAssessmentQuestionRequest;
import com.mindbridge.entity.AssessmentQuestion;
import com.mindbridge.mapper.AssessmentQuestionMapper;
import com.mindbridge.service.AdminAssessmentService;
import com.mindbridge.vo.AdminAssessmentQuestionVO;
import com.mindbridge.vo.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AdminAssessmentServiceImpl implements AdminAssessmentService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Autowired
    private AssessmentQuestionMapper questionMapper;

    @Override
    public PageResult<AdminAssessmentQuestionVO> list(String scaleType, Integer status, String keyword, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = Math.max(1, Math.min(size, 100));
        LambdaQueryWrapper<AssessmentQuestion> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(scaleType)) wrapper.eq(AssessmentQuestion::getScaleType, scaleType.trim());
        if (status != null) wrapper.eq(AssessmentQuestion::getStatus, status);
        if (StringUtils.hasText(keyword)) wrapper.and(w -> w.like(AssessmentQuestion::getQuestionText, keyword.trim())
                .or().like(AssessmentQuestion::getDimension, keyword.trim()));
        wrapper.orderByAsc(AssessmentQuestion::getScaleType).orderByAsc(AssessmentQuestion::getQuestionNo);
        Page<AssessmentQuestion> result = questionMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AdminAssessmentQuestionVO> items = result.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return PageResult.of(pageNo, pageSize, result.getTotal(), items);
    }

    @Override
    public AdminAssessmentQuestionVO detail(Long id) {
        return toVO(requireQuestion(id));
    }

    @Override
    public Long create(AdminAssessmentQuestionRequest request) {
        validateQuestionNo(request.getScaleType().trim(), request.getQuestionNo(), null);
        AssessmentQuestion question = new AssessmentQuestion();
        apply(question, request);
        question.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        question.setCreateTime(LocalDateTime.now());
        questionMapper.insert(question);
        return question.getId();
    }

    @Override
    public void update(Long id, AdminAssessmentQuestionRequest request) {
        AssessmentQuestion question = requireQuestion(id);
        validateQuestionNo(request.getScaleType().trim(), request.getQuestionNo(), id);
        apply(question, request);
        if (request.getStatus() != null) question.setStatus(request.getStatus());
        questionMapper.updateById(question);
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) throw new IllegalArgumentException("状态只能为0或1");
        AssessmentQuestion question = requireQuestion(id);
        question.setStatus(status);
        questionMapper.updateById(question);
    }

    private void apply(AssessmentQuestion question, AdminAssessmentQuestionRequest request) {
        question.setScaleType(request.getScaleType().trim());
        question.setQuestionNo(request.getQuestionNo());
        question.setQuestionText(request.getQuestionText().trim());
        question.setDimension(StringUtils.hasText(request.getDimension()) ? request.getDimension().trim() : null);
        try {
            question.setOptions(OBJECT_MAPPER.writeValueAsString(request.getOptions()));
        } catch (Exception e) {
            throw new IllegalArgumentException("选项格式不正确");
        }
    }

    private void validateQuestionNo(String scaleType, Integer questionNo, Long excludeId) {
        LambdaQueryWrapper<AssessmentQuestion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssessmentQuestion::getScaleType, scaleType).eq(AssessmentQuestion::getQuestionNo, questionNo);
        if (excludeId != null) wrapper.ne(AssessmentQuestion::getId, excludeId);
        if (questionMapper.selectCount(wrapper) > 0) {
            throw new IllegalArgumentException("该量表下题号已存在");
        }
    }

    private AssessmentQuestion requireQuestion(Long id) {
        AssessmentQuestion question = id == null ? null : questionMapper.selectById(id);
        if (question == null) throw new IllegalArgumentException("测评题目不存在");
        return question;
    }

    private AdminAssessmentQuestionVO toVO(AssessmentQuestion question) {
        AdminAssessmentQuestionVO vo = new AdminAssessmentQuestionVO();
        vo.setId(question.getId());
        vo.setScaleType(question.getScaleType());
        vo.setQuestionNo(question.getQuestionNo());
        vo.setQuestionText(question.getQuestionText());
        vo.setDimension(question.getDimension());
        vo.setStatus(question.getStatus());
        vo.setCreateTime(question.getCreateTime());
        JsonNode options = NullNode.getInstance();
        try {
            if (StringUtils.hasText(question.getOptions())) options = OBJECT_MAPPER.readTree(question.getOptions());
        } catch (Exception ignored) {
        }
        vo.setOptions(options);
        return vo;
    }
}
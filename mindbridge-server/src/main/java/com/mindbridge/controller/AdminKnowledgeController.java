package com.mindbridge.controller;

import com.mindbridge.dto.AdminKnowledgeRequest;
import com.mindbridge.service.AdminKnowledgeService;
import com.mindbridge.vo.AdminKnowledgeSyncVO;
import com.mindbridge.vo.AdminKnowledgeVO;
import com.mindbridge.vo.PageResult;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 管理端知识库与 RAG 同步接口。 */
@RestController
@RequestMapping("/api/admin/knowledge")
public class AdminKnowledgeController extends AdminBaseController {

    @Autowired
    private AdminKnowledgeService knowledgeService;

    @GetMapping
    public Result<PageResult<AdminKnowledgeVO>> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(knowledgeService.list(category, status, keyword, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminKnowledgeVO> detail(@PathVariable Long id) {
        return Result.success(knowledgeService.detail(id));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody AdminKnowledgeRequest body, HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        Long id = knowledgeService.create(body);
        recordOperation(adminId, request, "内容管理", "新增知识", "knowledge_base", id, "新增知识：" + body.getTitle());
        return Result.success(id);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody AdminKnowledgeRequest body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        knowledgeService.update(id, body);
        recordOperation(adminId, request, "内容管理", "更新知识", "knowledge_base", id, "更新知识：" + body.getTitle());
        return Result.success();
    }

    @PutMapping("/{id}/status")
    public Result<Void> status(@PathVariable Long id,
                               @RequestBody Map<String, String> body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        String status = body.get("status");
        knowledgeService.updateStatus(id, status);
        recordOperation(adminId, request, "内容管理", "修改知识状态", "knowledge_base", id, "状态改为：" + status);
        return Result.success();
    }

    @PostMapping("/{id}/sync")
    public Result<String> sync(@PathVariable Long id, HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        String embeddingId = knowledgeService.syncOne(id);
        recordOperation(adminId, request, "内容管理", "同步知识向量", "knowledge_base", id, "同步向量：" + embeddingId);
        return Result.success(embeddingId);
    }

    @PostMapping("/sync-all")
    public Result<AdminKnowledgeSyncVO> syncAll(HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        AdminKnowledgeSyncVO result = knowledgeService.syncAll();
        recordOperation(adminId, request, "内容管理", "批量同步知识", "knowledge_base", null,
                "同步 " + result.getTotal() + " 条，成功 " + result.getSuccess() + " 条，失败 " + result.getFailed() + " 条");
        return Result.success(result);
    }
}
package com.mindbridge.controller;

import com.mindbridge.dto.AdminAssessmentQuestionRequest;
import com.mindbridge.service.AdminAssessmentService;
import com.mindbridge.vo.AdminAssessmentQuestionVO;
import com.mindbridge.vo.PageResult;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 管理端测评题库接口。 */
@RestController
@RequestMapping("/api/admin/assessment-questions")
public class AdminAssessmentController extends AdminBaseController {

    @Autowired
    private AdminAssessmentService assessmentService;

    @GetMapping
    public Result<PageResult<AdminAssessmentQuestionVO>> list(
            @RequestParam(required = false) String scaleType,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(assessmentService.list(scaleType, status, keyword, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminAssessmentQuestionVO> detail(@PathVariable Long id) {
        return Result.success(assessmentService.detail(id));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody AdminAssessmentQuestionRequest body, HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        Long id = assessmentService.create(body);
        recordOperation(adminId, request, "内容管理", "新增测评题目", "assessment_question", id, "量表 " + body.getScaleType() + " 第 " + body.getQuestionNo() + " 题");
        return Result.success(id);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody AdminAssessmentQuestionRequest body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        assessmentService.update(id, body);
        recordOperation(adminId, request, "内容管理", "更新测评题目", "assessment_question", id, "更新量表 " + body.getScaleType() + " 第 " + body.getQuestionNo() + " 题");
        return Result.success();
    }

    @PutMapping("/{id}/status")
    public Result<Void> status(@PathVariable Long id,
                               @RequestBody Map<String, Integer> body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        Integer status = body.get("status");
        assessmentService.updateStatus(id, status);
        recordOperation(adminId, request, "内容管理", status != null && status == 1 ? "启用测评题目" : "停用测评题目", "assessment_question", id, "修改题目状态");
        return Result.success();
    }
}
package com.mindbridge.service;

import com.mindbridge.vo.AdminSystemConfigVO;

import java.util.List;
import java.util.Map;

public interface AdminSystemConfigService {
    List<AdminSystemConfigVO> list();
    void update(Map<String, String> values, Long adminId);
}
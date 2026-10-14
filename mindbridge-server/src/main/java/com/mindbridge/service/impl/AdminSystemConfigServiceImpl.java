package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.SystemConfig;
import com.mindbridge.mapper.SystemConfigMapper;
import com.mindbridge.service.AdminSystemConfigService;
import com.mindbridge.vo.AdminSystemConfigVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminSystemConfigServiceImpl implements AdminSystemConfigService {

    @Autowired
    private SystemConfigMapper configMapper;

    @Override
    public List<AdminSystemConfigVO> list() {
        return configMapper.selectList(new LambdaQueryWrapper<SystemConfig>().orderByAsc(SystemConfig::getConfigKey))
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Map<String, String> values, Long adminId) {
        if (values == null || values.isEmpty()) return;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            SystemConfig config = configMapper.selectOne(new LambdaQueryWrapper<SystemConfig>()
                    .eq(SystemConfig::getConfigKey, entry.getKey()));
            if (config == null) continue;
            config.setConfigValue(entry.getValue());
            config.setUpdateBy(adminId);
            config.setUpdateTime(LocalDateTime.now());
            configMapper.updateById(config);
        }
    }

    private AdminSystemConfigVO toVO(SystemConfig config) {
        AdminSystemConfigVO vo = new AdminSystemConfigVO();
        vo.setId(config.getId());
        vo.setConfigKey(config.getConfigKey());
        vo.setConfigValue(config.getConfigValue());
        vo.setDescription(config.getDescription());
        vo.setUpdateTime(config.getUpdateTime());
        return vo;
    }
}
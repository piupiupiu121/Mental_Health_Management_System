package com.mindbridge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mindbridge.entity.EmotionCheckin;
import org.apache.ibatis.annotations.Mapper;

/**
 * 情绪打卡 Mapper 接口
 * 继承 MyBatis-Plus 的 BaseMapper，提供基本的 CRUD 和查询方法
 */
@Mapper
public interface EmotionCheckinMapper extends BaseMapper<EmotionCheckin> {
}

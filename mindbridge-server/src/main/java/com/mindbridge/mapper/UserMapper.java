package com.mindbridge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mindbridge.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper 接口
 * 继承 MyBatis-Plus 的 BaseMapper，提供基本的 CRUD 方法
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}

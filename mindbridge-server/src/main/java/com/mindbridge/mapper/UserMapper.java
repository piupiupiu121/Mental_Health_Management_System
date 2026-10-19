package com.mindbridge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mindbridge.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 用户 Mapper 接口
 * 继承 MyBatis-Plus 的 BaseMapper，提供基本的 CRUD 方法
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    /** 锁定疏导师账号，用于串行化同一时间段的预约创建。 */
    @Select("SELECT id AS userId, username, password, phone, avatar, email, role, nickname, status, " +
            "last_login_time, anonymous_mode, create_time, update_time " +
            "FROM `user` WHERE id = #{id} FOR UPDATE")
    User selectByIdForUpdate(@Param("id") Long id);
}

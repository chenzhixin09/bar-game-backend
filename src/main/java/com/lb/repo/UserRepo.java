package com.lb.repo;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import com.lb.entity.UserEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserRepo extends BaseMapper<UserEntity> {

    // 自定义方法：根据邮箱查用户
    @Select("SELECT * FROM user_db WHERE email = #{email}")
    UserEntity findByEmail(String email);
}

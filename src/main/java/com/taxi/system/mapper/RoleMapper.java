package com.taxi.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.taxi.system.entity.Role;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RoleMapper extends BaseMapper<Role> {
}
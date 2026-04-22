package com.taxi.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.taxi.system.entity.Driver;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DriverMapper extends BaseMapper<Driver> {
}
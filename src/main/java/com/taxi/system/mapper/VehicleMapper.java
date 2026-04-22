package com.taxi.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.taxi.system.entity.Vehicle;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface VehicleMapper extends BaseMapper<Vehicle> {
}
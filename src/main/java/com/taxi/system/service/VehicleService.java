package com.taxi.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taxi.system.entity.Vehicle;
import java.util.List;

public interface VehicleService extends IService<Vehicle> {
    void bindDriver(Integer vehicleId, Integer driverId); // 车辆绑定司机
    List<Vehicle> getOperatingVehicles(); // 获取所有在运车辆
}